pragma Singleton

import QtQuick
import Quickshell
import Quickshell.Io

Singleton {
    id: root

    property int volume: 0

    function setVolume(v: int): void {
        const clamped = Math.max(0, Math.min(100, Math.round(v)));
        root.volume = clamped;
        setVolProc.target = clamped;
        setVolProc.running = true;
    }

    function toggleMute(): void {
        muteProc.running = true;
        refresh();
    }

    function refresh(): void {
        getVolProc.running = true;
    }

    Component.onCompleted: refresh()

    Process {
        id: getVolProc
        running: false
        command: ["sh", "-c",
            "pamixer --get-volume 2>/dev/null || wpctl get-volume @DEFAULT_AUDIO_SINK@ 2>/dev/null "
            + "| grep -oE '[0-9]+\\.?[0-9]*' | head -n1 | awk -F. '{printf \"%d\", ($1*100)}'"]
        stdout: StdioCollector {
            onStreamFinished: {
                const parsed = parseInt(this.text.trim(), 10);
                if (!isNaN(parsed))
                    root.volume = parsed;
            }
        }
    }

    Process {
        id: setVolProc
        running: false
        property int target: 0
        command: ["sh", "-c",
            "pamixer --set-volume " + target + " 2>/dev/null || "
            + "wpctl set-volume @DEFAULT_AUDIO_SINK@ " + target + "% 2>/dev/null"]
    }

    Process {
        id: muteProc
        running: false
        command: ["sh", "-c",
            "pamixer --toggle-mute 2>/dev/null || "
            + "wpctl set-mute @DEFAULT_AUDIO_SINK@ toggle 2>/dev/null"]
    }

    Timer {
        interval: 2000
        running: true
        repeat: true
        onTriggered: root.refresh()
    }
}
