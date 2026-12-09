package fenster

import fenster.engine.*
import fenster.wire.{DaemonClient, Wire}
import java.nio.file.Path
import java.time.Duration
import scala.util.control.NonFatal
import kylisi.v1 as pb

/** The Fenster daemon skeleton: connect to KylisiWM over kylisi-ipc,
  * handshake with the layout capability, snapshot the compositor state,
  * and answer every LayoutRequest with a solution from the Scala
  * engines. Verdicts are logged; STALE_EPOCH triggers a resnapshot
  * (the mandatory resync path per docs/LAYOUT.md). */
object Daemon:

  private def engineFor(mode: pb.Mode): Option[LayoutEngine] =
    mode match
      case pb.Mode.DWINDEL  => Some(DwindleEngine())
      case pb.Mode.MASTER   => Some(MasterEngine())
      case pb.Mode.MONOCLE  => Some(MonocleEngine())
      case pb.Mode.FLOATING => Some(FloatingEngine())
      case pb.Mode.COLUMN   => Some(ColumnEngine())
      case _                => None

  private def toEngineRequest(req: pb.LayoutRequest): LayoutRequest =
    LayoutRequest(
      epoch = req.epoch,
      trigger = req.trigger match
        case pb.LayoutRequest.Trigger.WINDOW_ADDED          => Trigger.WindowAdded
        case pb.LayoutRequest.Trigger.WINDOW_REMOVED        => Trigger.WindowRemoved
        case pb.LayoutRequest.Trigger.FOCUS_CHANGED         => Trigger.FocusChanged
        case pb.LayoutRequest.Trigger.MODE_CYCLE_REQUESTED   => Trigger.ModeCycleRequested
        case pb.LayoutRequest.Trigger.WORKSPACE_CHANGED      => Trigger.WorkspaceChanged
        case pb.LayoutRequest.Trigger.OUTPUT_CHANGED         => Trigger.OutputChanged
        case pb.LayoutRequest.Trigger.GESTURE_ENDED          => Trigger.GestureEnded
        case pb.LayoutRequest.Trigger.INITIAL                => Trigger.Initial
        case _                                               => Trigger.Initial,
      mode = engineMode(req.mode),
      output = OutputInfo(
        req.output.map(_.outputId).getOrElse(0L),
        req.output.flatMap(_.logicalBounds)
          .map(r => Rect(r.x, r.y, r.width, r.height)).getOrElse(Rect(0, 0, 0, 0)),
        req.output.map(_.name).getOrElse(""),
      ),
      windows = req.windows.map { w =>
        WindowInfo(w.windowId, w.appId, w.title, w.minWidth, w.minHeight, w.maxWidth, w.maxHeight,
          w.focused, w.floating)
      }.toSeq,
      currentPlacements = req.currentPlacements.map { p =>
        WindowPlacement(p.windowId, p.rect.map(r => Rect(r.x, r.y, r.width, r.height)).getOrElse(Rect(0, 0, 0, 0)))
      }.toSeq,
    )

  private def engineMode(m: pb.Mode): Mode = m match
    case pb.Mode.DWINDEL  => Mode.DwinDel
    case pb.Mode.MASTER   => Mode.Master
    case pb.Mode.MONOCLE  => Mode.Monocle
    case pb.Mode.FLOATING => Mode.Floating
    case pb.Mode.COLUMN   => Mode.Column
    case _                => Mode.DwinDel

  def main(args: Array[String]): Unit =
    val socketDir = Path.of(
      args.zipWithIndex.collectFirst { case (a, i) if i > 0 && args(i - 1) == "--socket-dir" => a }
        .orElse(sys.env.get("XDG_RUNTIME_DIR").map(_ + "/kylisi"))
        .getOrElse("/tmp/kylisi")
    )

    val client = DaemonClient.connect(socketDir, "fenster", "0.1.0")
    println(s"[fenster] connected: ${client.hello.serverName} ${client.hello.serverVersion} " +
      s"protocol=${client.hello.protocolVersion} caps=${client.hello.capabilities.mkString(",")}")

    val snapshot = client.requestSnapshot()
    println(s"[fenster] snapshot: epoch=${snapshot.epoch} mode=${snapshot.mode} " +
      s"windows=${snapshot.windows.size} fallbackActive=${snapshot.fallbackActive}")

    var tag = 0L
    var running = true
    while running do
      client.nextLayoutRequest(Duration.ofSeconds(30)) match
        case None => () // heartbeat/poll cadence
        case Some(req) =>
          val engine = engineFor(req.mode)
          engine match
            case None =>
              println(s"[fenster] request epoch=${req.epoch}: no engine for mode ${req.mode}, ignoring")
            case Some(eng) =>
              tag += 1
              val solution = eng.layout(toEngineRequest(req))
              val submit = pb.SubmitLayout(
                epoch = req.epoch,
                mode = req.mode,
                placements = solution.placements.map { p =>
                  pb.WindowPlacement(p.windowId, Some(pb.Rect(p.rect.x, p.rect.y, p.rect.width, p.rect.height)))
                },
                tag = tag,
              )
              val verdict = client.submitLayout(submit)
              verdict.reason match
                case pb.LayoutVerdict.Reason.ACCEPTED =>
                  println(s"[fenster] epoch=${req.epoch}: accepted (${solution.placements.size} windows, tag=$tag)")
                case pb.LayoutVerdict.Reason.STALE_EPOCH =>
                  val snap = client.requestSnapshot()
                  println(s"[fenster] epoch=${req.epoch}: stale; resnapshot at epoch=${snap.epoch}")
                case reason =>
                  println(s"[fenster] epoch=${req.epoch}: rejected (${reason}); awaiting next trigger")
