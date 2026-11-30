import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import Quickshell
import Quickshell.Hyprland
import Quickshell.Wayland
import "../../Theme"
import "../../Services"

PanelWindow {
    id: flyout

    visible: ShellState.volumeFlyoutOpen
    screen: Quickshell.primaryScreen
    anchors {
        bottom: true
        right: true
    }
    margins {
        bottom: Theme.barHeight + Theme.menuGap
        right: 12
    }
    width: 320
    height: 88
    exclusiveZone: 0
    color: "transparent"
    WlrLayershell.namespace: "fenster-volume"

    HyprlandFocusGrab {
        windows: [flyout]
        active: flyout.visible
        onCleared: ShellState.volumeFlyoutOpen = false
    }

    Rectangle {
        anchors.fill: parent
        radius: Theme.menuRadius
        color: Theme.menuBg
        border.color: Theme.border
        border.width: 1

        ColumnLayout {
            anchors.fill: parent
            anchors.margins: 12
            spacing: 8

            Text {
                text: qsTr("Speakers  ") + Audio.volume + "%"
                color: Theme.textDim
                font.pixelSize: Theme.fontPixelSize - 2
                font.family: Theme.fontFamily
            }

            Slider {
                id: slider
                Layout.fillWidth: true
                value: Audio.volume
                onMoved: Audio.setVolume(slider.value)
            }
        }
    }
}
