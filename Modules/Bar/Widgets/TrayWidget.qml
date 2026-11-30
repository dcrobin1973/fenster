pragma ComponentBehavior: Bound

import QtQuick
import QtQuick.Controls
import Quickshell
import Quickshell.Widgets
import Quickshell.Services.SystemTray
import "../../../Theme"

Row {
    id: root
    spacing: 4

    Repeater {
        model: SystemTray.items.values

        delegate: Component {
            Item {
                id: trayItem
                required property var modelData

                width: 24
                height: 24

                Rectangle {
                    id: bg
                    anchors.fill: parent
                    radius: Theme.itemRadius
                    color: mouseArea.containsMouse ? Theme.surfaceHover : "transparent"
                }

                IconImage {
                    anchors.centerIn: parent
                    width: 16
                    height: 16
                    source: trayItem.modelData.icon
                }

                MouseArea {
                    id: mouseArea
                    anchors.fill: parent
                    hoverEnabled: true
                    onClicked: trayItem.modelData.activate()
                }

                ToolTip {
                    visible: mouseArea.containsMouse
                    text: trayItem.modelData.tooltipTitle
                        ?? trayItem.modelData.title ?? ""
                }
            }
        }
    }
}
