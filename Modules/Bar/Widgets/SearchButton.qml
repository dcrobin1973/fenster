import QtQuick
import Quickshell
import "../../../Theme"
import "../../../Services"

Item {
    id: root
    implicitWidth: 36
    implicitHeight: Theme.barHeight

    Rectangle {
        id: bg
        anchors.fill: parent
        color: mouseArea.containsMouse ? Theme.surfaceHover : "transparent"
    }

    Text {
        anchors.centerIn: parent
        text: "🔍"
        color: Theme.text
        font.pixelSize: Theme.fontPixelSize
    }

    MouseArea {
        id: mouseArea
        anchors.fill: parent
        hoverEnabled: true
        onClicked: ShellState.toggleStartMenu()
    }
}
