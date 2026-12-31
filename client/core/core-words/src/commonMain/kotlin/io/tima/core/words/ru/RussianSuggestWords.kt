package io.tima.core.words

object RussianSuggestWords : SuggestWords {
    override val whatToChange = "Что изменить"
    override val hint = "Что сделать иначе или что добавить"
    override val photosAbout = "Снимок экрана или набросок того, как должно быть. До трёх."
    override val whatGoes = "Что уйдёт"
    override val whatGoesAbout =
        "Текст, фото, версия приложения, модель, система и ник. Журнал и переписка не отправляются."
    override val writeSomething = "Напишите, что изменить — без этого не отправить."
    override val sent = "Предложение отправлено"
    override val number = "Предложение получено, номер:"
    override val writeAgainHow = "Чтобы написать ещё раз, выйдите и снова откройте «Предложить изменения»."
    override val queuedAbout =
        "Сети сейчас нет, предложение сохранено на устройстве и уйдёт само. Приложение можно закрыть."
    override fun refused(status: Int) = "Сервер не принял предложение ($status)"
}
