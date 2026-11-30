pragma ComponentBehavior: Bound

import QtQuick
import QtQuick.Layouts
import Quickshell
import Quickshell.Wayland
import Quickshell.Widgets
import Quickshell.Services.Notifications
import "../../Theme"

Scope {
    id: root

    property var toasts: []

    function pushToast(notif): void {
        const timeout = notif.expireTimeout > 0 ? notif.expireTimeout : 5000;
        const toast = {
            id: Date.now() + Math.random(),
            summary: notif.summary ?? "",
            body: notif.body ?? "",
            appName: notif.appName ?? "",
            appIcon: notif.appIcon ?? "",
            expiresAt: Date.now() + timeout
        };
        root.toasts = [toast, ...root.toasts].slice(0, 5);
    }

    function dismiss(id): void {
        root.toasts = root.toasts.filter(t => t.id !== id);
    }

    NotificationServer {
        onNotification: notif => root.pushToast(notif)
    }

    Timer {
        interval: 500
        running: true
        repeat: true
        onTriggered: {
            const now = Date.now();
            const expired = root.toasts.filter(t => t.expiresAt <= now);
            for (const t of expired)
                root.dismiss(t.id);
        }
    }

    PanelWindow {
        id: popupArea

        screen: Quickshell.primaryScreen
        anchors {
            top: true
            right: true
        }
        margins.top: 12
        margins.right: 12
        width: 360
        implicitHeight: column.implicitHeight
        exclusiveZone: 0
        color: "transparent"
        WlrLayershell.namespace: "fenster-notifications"

        ColumnLayout {
            id: column
            anchors.top: parent.top
            anchors.left: parent.left
            anchors.right: parent.right
            spacing: 8

            Repeater {
                model: root.toasts

                delegate: Component {
                    Rectangle {
                        id: toast
                        required property var modelData

                        Layout.fillWidth: true
                        implicitHeight: Math.max(64, content.implicitHeight + 20)
                        radius: Theme.menuRadius
                        color: Theme.menuBg
                        border.color: Theme.border
                        border.width: 1

                        RowLayout {
                            id: content
                            anchors.fill: parent
                            anchors.margins: 10
                            spacing: 10

                            IconImage {
                                Layout.alignment: Qt.AlignTop
                                implicitWidth: 24
                                implicitHeight: 24
                                source: toast.modelData.appIcon.length > 0
                                    ? Quickshell.iconPath(toast.modelData.appIcon)
                                    : "dialog-information"
                            }

                            ColumnLayout {
                                Layout.fillWidth: true
                                spacing: 2

                                Text {
                                    Layout.fillWidth: true
                                    text: toast.modelData.appName.length > 0
                                        ? toast.modelData.appName
                                        : qsTr("Notification")
                                    color: Theme.textDim
                                    font.pixelSize: Theme.fontPixelSize - 3
                                    font.family: Theme.fontFamily
                                    elide: Text.ElideRight
                                }

                                Text {
                                    Layout.fillWidth: true
                                    text: toast.modelData.summary
                                    color: Theme.text
                                    font.pixelSize: Theme.fontPixelSize
                                    font.family: Theme.fontFamily
                                    font.bold: true
                                    elide: Text.ElideRight
                                }

                                Text {
                                    Layout.fillWidth: true
                                    visible: toast.modelData.body.length > 0
                                    text: toast.modelData.body
                                    color: Theme.text
                                    font.pixelSize: Theme.fontPixelSize - 2
                                    font.family: Theme.fontFamily
                                    wrapMode: Text.Wrap
                                    elide: Text.ElideRight
                                    maximumLineCount: 4
                                }
                            }
                        }

                        MouseArea {
                            anchors.fill: parent
                            onClicked: root.dismiss(toast.modelData.id)
                        }
                    }
                }
            }
        }
    }
}
