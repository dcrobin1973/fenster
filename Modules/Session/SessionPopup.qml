pragma ComponentBehavior: Bound

import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import Quickshell
import Quickshell.Hyprland
import Quickshell.Wayland
import "../../Theme"
import "../../Services"

PanelWindow {
    id: overlay

    visible: ShellState.sessionPopupOpen
    screen: Quickshell.primaryScreen
    anchors {
        top: true
        bottom: true
        left: true
        right: true
    }
    exclusiveZone: 0
    color: "transparent"
    WlrLayershell.namespace: "fenster-session"
    WlrLayershell.layer: WlrLayer.Overlay
    WlrLayershell.keyboardFocus: WlrKeyboardFocus.Exclusive

    function run(cmd): void {
        ShellState.sessionPopupOpen = false;
        Quickshell.execDetached(["sh", "-c", cmd]);
    }

    Rectangle {
        anchors.fill: parent
        color: Theme.scrim

        MouseArea {
            anchors.fill: parent
            onClicked: ShellState.sessionPopupOpen = false
        }

        Rectangle {
            anchors.centerIn: parent
            width: sessionColumn.implicitWidth + 48
            height: sessionColumn.implicitHeight + 48
            radius: Theme.menuRadius
            color: Theme.surface
            border.color: Theme.border
            border.width: 1

            ColumnLayout {
                id: sessionColumn
                anchors.centerIn: parent
                spacing: 10

                Text {
                    Layout.alignment: Qt.AlignHCenter
                    text: qsTr("What do you want to do?")
                    color: Theme.text
                    font.pixelSize: Theme.fontPixelSize + 2
                    font.family: Theme.fontFamily
                }

                SessionButton {
                    label: qsTr("Lock")
                    command: "hyprlock 2>/dev/null || loginctl lock-session"
                    onTriggered: cmd => overlay.run(cmd)
                }

                SessionButton {
                    label: qsTr("Log out")
                    command: "hyprctl dispatch exit"
                    onTriggered: cmd => overlay.run(cmd)
                }

                SessionButton {
                    label: qsTr("Restart")
                    command: "systemctl reboot"
                    onTriggered: cmd => overlay.run(cmd)
                }

                SessionButton {
                    label: qsTr("Shut down")
                    command: "systemctl poweroff"
                    onTriggered: cmd => overlay.run(cmd)
                }

                Button {
                    Layout.alignment: Qt.AlignHCenter
                    text: qsTr("Cancel")
                    onClicked: ShellState.sessionPopupOpen = false
                }
            }
        }
    }
}
