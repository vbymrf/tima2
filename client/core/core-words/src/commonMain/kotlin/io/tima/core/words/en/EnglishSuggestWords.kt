package io.tima.core.words

object EnglishSuggestWords : SuggestWords {
    override val whatToChange = "What to change"
    override val hint = "What to do differently or what to add"
    override val photosAbout = "A screenshot or a sketch of how it should be. Up to three."
    override val whatGoes = "What will be sent"
    override val whatGoesAbout =
        "The text, photos, app version, device model, system and nickname. The log and chats are not sent."
    override val writeSomething = "Write what to change — it cannot be sent without that."
    override val sent = "Suggestion sent"
    override val number = "Suggestion received, number:"
    override val writeAgainHow = "To write again, leave and reopen “Suggest changes”."
    override val queuedAbout =
        "There is no network now; the suggestion is saved on the device and will go by itself. You can close the app."
    override fun refused(status: Int) = "The server did not accept the suggestion ($status)"
}
