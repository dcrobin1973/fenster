import QtQuick
import QtQuick.Layouts
import Quickshell
import "../../../Theme"

ColumnLayout {
    id: root
    spacing: 0

    SystemClock {
        id: clock
        precision: SystemClockMinutes
    }

    Text {
        Layout.alignment: Qt.AlignHCenter
        text: Qt.formatDateTime(clock.time, "HH:mm")
        color: Theme.text
        font.pixelSize: Theme.fontPixelSize - 1
        font.family: Theme.fontFamily
    }

    Text {
        Layout.alignment: Qt.AlignHCenter
        text: Qt.formatDateTime(clock.time, "dd/MM/yyyy")
        color: Theme.text
        font.pixelSize: Theme.fontPixelSize - 4
        font.family: Theme.fontFamily
    }
}
