package fenster.engine

/** A rectangle in output-logical coordinates (mirrors kylisi-ipc Rect). */
final case class Rect(x: Int, y: Int, width: Int, height: Int)

/** What the server knows about a toplevel at trigger time. */
final case class WindowInfo(
    windowId: Long,
    appId: String,
    title: String,
    minWidth: Int,
    minHeight: Int,
    maxWidth: Int,
    maxHeight: Int,
    focused: Boolean,
    floating: Boolean,
)

final case class OutputInfo(outputId: Long, logicalBounds: Rect, name: String)

enum Mode:
  case DwinDel, Master, Monocle, Floating, Column

object Mode:
  /** Canonical mode cycle (MODE_CYCLE_REQUESTED):
    * DwinDel -> Master -> Monocle -> Floating -> Column -> DwinDel.
    * Mirrors kylisi-layout's Mode::cycle_next. */
  def cycleNext(m: Mode): Mode = m match
    case Mode.DwinDel  => Mode.Master
    case Mode.Master   => Mode.Monocle
    case Mode.Monocle  => Mode.Floating
    case Mode.Floating => Mode.Column
    case Mode.Column   => Mode.DwinDel

  def fromName(s: String): Option[Mode] = s match
    case "DWINDEL" => Some(DwinDel)
    case "MASTER"  => Some(Master)
    case "MONOCLE" => Some(Monocle)
    case "FLOATING" => Some(Floating)
    case "COLUMN"  => Some(Column)
    case _         => None

enum Trigger:
  case WindowAdded, WindowRemoved, FocusChanged, ModeCycleRequested,
    WorkspaceChanged, OutputChanged, GestureEnded, Initial

object Trigger:
  def fromName(s: String): Option[Trigger] = s match
    case "WINDOW_ADDED"          => Some(WindowAdded)
    case "WINDOW_REMOVED"        => Some(WindowRemoved)
    case "FOCUS_CHANGED"         => Some(FocusChanged)
    case "MODE_CYCLE_REQUESTED"  => Some(ModeCycleRequested)
    case "WORKSPACE_CHANGED"     => Some(WorkspaceChanged)
    case "OUTPUT_CHANGED"        => Some(OutputChanged)
    case "GESTURE_ENDED"         => Some(GestureEnded)
    case "INITIAL"               => Some(Initial)
    case _                       => None

final case class WindowPlacement(windowId: Long, rect: Rect)

/** A stateless layout request (mirrors kylisi-ipc LayoutRequest). */
final case class LayoutRequest(
    epoch: Long,
    trigger: Trigger,
    mode: Mode,
    output: OutputInfo,
    windows: Seq[WindowInfo],
    currentPlacements: Seq[WindowPlacement],
)

/** A complete target state: mode plus a placement for every window,
  * bottom-to-top stacking order. */
final case class LayoutSolution(mode: Mode, placements: Seq[WindowPlacement])

/** A layout engine. Implementations must be deterministic functions of
  * the request — the conformance suite enforces it, and so does the
  * watchdog contract with the Rust built-ins in KylisiWM. */
trait LayoutEngine:
  def name: String
  def supportedModes: Seq[Mode]
  def layout(request: LayoutRequest): LayoutSolution

/** Clamp a rect up to its min-size hints, then keep it inside `bounds`:
  * output bounds win over hints (conformance/SPEC.md). */
object LayoutUtil:
  /** The non-floating windows of a request (the tiling set). */
  def tileWindows(request: LayoutRequest): Seq[WindowInfo] =
    request.windows.filterNot(_.floating)

  /** Float placements for the tiling engines (SPEC "Floating windows"):
    * a floating window is excluded from tiling; it echoes its committed
    * rect or — without one — centers at its min size (half the output
    * without hints), like FLOATING's default. Floats are appended after
    * the tiles, ids ascending, so they always stack on top.
    * Mirrors kylisi-layout's float_placements. */
  def floatPlacements(request: LayoutRequest, bounds: Rect): List[WindowPlacement] =
    request.windows.filter(_.floating).sortBy(_.windowId).map { w =>
      val rect = request.currentPlacements
        .find(_.windowId == w.windowId).map(_.rect)
        .getOrElse {
          val pw = (if w.minWidth > 0 then w.minWidth else bounds.width / 2).min(bounds.width)
          val ph = (if w.minHeight > 0 then w.minHeight else bounds.height / 2).min(bounds.height)
          clampRect(
            Rect(bounds.x + (bounds.width - pw) / 2, bounds.y + (bounds.height - ph) / 2, pw, ph),
            w.minWidth, w.minHeight, bounds)
        }
      WindowPlacement(w.windowId, rect)
    }.toList

  def clampRect(r: Rect, minWidth: Int, minHeight: Int, bounds: Rect): Rect =
    val w  = math.max(math.max(r.width, minWidth), 0).min(bounds.width)
    val h  = math.max(math.max(r.height, minHeight), 0).min(bounds.height)
    val x  = r.x.min(bounds.x + bounds.width - w)
    val y  = r.y.min(bounds.y + bounds.height - h)
    Rect(x, y, w, h)

  /** Split a rect at ratio 1/2: first child gets the floor, second the
    * ceiling (SPEC "Geometry constants"). */
  def splitRect(r: Rect, horizontal: Boolean): (Rect, Rect) =
    if horizontal then
      val fw = r.width / 2
      (r.copy(width = fw), r.copy(x = r.x + fw, width = r.width - fw))
    else
      val fh = r.height / 2
      (r.copy(height = fh), r.copy(y = r.y + fh, height = r.height - fh))
