package io.tima.core.words

/**
 * Настройки → «Аккаунты» (было «Виртуальные аккаунты», заказчик 2026-10-07): все аккаунты
 * устройства, разделитель основных и виртуальных, пин-код у текущего.
 */
interface AccountListWords {
    val main: String
    val virtuals: String
    val current: String
    val virtualMark: String
    /** Подпись под значком замка — «пин текстом снизу, сверху иконка». */
    val pin: String
}
