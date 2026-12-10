package fenster.engine

import scala.collection.mutable

/** DWINDEL: binary-tree tiling per conformance/SPEC.md. Split axis
  * alternates with depth (0 = left/right, 1 = top/bottom, ...), ratio 1/2
  * with floor/ceiling halves; a new arrival takes the second half of its
  * anchor's leaf. The tree is reconstructed from `currentPlacements` so
  * requests stay stateless. */
final class DwindleEngine extends LayoutEngine:
  import LayoutUtil.*

  def name: String = "dwindle"
  def supportedModes: Seq[Mode] = Seq(Mode.DwinDel)

  private enum Node:
    case Leaf(id: Long)
    case Split(horizontal: Boolean, first: Node, second: Node)

  private def center(r: Rect): (Long, Long) =
    (r.x.toLong + r.width / 2L, r.y.toLong + r.height / 2L)

  /** Rebuild the tree implied by committed placements (union region;
    * partition by center point; index-split fallback keeps totality). */
  private def reconstruct(region: Rect, depth: Int, items: Seq[(Long, Rect)]): Node =
    if items.length == 1 then Node.Leaf(items.head._1)
    else
      val horizontal = depth % 2 == 0
      val (firstRegion, secondRegion) = splitRect(region, horizontal)
      val (first, second) = items.partition { case (_, r) =>
        val (cx, cy) = center(r)
        if horizontal then cx < (firstRegion.x + firstRegion.width).toLong
        else cy < (firstRegion.y + firstRegion.height).toLong
      }
      if first.isEmpty || second.isEmpty then
        val mid = items.length / 2
        Node.Split(
          horizontal,
          reconstruct(region, depth + 1, items.take(mid)),
          reconstruct(region, depth + 1, items.drop(mid)),
        )
      else
        Node.Split(
          horizontal,
          reconstruct(firstRegion, depth + 1, first),
          reconstruct(secondRegion, depth + 1, second),
        )

  /** Split `anchor`'s leaf so `newId` takes its second half. */
  private def insertNew(node: Node, anchor: Long, newId: Long, depth: Int): Node =
    node match
      case Node.Leaf(id) if id == anchor =>
        Node.Split(depth % 2 == 0, Node.Leaf(anchor), Node.Leaf(newId))
      case leaf: Node.Leaf => leaf
      case Node.Split(h, first, second) =>
        Node.Split(h, insertNew(first, anchor, newId, depth + 1),
                   insertNew(second, anchor, newId, depth + 1))

  private def union(rects: Seq[Rect]): Rect =
    val minX = rects.map(_.x).min
    val minY = rects.map(_.y).min
    val maxW = rects.map(r => r.x + r.width).max
    val maxH = rects.map(r => r.y + r.height).max
    Rect(minX, minY, maxW - minX, maxH - minY)

  private def assign(
      node: Node,
      region: Rect,
      depth: Int,
      bounds: Rect,
      hints: Long => (Int, Int),
      out: mutable.ListBuffer[WindowPlacement],
  ): Unit =
    node match
      case Node.Leaf(id) =>
        val (mw, mh) = hints(id)
        out += WindowPlacement(id, clampRect(region, mw, mh, bounds))
      case Node.Split(h, first, second) =>
        val (fr, sr) = splitRect(region, h)
        assign(first, fr, depth + 1, bounds, hints, out)
        assign(second, sr, depth + 1, bounds, hints, out)

  def layout(full: LayoutRequest): LayoutSolution =
    val bounds = full.output.logicalBounds
    // Floating windows never join the tree; they pass through at the end
    // (SPEC "Floating windows"). `request` below is tiles-only.
    val request = full.copy(windows = tileWindows(full))
    if request.windows.isEmpty then
      return LayoutSolution(Mode.DwinDel, floatPlacements(full, bounds))
    val inRequest                              = request.windows.map(_.windowId).toSet
    val committed = request.currentPlacements.filter(p => inRequest(p.windowId))
    val newIds =
      request.windows.filter(w => !request.currentPlacements.exists(_.windowId == w.windowId))
        .map(_.windowId)

    var tree: Option[Node] = None
    if committed.nonEmpty then
      tree = Some(reconstruct(union(committed.map(_.rect)), 0, committed.map(p => (p.windowId, p.rect))))

    val anchor = request.windows.find(_.focused).map(_.windowId)
      .orElse(committed.lastOption.map(_.windowId))

    for newId <- newIds do
      tree match
        case None => tree = Some(Node.Leaf(newId))
        case Some(t) =>
          tree = Some(anchor match
            case Some(a) => insertNew(t, a, newId, 0)
            case None    => Node.Leaf(newId)
          )

    val hints: Long => (Int, Int) = id =>
      request.windows.find(_.windowId == id).map(w => (w.minWidth, w.minHeight)).getOrElse((0, 0))

    val out = mutable.ListBuffer[WindowPlacement]()
    tree.foreach(t => assign(t, bounds, 0, bounds, hints, out))

    // Stacking: tiles ordered by window id ascending (SPEC), then floats
    // on top, ids ascending.
    LayoutSolution(Mode.DwinDel, out.toList.sortBy(_.windowId) ++ floatPlacements(full, bounds))
