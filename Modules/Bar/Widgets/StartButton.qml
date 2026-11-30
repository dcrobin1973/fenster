import QtQuick
import QtQuick.Layouts
import Quickshell
import "../../../Theme"
import "../../../Services"

Rectangle {
    id: root
    implicitWidth: 48
    implicitHeight: Theme.barHeight
    color: mouseArea.pressed ? Theme.accentPressed
        : (mouseArea.containsMouse ? Theme.surfaceHover : Theme.accent)

    MouseArea {
        id: mouseArea
        anchors.fill: parent
        hoverEnabled: true
        onClicked: ShellState.toggleStartMenu()
    }

    ColumnLayout {
        anchors.centerIn: parent
        spacing: 2

        RowLayout {
            spacing: 2

            Rectangle { width: 8; height: 8; color: Theme.text }
            Rectangle { width: 8; height: 8; color: Theme.text }
        }

        RowLayout {
            spacing: 2

            Rectangle { width: 8; height: 8; color: Theme.text }
            Rectangle { width: 8; height: 8; color: Theme.text }
        }
    }
}
