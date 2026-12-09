# fenster

The layout-policy daemon and Windows 10-style desktop shell of the
KylisiWM stack. Fenster is the Scala half of the two-process hybrid:
it connects to a KylisiWM compositor over the versioned
[kylisi-ipc] contract, answers `LayoutRequest`s with layout solutions,
and (in later sessions) drives the taskbar / Start menu / switcher shell.

[kylisi-ipc]: https://github.com/dcrobin1973/kylisi-ipc

## Layout engines

`fenster.engine` implements the five baseline modes (dwindle, master,
monocle, floating, column) exactly per the shared conformance suite —
they must produce layouts identical to the Rust built-ins in KylisiWM,
so authority transfer never moves a window.

Run the conformance suite against the schema repo's cases:

```bash
sbt "runMain fenster.conformance.ConformanceRunner ~/Projects/kylisi-ipc/conformance/cases"
```

## Daemon

```bash
sbt "runMain fenster.Daemon --socket-dir /tmp/kylisi"
```

Connects to `$dir/ctl` and `$dir/evt`, handshakes with the `layout`
capability, snapshots the compositor state, and answers every
`LayoutRequest` with a solution.

## Status

Session 7 skeleton: engines + conformance runner + daemon. Shell UI,
rules engine, and tray come in later sessions.
