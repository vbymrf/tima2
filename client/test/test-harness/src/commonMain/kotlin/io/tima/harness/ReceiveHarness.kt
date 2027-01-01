package io.tima.harness

import io.tima.core.network.EventStreamProtocol
import io.tima.core.outbox.Inbox
import io.tima.core.outbox.IncomingEntry
import io.tima.core.outbox.OpenOutcome

/**
 * Приём **на кадрах сервера** — К4.5, без сокета и без сервера.
 *
 * Сценарий пишется в том виде, в каком приём и бывает: пришёл кадр, его надо разобрать,
 * записать и подтвердить. Разбирает настоящий [EventStreamProtocol], записывает
 * настоящая входящая машина ([Inbox]) над настоящей базой. Нет только сокета — и в нём
 * решений нет.
 *
 * **Что здесь проверяется и чего не проверить иначе.** Дедупликация догона истории с
 * живым каналом. У одного и того же сообщения, пришедшего дважды, **разные
 * `event_id`** (у догона свой, у живого кадра свой) и **один `message_id`** — тот,
 * что назначил отправитель и который входит в подпись. Значит опознавать повтор надо
 * по второму, а не по первому. Ошибка здесь даёт человеку два одинаковых сообщения, и
 * поймать её можно только на кадрах: внутри машины состояний `event_id` не существует
 * вовсе.
 */
class ReceiveHarness(private val inbox: Inbox) {

    private val protocol = EventStreamProtocol()

    /** Что мы отправили серверу в ответ. По этому списку видно, что и когда подтвердили. */
    val sent = mutableListOf<String>()

    /** Кадры, которые пропустили, и почему. */
    val skipped = mutableListOf<String>()

    /** Кадры про групповые ключи: что пришло. Выполнение — не дело стенда. */
    val aboutKeys = mutableListOf<String>()
    val comments = mutableListOf<String>()

    /** Кадры звонка: что пришло. Звонить стенду нечем, а подтверждать — обязан. */
    val aboutCalls = mutableListOf<String>()

    /**
     * Обрабатывает кадр сервера так, как это делает живой канал.
     *
     * Порядок здесь и есть предмет проверки: **запись, потом подтверждение**.
     * Подтвердить раньше — значит сдвинуть серверный курсор до того, как сообщение
     * оказалось у нас; умри процесс в этот момент, и сообщение не придёт никогда.
     */
    fun onFrame(frame: String) {
        when (val decision = protocol.decide(frame)) {
            is EventStreamProtocol.Decision.Deliver -> {
                inbox.receive(
                    chatId = decision.event.chatId,
                    messageId = decision.event.messageId,
                    envelope = decision.event.envelope,
                )
                sent += protocol.ackFrame(decision.event.eventId)
            }

            is EventStreamProtocol.Decision.Skip -> {
                skipped += decision.reason
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.SyncDone ->
                if (decision.more) sent += protocol.pullFrame(decision.nextCursor)

            // Кадры про групповые ключи стенд подтверждает и запоминает, но не
            // выполняет: ротация требует escrow, крипты и сети, а предмет этой проверки —
            // порядок «запись, потом подтверждение». Подтвердить всё же обязаны: иначе
            // курсор застрянет, и следующие сообщения не приедут.
            is EventStreamProtocol.Decision.KeysArrived -> {
                aboutKeys += "keys:${decision.groupId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Комментарий стенд подтверждает и запоминает: показывать его здесь нечему —
            // экрана у стенда нет, — но курсор обязан двигаться.
            is EventStreamProtocol.Decision.CommentArrived -> {
                comments += "comment:${decision.channelId}/${decision.postId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.ShareKeys -> {
                aboutKeys += "share:${decision.groupId}:${decision.versions.joinToString(",")}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.RotationNeeded -> {
                aboutKeys += "rotate:${decision.groupId}:${decision.reason}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Сужение круга стенд подтверждает так же: работа по нему — правка местной
            // записи и строка в переписку, а предмет этой проверки другой.
            is EventStreamProtocol.Decision.LevelNarrowed -> {
                aboutKeys += "narrow:${decision.groupId}:${decision.messageId}:${decision.level}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Закрепление и удаление у всех — так же: правка местной записи, предмет проверки другой.
            is EventStreamProtocol.Decision.MessagePinned -> {
                aboutKeys += "pinned:${decision.chatId}:${decision.messageId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }
            is EventStreamProtocol.Decision.MessageDeleted -> {
                aboutKeys += "deleted:${decision.chatId}:${decision.messageId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Сущность ответила человеку — так же.
            is EventStreamProtocol.Decision.ThreadAnswered -> {
                comments += "thread:${decision.kind}/${decision.entityId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Ответили или упомянули в группе — так же.
            is EventStreamProtocol.Decision.GroupAnswered -> {
                comments += "group:${decision.groupId}/${decision.messageId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Группу внесли в сообщество или вынули — служебная строка: так же, предмет проверки другой.
            is EventStreamProtocol.Decision.CommunityLinked -> {
                aboutKeys += "community:${decision.groupId}:${decision.linked}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Файл почтальона (Решения §6): просьба загрузить снова, «получатель забрал».
            is EventStreamProtocol.Decision.MediaEvent -> {
                aboutKeys += (if (decision.wanted) "media-wanted:" else "media-fetched:") + decision.mediaId
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Повтор: кадр уже проходил. Наружу не отдаём — только подтверждаем заново,
            // как это делает живой канал: не подтвердить значит получать его вечно.
            is EventStreamProtocol.Decision.Seen -> {
                skipped += "повтор ${decision.eventId}"
                sent += protocol.ackFrame(decision.eventId)
            }

            // Кадры звонка стенд подтверждает и запоминает: звонить ему нечем, а курсор
            // обязан двигаться — иначе следующие сообщения не приедут.
            is EventStreamProtocol.Decision.CallIncoming -> {
                aboutCalls += "incoming:${decision.callId}:${decision.kind}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.CallState -> {
                aboutCalls += "state:${decision.callId}:${decision.state}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.CallLeft -> {
                aboutCalls += "left:${decision.callId}:${decision.userId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            is EventStreamProtocol.Decision.CallUnreachable -> {
                aboutCalls += "unreachable:${decision.callId}"
                decision.eventId?.let { sent += protocol.ackFrame(it) }
            }

            // Подсказка про звонок — не кадр журнала: `event_id` у неё нет, и
            // подтверждать нечего. Состояние стенд не спрашивает: ходить в сеть он не
            // умеет, а предмет проверки — порядок записи и подтверждения.
            is EventStreamProtocol.Decision.CallPoke -> {
                aboutCalls += "poke:${decision.callId}"
            }

            // «Приходи и забери»: живой канал попросил бы догон, стенд лишь запоминает —
            // сети у него нет. Подтверждать тоже нечего: номер в подсказке серверный.
            is EventStreamProtocol.Decision.Poke -> {
                sent += protocol.pullFrame(null)
            }

            // Групповые звонки, удаление группы, копии аккаунта — харнессу не предмет, но курсор
            // обязан двигаться: подтверждаем, как живой канал.
            is EventStreamProtocol.Decision.CallControl -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.GroupCall -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.GroupDeleted -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.JoinAnswered -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.StoreChanged -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.IdentityReplaced -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.IdentityClaim -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.DeviceAdded -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.Rereg -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.HistoryReady -> decision.eventId?.let { sent += protocol.ackFrame(it) }
            is EventStreamProtocol.Decision.MsgRequest -> decision.eventId?.let { sent += protocol.ackFrame(it) }

            is EventStreamProtocol.Decision.NeedHistory,
            is EventStreamProtocol.Decision.ServerTrouble,
            is EventStreamProtocol.Decision.AppOutdated,
            is EventStreamProtocol.Decision.Ready,
            // Лента звонков харнессу не нужна: он проверяет доставку сообщений.
            is EventStreamProtocol.Decision.CallsPoke,
            is EventStreamProtocol.Decision.StatePoke,
            is EventStreamProtocol.Decision.ChannelPoke,
            -> Unit
        }
    }

    /**
     * Разбирает всё принятое.
     *
     * @param open расшифровка. В сценариях подменяется, потому что предмет проверки —
     *   поведение при удаче и неудаче, а не сама криптография: она проверена своим
     *   кругом и векторами на двух платформах.
     */
    fun openAll(open: (IncomingEntry) -> OpenOutcome): Int {
        var n = 0
        while (inbox.openNext(open = open) != null) n++
        return n
    }

    /** Сколько записей у переписки — по этому числу видны дубли. */
    fun count(): Int = inbox.pending().size
}
