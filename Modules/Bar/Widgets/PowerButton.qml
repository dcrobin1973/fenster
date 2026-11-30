import QtQuick
import Quickshell
import Quickshell.Widgets
import "../../../Theme"
import "../../../Services"

Item {
    id: root
    width: 32
    height: Theme.barHeight

    Rectangle {
        anchors.fill: parent
        color: mouseArea.containsMouse ? Theme.surfaceHover : "transparent"
    }

    IconImage {
        anchors.centerIn: parent
        width: 16
        height: 16
        source: "system-shutdown"
    }

    MouseArea {
        id: mouseArea
        anchors.fill: parent
        hoverEnabled: true
        onClicked: {
            ShellState.sessionPopupOpen = !ShellState.sessionPopupOpen;
            ShellState.closeAll();
        }
    }
}
