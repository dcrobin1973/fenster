pragma ComponentBehavior: Bound

import QtQuick
import QtQuick.Layouts
import Quickshell
import Quickshell.Wayland
import "../../Theme"
import "../../Services"
import "Widgets"

Scope {
    id: root

    Variants {
        model: Quickshell.screens

        delegate: Component {
            PanelWindow {
                id: bar
                required property var modelData

                screen: modelData
                anchors {
                    bottom: true
                    left: true
                    right: true
                }
                implicitHeight: Theme.barHeight
                color: Theme.taskbarBg
                WlrLayershell.namespace: "fenster-bar"

                RowLayout {
                    anchors.fill: parent
                    anchors.leftMargin: 4
                    anchors.rightMargin: 2
                    spacing: 0

                    StartButton {}

                    SearchButton {}

                    WorkspacesWidget {}

                    Item {
                        Layout.fillWidth: true
                    }

                    TrayWidget {}

                    VolumeButton {}

                    ClockWidget {}

                    PowerButton {}
                }
            }
        }
    }

    VolumeFlyout {
        id: flyout
    }
}
