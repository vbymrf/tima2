package io.tima.core.words

/** Английские надписи группы [AppearanceWords] — `EnglishWords.appearance`. */
internal object EnglishAppearanceWords : AppearanceWords {
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val themeCustom = "Custom"
    override val themeOlive = "Olive"
    override val themeEmerald = "Emerald"

    override val slotNavigation = ColorSlotWords(
        name = "Navigation and action",
        about = "logo, current window, «back», «send»",
    )
    override val slotActivity = ColorSlotWords(
        name = "Activity",
        about = "unread counter",
    )
    override val slotConfirmed = ColorSlotWords(
        name = "Confirmed",
        about = "delivered, read, the E2E mark",
    )
    override val slotSurface = ColorSlotWords(
        name = "Content background",
        about = "feed and chat",
    )
    override val slotFunctional = ColorSlotWords(
        name = "Panel background",
        about = "header, tabs, input row",
    )
    override val slotText = ColorSlotWords(
        name = "Text",
        about = "primary",
    )
    override val slotText2 = ColorSlotWords(
        name = "Quieter text",
        about = "captions, time",
    )
    override val slotText3 = ColorSlotWords(
        name = "Quietest text",
        about = "third level",
    )
    override val slotMy = ColorSlotWords(
        name = "My messages",
        about = "",
    )
    override val slotAuthor = ColorSlotWords(
        name = "Other people's messages",
        about = "",
    )
    override val slotBorder = ColorSlotWords(
        name = "Message border",
        about = "",
    )
    override val slotLine = ColorSlotWords(
        name = "List divider",
        about = "between entries",
    )
    override val slotOnAccent = ColorSlotWords(
        name = "Text on green",
        about = "on buttons, tabs, the header plate",
    )
    override val slotOnAmber = ColorSlotWords(
        name = "Text on amber",
        about = "on the unread counter",
    )
    override val slotInPlate = ColorSlotWords(
        name = "Inside the header plate",
        about = "logo and buttons on light green",
    )
    override val slotSoftAccent = ColorSlotWords(
        name = "Soft backing",
        about = "unselected tab, input field",
    )
    override val slotQuiet = ColorSlotWords(
        name = "Neutral backing",
        about = "unselected sub-tab, switch capsule",
    )
    override val slotAlarm = ColorSlotWords(
        name = "Red",
        about = "“End”, “Close”, declined call, blocked people, errors",
    )
    override val slotLink = ColorSlotWords(
        name = "Links",
        about = "links in messages and the “Open” bubble, unless the message sets a colour",
    )

    override val colorEmpty = "Empty. Type a colour: six characters or eight"
    override fun colorNotHex(listed: String) =
        "Not hexadecimal: $listed. Allowed are 0–9 and A–F"
    override fun colorWrongLength(length: Int) =
        "$length characters, but 6 (colour) or 8 (with opacity) are needed"

    override val qrTooLong = "Cannot show the code"
    override val qrTooLongAbout = "It is too long for a QR code"
    override val theme = "Theme"
    override val themeKind = "Custom theme type"
    override val themeKindAbout = "sets the author stripe colours in groups"
    override val authorStrips = "Coloured author stripes"
    override val authorStripsAbout = "each member gets their own; off — outline colour for all"
    override val colors = "Colours"
    override val palette = "Palette"
    override val projectColors = "Project colours"
    override val customOnly =
        "Your own colours are shown when «Custom» is selected. " +
            "Edits to them are kept even if you switch back to light or dark."
    override val alphaHint =
        "The first two characters are opacity: FF is opaque, 00 is invisible"
    override val apply = "Apply"
    override val takeFromLight = "Take from light"
    override val backToLight = "Restore light"
    override val backToDark = "Restore dark"
    override val merged = "There is no way out of here"

    override val placePlate = "the window name in the header and the «back» arrow"
    override val placeContent = "window switching and the settings list"

    override val fontAndSize = "Fonts and sizes"
    override val fontChoice = "Font"
    override val fontRoboto = "Roboto"
    override val fontOpenSans = "Open Sans"
    override val fontSystem = "System"

    override val sizes = "Text size"
    override val sizeMessages = "Messages"
    override val sizeTabs = "Window tabs"
    override val sizeMenu = "Menu and settings"
    override val sizeHeaders = "Headers"
    override val sizeLists = "Lists: chats, contacts, catalogues"
    override val sizeSample = "How it will look"
    override val sizeSampleAbout = "The sample changes along with the settings"
    override fun points(value: Int) = value.toString()

    override val savedLooks = "Saved looks"
    override val savedNone = "Pick the colours and save — the look will appear here"
    override val saveName = "Name"
    override val saveLook = "Save"
    override val forgetLook = "Remove"
    override fun saveWillReplace(name: String) = "«" + name + "» will be overwritten"

    override fun mergedAbout(front: String, back: String, ratio: String, where: String) =
        "«$front» and «$back» have merged: $ratio : 1. They draw $where — " +
            "without them you could not get back to appearance, so «back» waits."
}
