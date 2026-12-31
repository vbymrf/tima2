package io.tima.core.words

/** Английские надписи группы [StorageWords] — `EnglishWords.storage`. */
internal object EnglishStorageWords : StorageWords {
    override val weeks = "Weeks"
    override val months = "Months"

    override fun keepFor(count: Int, weeks: Boolean): String {
        val unit = if (weeks) "week" else "month"
        return if (count == 1) "$count $unit" else "$count ${unit}s"
    }

    override val mediaAndFiles = "Media and other files"
    override val mediaAndFilesAbout = "Photos and files from personal chats are kept on the device encrypted. Once the postman period is over, deleted items can only come back from another device that still has them."
    override val mediaPhotos = "Photos"
    override val mediaFiles = "Files"
    override val mediaVoices = "Voice messages"
    override val mediaInline = "Pictures in messages"
    override val mediaInlineAbout = "Loader cache: re-downloaded while the message lives"
    override val linkCards = "Link cards"
    override val linkCardsAbout = "Your phone fetches the title and picture for a card from the site itself — the site sees your address. Off: the link goes as a button"
    override val linkCardsOn = "On"
    override val linkCardsOff = "Off"
    override val mobileFiles = "Download files over mobile data"
    override val mobileFilesAbout = "Photos and files from personal chats download by themselves as soon as they arrive — no need to open the chat. " +
        "Off: on mobile data they wait for Wi-Fi; if the postman period ends first, they are lost"
    override val always = "Always"
    override val clearNow = "Clear now"
    override val messages = "Messages"
    override val messagesAbout =
        "We are not setting a term for chats until it is decided what «delete» means. " +
            "Erasing a message on the device is not the same as freeing space: you can " +
            "only get it back from the other person, and only while they still have it."
    override val diary = "Log"
    override val diaryAbout =
        "What the app records about its own work — the part that goes into a problem " +
            "report. There are no messages in it."
    override val occupies = "Occupies"
    override val keep = "Keep for"
    override val butNoMore = "But no more than"
    override fun olderThan(term: String) =
        "Entries older than $term are removed automatically, day by day."
    override val whicheverFirst = "Whichever comes first. The excess goes from the oldest days."
    override val clearDiaryNow = "Clear the log now"
    override val clearDiaryAbout =
        "The log matters when something breaks: cleared, it has to build up again, and " +
            "until then a problem report will be empty."
    override fun megabytes(value: Int) = "$value MB"
    override fun kilobytesOccupied(value: String) = "$value KB"
    override fun megabytesOccupied(value: String) = "$value MB"
}
