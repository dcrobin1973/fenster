pragma Singleton

import QtQuick

Singleton {
    id: root

    property int barHeight: 40
    property int menuGap: 8
    property int menuRadius: 6
    property int itemRadius: 3
    property int fontPixelSize: 13

    property color accent: "#0078D7"
    property color accentPressed: "#005A9E"
    property color text: "#F2F2F2"
    property color textDim: "#9E9E9E"

    property color taskbarBg: "#EE101014"
    property color menuBg: "#F2141418"
    property color surface: "#FF1F1F26"
    property color surfaceHover: "#FF2A2A33"
    property color border: "#33333B"
    property color scrim: "#99000000"

    property string fontFamily: "Segoe UI, Ubuntu, Noto Sans, sans-serif"
}
