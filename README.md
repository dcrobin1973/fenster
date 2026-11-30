# Fenster

A Quickshell shell for Hyprland/Wayland, styled after the Windows 10 desktop and
structured like [Noctalia](https://github.com/noctalia-dev/noctalia-shell).

![quickshell](https://img.shields.io/badge/shell-Quickshell-blue)

## Features

- **Taskbar** on every screen: start button, search, Hyprland workspace switcher,
  system tray, volume flyout, clock and power button — Windows 10 colors and layout.
- **Start menu**: app search + tile grid built from desktop entries, Enter launches
  the first match, closes on outside click (`HyprlandFocusGrab`).
- **Volume flyout** with a slider, driven by `pamixer` (falls back to `wpctl`).
- **Notification toasts** (top-right, Windows 10 style) via the Quickshell
  notification server.
- **Session dialog** (Lock / Log out / Restart / Shut down).

## Requirements

- [Quickshell](https://quickshell.outfoxxed.me/) (git master or a recent release)
- Qt 6 (QtQuick, QtQuick.Controls)
- Hyprland
- `pamixer` or `wpctl` (volume), `hyprlock` (optional lock screen)

## Install

Clone the repo wherever you keep your dotfiles, e.g.:

```sh
git clone https://github.com/dcrobin1973/fenster ~/.config/fenster
```

Run it:

```sh
qs -p ~/.config/fenster
```

Autostart with Hyprland in `hyprland.conf`:

```ini
exec-once = qs -p ~/.config/fenster
```

## Configuration

Colors, sizes and fonts live in `Theme/Theme.qml` (accent `#0078D7`,
taskbar `#101014`, etc.). Runtime state (open menus, search text) lives in
`Services/ShellState.qml`; volume handling lives in `Services/Audio.qml`.

## Structure

```
shell.qml                    entry point
Theme/Theme.qml              singleton: colors, sizes, fonts
Services/                    singletons: ShellState, Audio
Modules/Bar/                 taskbar (per-screen PanelWindow)
Modules/Bar/Widgets/         start button, workspaces, tray, clock, ...
Modules/Bar/VolumeFlyout.qml volume slider flyout
Modules/StartMenu/           search + app tiles
Modules/Session/             power dialog
Modules/Notifications/       toast popups
```

## License

MIT — see [LICENSE](LICENSE).
