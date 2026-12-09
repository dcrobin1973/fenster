package fenster.wire

import java.io.{DataInputStream, DataOutputStream, IOException}
import java.nio.channels.{Channels, SocketChannel}
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.{LinkedBlockingQueue, TimeUnit}
import kylisi.v1.*

/** Frame codec per kylisi-ipc docs/TRANSPORT.md:
  * `[u32 LE payload_len][u16 LE msg_id][protobuf payload]`, 1 MiB cap. */
object Wire:
  final val MaxPayload = 1024 * 1024

  object MessageId:
    final val ClientHello     = 0x0001
    final val ServerHello     = 0x0002
    final val HandshakeError  = 0x0003
    final val Ping            = 0x0010
    final val Pong            = 0x0011
    final val SubmitLayout    = 0x0101
    final val RequestSnapshot = 0x0102
    final val CommandError    = 0x1000
    final val LayoutVerdict   = 0x1001
    final val Snapshot        = 0x1002
    final val LayoutRequest   = 0x2001
    final val AuthorityNotice = 0x2002
    final val GestureTentative = 0x2003

  def writeFrame(out: DataOutputStream, msgId: Int, payload: Array[Byte]): Unit =
    out.write(payload.length & 0xff)
    out.write((payload.length >> 8) & 0xff)
    out.write((payload.length >> 16) & 0xff)
    out.write((payload.length >> 24) & 0xff)
    out.write(msgId & 0xff)
    out.write((msgId >> 8) & 0xff)
    out.write(payload)
    out.flush()

  def readFrame(in: DataInputStream): (Int, Array[Byte]) =
    val b0 = in.read(); val b1 = in.read(); val b2 = in.read(); val b3 = in.read()
    if b0 < 0 || b1 < 0 || b2 < 0 || b3 < 0 then throw new IOException("connection closed")
    val len = b0 | (b1 << 8) | (b2 << 16) | (b3 << 24)
    if len < 0 || len > MaxPayload then
      throw new IOException(s"frame length out of range: $len")
    val lo = in.read(); val hi = in.read()
    if lo < 0 || hi < 0 then throw new IOException("connection closed")
    val msgId = lo | (hi << 8)
    val payload = Array.ofDim[Byte](len)
    in.readFully(payload)
    (msgId, payload)

/** The daemon-side kylisi-ipc client: one blocking connection per channel,
  * handshake on both, request/response on ctl; evt is drained by a reader
  * thread into a queue so the daemon's event waits can time out. */
final class DaemonClient private (
    val hello: ServerHello,
    ctlOut: DataOutputStream,
    ctlIn: DataInputStream,
    private val eventQueue: LinkedBlockingQueue[(Int, Array[Byte])],
):

  def ping(token: Long): Long =
    Wire.writeFrame(ctlOut, Wire.MessageId.Ping, Ping(token = token).toByteArray)
    val (id, payload) = Wire.readFrame(ctlIn)
    require(id == Wire.MessageId.Pong, s"expected Pong, got 0x${id.toHexString}")
    Pong.parseFrom(payload).token

  def requestSnapshot(): Snapshot =
    Wire.writeFrame(ctlOut, Wire.MessageId.RequestSnapshot, RequestSnapshot().toByteArray)
    val (id, payload) = Wire.readFrame(ctlIn)
    id match
      case Wire.MessageId.Snapshot => Snapshot.parseFrom(payload)
      case Wire.MessageId.CommandError =>
        throw IOException(s"command error: ${CommandError.parseFrom(payload).detail}")
      case other => throw IOException(s"expected Snapshot, got 0x${other.toHexString}")

  def submitLayout(solution: SubmitLayout): LayoutVerdict =
    Wire.writeFrame(ctlOut, Wire.MessageId.SubmitLayout, solution.toByteArray)
    val (id, payload) = Wire.readFrame(ctlIn)
    id match
      case Wire.MessageId.LayoutVerdict => LayoutVerdict.parseFrom(payload)
      case Wire.MessageId.CommandError =>
        throw IOException(s"command error: ${CommandError.parseFrom(payload).detail}")
      case other => throw IOException(s"expected LayoutVerdict, got 0x${other.toHexString}")

  /** Block until an event frame arrives; None on timeout. */
  def readEvent(timeout: Duration): Option[(Int, Array[Byte])] =
    Option(eventQueue.poll(timeout.toMillis, TimeUnit.MILLISECONDS))

  /** Wait for the next LayoutRequest, skipping other events. */
  def nextLayoutRequest(timeout: Duration): Option[LayoutRequest] =
    val deadline = System.nanoTime + timeout.toNanos
    var result: Option[LayoutRequest] = None
    while result.isEmpty && System.nanoTime < deadline do
      readEvent(Duration.ofNanos(math.max(1, deadline - System.nanoTime))).foreach { (id, payload) =>
        if id == Wire.MessageId.LayoutRequest then result = Some(LayoutRequest.parseFrom(payload))
      }
    result

object DaemonClient:
  private def connectSocket(path: Path): (DataInputStream, DataOutputStream, SocketChannel) =
    val ch = SocketChannel.open(java.net.UnixDomainSocketAddress.of(path))
    ch.configureBlocking(true)
    (
      new DataInputStream(Channels.newInputStream(ch)),
      new DataOutputStream(Channels.newOutputStream(ch)),
      ch,
    )

  private def handshake(
      in: DataInputStream,
      out: DataOutputStream,
      name: String,
      version: String,
      protocolMin: Int,
      protocolMax: Int,
      capabilities: Seq[String],
  ): ServerHello =
    Wire.writeFrame(out, Wire.MessageId.ClientHello,
      ClientHello(
        protocolMin = protocolMin,
        protocolMax = protocolMax,
        clientName = name,
        clientVersion = version,
        capabilities = capabilities,
      ).toByteArray)
    val (id, payload) = Wire.readFrame(in)
    id match
      case Wire.MessageId.ServerHello => ServerHello.parseFrom(payload)
      case Wire.MessageId.HandshakeError =>
        val e = HandshakeError.parseFrom(payload)
        throw IOException(s"handshake refused: ${e.reason} ${e.detail}")
      case other => throw IOException(s"expected ServerHello, got 0x${other.toHexString}")

  def connect(
      socketDir: Path,
      name: String,
      version: String,
      protocolMin: Int = 1,
      protocolMax: Int = 1,
      capabilities: Seq[String] = Seq("layout"),
  ): DaemonClient =
    val (ctlIn, ctlOut, _)       = connectSocket(socketDir.resolve("ctl"))
    val (evtIn, evtOut, evtChan) = connectSocket(socketDir.resolve("evt"))
    val helloCtl = handshake(ctlIn, ctlOut, name, version, protocolMin, protocolMax, capabilities)
    handshake(evtIn, evtOut, name, version, protocolMin, protocolMax, capabilities)

    val queue = LinkedBlockingQueue[(Int, Array[Byte])]()
    val reader = Thread(() =>
      try
        var go = true
        while go do
          try
            val frame = Wire.readFrame(evtIn)
            queue.put(frame)
          catch case _: IOException => go = false
      catch case _: Throwable => (),
      "fenster-evt-reader",
    )
    reader.setDaemon(true)
    reader.start()
    DaemonClient(helloCtl, ctlOut, ctlIn, queue)
