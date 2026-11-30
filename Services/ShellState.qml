pragma Singleton

import QtQuick

Singleton {
    id: root

    property bool startMenuOpen: false
    property bool volumeFlyoutOpen: false
    property bool sessionPopupOpen: false
    property string search: ""

    function toggleStartMenu(): void {
        root.startMenuOpen = !root.startMenuOpen
        root.volumeFlyoutOpen = false
        if (root.startMenuOpen)
            root.search = ""
    }

    function closeAll(): void {
        root.startMenuOpen = false
        root.volumeFlyoutOpen = false
    }
}
