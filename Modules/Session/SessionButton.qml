import QtQuick
import "../../Theme"

Button {
    id: root

    property string label
    property string command

    signal triggered(string command)

    text: label
    implicitWidth: 180
    onClicked: root.triggered(command)

    background: Rectangle {
        radius: Theme.itemRadius
        color: root.hovered ? Theme.surfaceHover : Theme.surface
        border.color: Theme.border
        border.width: 1
    }

    contentItem: Text {
        text: root.text
        color: Theme.text
        horizontalAlignment: Text.AlignHCenter
        verticalAlignment: Text.AlignVCenter
        font.pixelSize: Theme.fontPixelSize
        font.family: Theme.fontFamily
    }
}
