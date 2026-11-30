pragma ComponentBehavior: Bound

import QtQuick
import Quickshell
import Quickshell.Hyprland
import "../../../Theme"

Item {
    id: root
    implicitHeight: Theme.barHeight

    Row {
        id: row
        anchors.centerIn: parent
        spacing: 2

        Repeater {
            model: {
                const list = Hyprland.workspaces.values.slice();
                list.sort((a, b) => a.id - b.id);
                return list;
            }

            delegate: Component {
                Rectangle {
                    id: ws
                    required property var modelData

                    readonly property bool active: Hyprland.focusedMonitor?.activeWorkspace?.id === modelData.id

                    width: 26
                    height: 26
                    radius: Theme.itemRadius
                    color: mouseArea.containsMouse ? Theme.surfaceHover
                        : (active ? Theme.accent : "transparent")

                    Text {
                        anchors.centerIn: parent
                        text: String(ws.modelData.id)
                        color: Theme.text
                        font.pixelSize: Theme.fontPixelSize - 1
                    }

                    MouseArea {
                        id: mouseArea
                        anchors.fill: parent
                        hoverEnabled: true
                        onClicked: Hyprland.dispatch("workspace " + ws.modelData.id)
                    }
                }
            }
        }
    }

    // keep an implicit width so the bar lays out correctly
    implicitWidth: row.implicitWidth
}
