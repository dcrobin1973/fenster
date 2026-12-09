package fenster.conformance

import fenster.engine.*
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*
import upickle.default.*

/** The shared conformance runner: executes the kylisi-ipc cases against
  * the Scala engines and reports pass/fail/skip with the same semantics
  * as the Rust runner (exact match, order-sensitive, tolerance default 0).
  * A release cannot ship if either engine fails a case the other passes. */
object ConformanceRunner:

  private def rect(v: ujson.Value): Rect =
    Rect(v("x").num.toInt, v("y").num.toInt, v("width").num.toInt, v("height").num.toInt)

  private def window(v: ujson.Value): WindowInfo =
    WindowInfo(
      windowId = v("window_id").num.toLong,
      appId = v.obj.get("app_id").map(_.str).getOrElse(""),
      title = v.obj.get("title").map(_.str).getOrElse(""),
      minWidth = v.obj.get("min_width").map(_.num.toInt).getOrElse(0),
      minHeight = v.obj.get("min_height").map(_.num.toInt).getOrElse(0),
      maxWidth = v.obj.get("max_width").map(_.num.toInt).getOrElse(0),
      maxHeight = v.obj.get("max_height").map(_.num.toInt).getOrElse(0),
      focused = v.obj.get("focused").exists(_.bool),
      floating = v.obj.get("floating").exists(_.bool),
    )

  private def output(v: ujson.Value): OutputInfo =
    OutputInfo(v("output_id").num.toLong, rect(v("logical_bounds")), v.obj.get("name").map(_.str).getOrElse(""))

  private def placement(v: ujson.Value): WindowPlacement =
    WindowPlacement(v("window_id").num.toLong, rect(v("rect")))

  private def request(v: ujson.Value, mode: Mode, trigger: Trigger, epoch: Long): LayoutRequest =
    LayoutRequest(
      epoch = epoch,
      trigger = trigger,
      mode = mode,
      output = output(v("output")),
      windows = v("windows").arr.map(window).toSeq,
      currentPlacements = v.obj.get("current_placements").map(_.arr.map(placement).toSeq).getOrElse(Seq.empty),
    )

  private def engineFor(mode: Mode): Option[LayoutEngine] = mode match
    case Mode.DwinDel  => Some(DwindleEngine())
    case Mode.Master   => Some(MasterEngine())
    case Mode.Monocle  => Some(MonocleEngine())
    case Mode.Floating => Some(FloatingEngine())
    case Mode.Column   => Some(ColumnEngine())

  private def placementsMatch(actual: Seq[WindowPlacement], expected: Seq[WindowPlacement], tol: Int): Option[String] =
    if actual.length != expected.length then
      return Some(s"expected ${expected.length} placements, got ${actual.length}")
    val zipped = actual.zip(expected)
    zipped.indexWhere { (a, e) =>
      a.windowId != e.windowId ||
        math.abs(a.rect.x - e.rect.x) > tol ||
        math.abs(a.rect.y - e.rect.y) > tol ||
        math.abs(a.rect.width - e.rect.width) > tol ||
        math.abs(a.rect.height - e.rect.height) > tol
    } match
      case -1 => None
      case i =>
        val (a, e) = zipped(i)
        Some(s"placement $i: expected {id=${e.windowId}, ${e.rect}} got {id=${a.windowId}, ${a.rect}}")

  def main(args: Array[String]): Unit =
    val dir = Path.of(if args.nonEmpty then args(0) else ".")
    if !Files.isDirectory(dir) then
      println(s"conformance: not a directory: $dir")
      sys.exit(2)

    val files = Files.list(dir).iterator.asScala
      .filter(p => p.getFileName.toString.endsWith(".json")).toSeq.sortBy(_.toString)

    var (pass, skip, fail) = (0, 0, 0)
    for path <- files do
      val raw  = Files.readString(path)
      val caseJson = ujson.read(raw)
      val modeName  = caseJson("mode").str
      val triggerName = caseJson("trigger").str
      val tol = caseJson.obj.get("tolerance").map(_.num.toInt).getOrElse(0)
      (Mode.fromName(modeName), Trigger.fromName(triggerName)) match
        case (None, _) | (_, None) =>
          println(s"FAIL ${path.getFileName} (parse: unknown mode or trigger)")
          fail += 1
        case (Some(mode), Some(trigger)) =>
          engineFor(mode) match
            case None =>
              println(s"SKIP ${caseJson("case").str} (no engine for $mode yet)")
              skip += 1
            case Some(engine) =>
              val req = request(caseJson("request"), mode, trigger, caseJson("epoch").num.toLong)
              val sol = engine.layout(req)
              val expMode = Mode.fromName(caseJson("expected")("mode").str)
              val expPlacements = caseJson("expected")("placements").arr.map(placement).toSeq
              val modeOk = expMode.contains(sol.mode)
              placementsMatch(sol.placements, expPlacements, tol) match
                case None if modeOk =>
                  println(s"PASS ${caseJson("case").str}")
                  pass += 1
                case None =>
                  println(s"FAIL ${caseJson("case").str} (mode: expected $expMode got ${sol.mode})")
                  fail += 1
                case Some(diff) =>
                  println(s"FAIL ${caseJson("case").str} ($diff)")
                  fail += 1

    println(s"\n$pass passed, $skip skipped, $fail failed")
    if fail > 0 then sys.exit(1)
