pragma ComponentBehavior: Bound

import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import Quickshell
import Quickshell.Hyprland
import Quickshell.Wayland
import Quickshell.Widgets
import "../../Theme"
import "../../Services"

PanelWindow {
    id: menu

    visible: ShellState.startMenuOpen
    screen: Quickshell.primaryScreen
    anchors {
        bottom: true
        left: true
    }
    margins {
        bottom: Theme.barHeight + Theme.menuGap
        left: 8
    }
    implicitWidth: 600
    implicitHeight: 640
    exclusiveZone: 0
    color: "transparent"
    WlrLayershell.namespace: "fenster-start"
    WlrLayershell.layer: WlrLayer.Overlay
    WlrLayershell.keyboardFocus: ShellState.startMenuOpen
        ? WlrKeyboardFocus.Exclusive
        : WlrKeyboardFocus.None

    HyprlandFocusGrab {
        windows: [menu]
        active: menu.visible
        onCleared: ShellState.startMenuOpen = false
    }

    function launch(entry): void {
        const cmd = (entry.exec ?? "").replace(/%[a-zA-Z]/g, "").trim();
        if (cmd.length > 0)
            Quickshell.execDetached(["sh", "-c", cmd]);
        ShellState.startMenuOpen = false;
    }

    readonly property var apps: {
        const term = ShellState.search.toLowerCase();
        const all = DesktopEntries.applications.values;
        const list = all.filter(e => !e.noDisplay
            && (!e.name || e.name.toLowerCase().includes(term)));
        list.sort((a, b) => (a.name ?? "").localeCompare(b.name ?? ""));
        return list;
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
            spacing: 12

            TextField {
                id: searchField
                Layout.fillWidth: true
                Layout.preferredHeight: 34
                placeholderText: qsTr("Type here to search")
                text: ShellState.search
                color: Theme.text
                font.pixelSize: Theme.fontPixelSize
                font.family: Theme.fontFamily
                background: Rectangle {
                    radius: Theme.itemRadius
                    color: Theme.surface
                    border.color: searchField.activeFocus ? Theme.accent : Theme.border
                    border.width: 1
                }
                onTextChanged: ShellState.search = text
                onAccepted: {
                    if (menu.apps.length > 0)
                        menu.launch(menu.apps[0]);
                }
            }

            Flickable {
                id: flick
                Layout.fillWidth: true
                Layout.fillHeight: true
                contentWidth: width
                contentHeight: grid.implicitHeight
                clip: true

                GridLayout {
                    id: grid
                    width: flick.width
                    columns: 4
                    columnSpacing: 8
                    rowSpacing: 8

                    Repeater {
                        model: menu.apps

                        delegate: Component {
                            Rectangle {
                                id: tile
                                required property var modelData

                                Layout.fillWidth: true
                                implicitHeight: 108
                                radius: Theme.itemRadius
                                color: mouseArea.containsMouse ? Theme.surfaceHover : Theme.surface

                                ColumnLayout {
                                    anchors.centerIn: parent
                                    spacing: 6

                                    IconImage {
                                        Layout.alignment: Qt.AlignHCenter
                                        implicitWidth: 40
                                        implicitHeight: 40
                                        source: tile.modelData.icon ?? ""
                                    }

                                    Text {
                                        Layout.alignment: Qt.AlignHCenter
                                        Layout.maximumWidth: 128
                                        text: tile.modelData.name ?? ""
                                        color: Theme.text
                                        font.pixelSize: Theme.fontPixelSize - 2
                                        font.family: Theme.fontFamily
                                        elide: Text.ElideRight
                                    }
                                }

                                MouseArea {
                                    id: mouseArea
                                    anchors.fill: parent
                                    hoverEnabled: true
                                    onClicked: menu.launch(tile.modelData)
                                }
                            }
                        }
                    }
                }

                ScrollBar.vertical: ScrollBar {}
            }

            RowLayout {
                Layout.fillWidth: true
                spacing: 8

                Text {
                    Layout.fillWidth: true
                    text: Qt.formatDateTime(new Date(), "dddd, d MMMM yyyy")
                    color: Theme.textDim
                    font.pixelSize: Theme.fontPixelSize - 2
                    font.family: Theme.fontFamily
                }

                Button {
                    text: qsTr("Power")
                    onClicked: {
                        ShellState.startMenuOpen = false;
                        ShellState.sessionPopupOpen = true;
                    }
                }
            }
        }
    }
}
