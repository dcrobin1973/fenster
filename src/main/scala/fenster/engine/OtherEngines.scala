package fenster.engine

import LayoutUtil.{clampRect, floatPlacements, tileWindows}
import scala.collection.mutable

/** MASTER: lowest-id window left at ratio 1/2, equal-slice stack right,
  * floor/ceiling slices (last id takes the remainder), focus irrelevant.
  * Per conformance/SPEC.md. */
final class MasterEngine extends LayoutEngine:
  def name: String = "master"
  def supportedModes: Seq[Mode] = Seq(Mode.Master)

  def layout(full: LayoutRequest): LayoutSolution =
    val bounds  = full.output.logicalBounds
    // Floating windows pass through at the end (SPEC "Floating
    // windows"); the master and its stack are tiles only.
    val windows = tileWindows(full).sortBy(_.windowId)
    val masterW = bounds.width / 2

    if windows.isEmpty then
      return LayoutSolution(Mode.Master, floatPlacements(full, bounds))

    val out = mutable.ListBuffer[WindowPlacement]()
    val master = windows.head
    out += WindowPlacement(
      master.windowId,
      clampRect(Rect(bounds.x, bounds.y, masterW, bounds.height), master.minWidth, master.minHeight, bounds),
    )

    val stack = windows.tail
    if stack.nonEmpty then
      val n    = stack.length
      val sx   = bounds.x + masterW
      val sw   = bounds.width - masterW
      val base = bounds.height / n
      val rem  = bounds.height % n
      var y    = bounds.y
      stack.zipWithIndex.foreach { (w, i) =>
        val slice = base + (if i == n - 1 then rem else 0)
        out += WindowPlacement(w.windowId, clampRect(Rect(sx, y, sw, slice), w.minWidth, w.minHeight, bounds))
        y += slice
      }

    LayoutSolution(Mode.Master, out.toList ++ floatPlacements(full, bounds))

/** MONOCLE: every window maximized, focused window stacked on top. */
final class MonocleEngine extends LayoutEngine:
  def name: String = "monocle"
  def supportedModes: Seq[Mode] = Seq(Mode.Monocle)

  def layout(full: LayoutRequest): LayoutSolution =
    val bounds = full.output.logicalBounds
    // Tiles maximize, focused tile on top of them; floats pass through
    // and always stack above the tiles (SPEC "Floating windows").
    val tiles = tileWindows(full)
    var order  = tiles.map(_.windowId).sorted.distinct
    tiles.find(_.focused).foreach { f =>
      order = order.filterNot(_ == f.windowId) :+ f.windowId
    }
    val placements = order.map { id =>
      val (mw, mh) = tiles.find(_.windowId == id)
        .map(w => (w.minWidth, w.minHeight)).getOrElse((0, 0))
      WindowPlacement(id, clampRect(bounds, mw, mh, bounds))
    }
    LayoutSolution(Mode.Monocle, placements ++ floatPlacements(full, bounds))

/** FLOATING: committed geometry echoed; unplaced windows centered at min
  * size (half the output without hints); focused raised to the top. */
final class FloatingEngine extends LayoutEngine:
  def name: String = "floating"
  def supportedModes: Seq[Mode] = Seq(Mode.Floating)

  def layout(request: LayoutRequest): LayoutSolution =
    val bounds = request.output.logicalBounds
    val inRequest = request.windows.map(_.windowId).toSet

    var rects  = Map.empty[Long, Rect]
    val order  = mutable.ListBuffer[Long]()
    request.currentPlacements.foreach { p =>
      if inRequest(p.windowId) then
        rects += (p.windowId -> p.rect)
        order += p.windowId
    }

    request.windows.foreach { w =>
      if !rects.contains(w.windowId) then
        val pw = (if w.minWidth > 0 then w.minWidth else bounds.width / 2).min(bounds.width)
        val ph = (if w.minHeight > 0 then w.minHeight else bounds.height / 2).min(bounds.height)
        rects += (w.windowId ->
          clampRect(Rect(bounds.x + (bounds.width - pw) / 2, bounds.y + (bounds.height - ph) / 2, pw, ph),
                    w.minWidth, w.minHeight, bounds))
        order += w.windowId
    }

    request.windows.find(_.focused).foreach { f =>
      if order.contains(f.windowId) then
        order -= f.windowId
        order += f.windowId
      end if
    }

    LayoutSolution(Mode.Floating, order.toList.map(id => WindowPlacement(id, rects(id))))

/** COLUMN: KyLisi's vertical column frozen at scroll zero — full-width
  * equal-height slices top-to-bottom by id; placements list is
  * bottom-to-top (ids descending). */
final class ColumnEngine extends LayoutEngine:
  def name: String = "column"
  def supportedModes: Seq[Mode] = Seq(Mode.Column)

  def layout(full: LayoutRequest): LayoutSolution =
    val bounds  = full.output.logicalBounds
    // The column scrolls tiles only; floating windows pass through and
    // stack above them (SPEC "Floating windows").
    val windows = tileWindows(full).sortBy(_.windowId)
    if windows.isEmpty then return LayoutSolution(Mode.Column, floatPlacements(full, bounds))
    val n       = windows.length
    val base    = bounds.height / n
    val rem     = bounds.height % n

    val visual = mutable.ListBuffer[WindowPlacement]()
    var y = bounds.y
    windows.zipWithIndex.foreach { (w, i) =>
      val slice = base + (if i == n - 1 then rem else 0)
      visual += WindowPlacement(w.windowId,
        clampRect(Rect(bounds.x, y, bounds.width, slice), w.minWidth, w.minHeight, bounds))
      y += slice
    }

    // Tile placements are bottom-to-top (visual order reversed); floats
    // go on top, ids ascending.
    LayoutSolution(Mode.Column, visual.toList.reverse ++ floatPlacements(full, bounds))
