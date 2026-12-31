package io.tima.core.words

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

/**
 * **Язык поверх английского** (ПЛАН-(РК) РК22, решение заказчика 2026-12-31 «2б»).
 *
 * Базовых языков три, и их словари написаны целиком. Четвёртый и следующие ложатся поверх
 * английского: перекрывают переведённое, остальное отвечает по-английски. Настоящего небазового
 * языка в приложении пока нет, поэтому проверяется это на пробном.
 *
 * Пробный язык устроен ровно так, как заводится настоящий: объект языка и объекты групп объявлены
 * делегированием. Он же образец — см. «Как добавить язык» у [Language].
 */
class WordsOverEnglishTest {

    /** Группа, в которой переведена одна надпись из десяти. */
    private object ProbeCommonWords : CommonWords by EnglishCommonWords {
        override val back = "Atpakaļ"
    }

    /** Группа с надписью-функцией: переведена только та, из которой английский словарь собирает другую. */
    private object ProbeTroubleWords : TroubleWords by EnglishTroubleWords {
        override fun reason(code: String) = "kods $code"
    }

    /** Пробный язык: свои тег и имя, две группы начаты, остальные тридцать — английские целиком. */
    private object ProbeWords : Words by EnglishWords {
        override val tag = "xx"
        override val ownName = "Probe"
        override val common: CommonWords = ProbeCommonWords
        override val trouble: TroubleWords = ProbeTroubleWords
    }

    @Test
    fun переведённое_отвечает_своим() {
        assertEquals("xx", ProbeWords.tag)
        assertEquals("Probe", ProbeWords.ownName)
        assertEquals("Atpakaļ", ProbeWords.common.back)
        assertNotEquals(EnglishWords.common.back, ProbeWords.common.back)
        assertEquals("kods not_found", ProbeWords.trouble.reason("not_found"))
    }

    @Test
    fun непереведённое_в_начатой_группе_отвечает_по_английски() {
        assertEquals(EnglishWords.common.cancel, ProbeWords.common.cancel)
        assertEquals(EnglishWords.common.send, ProbeWords.common.send)
        assertEquals(EnglishWords.trouble.offline, ProbeWords.trouble.offline)
        assertEquals(EnglishWords.trouble.retryIn(5), ProbeWords.trouble.retryIn(5))
    }

    @Test
    fun неначатая_группа_английская_целиком() {
        assertSame(EnglishWords.chat, ProbeWords.chat)
        assertSame(EnglishWords.auth, ProbeWords.auth)
        assertEquals(EnglishWords.chat.thread(5), ProbeWords.chat.thread(5))
    }

    /**
     * **Делегирование — не наследование**, и перевод обязан это учитывать.
     *
     * `refused` английского словаря собирает ответ из своей же `reason`. Перекрытая в пробном языке
     * `reason` ему не видна: функция живёт в английском объекте и зовёт английскую надпись. Поэтому
     * надпись, составленная из других надписей группы, переводится целиком — вместе с тем, из чего она
     * составлена, и с формами числа своего языка.
     */
    @Test
    fun составная_надпись_переводится_целиком() {
        assertEquals(EnglishWords.trouble.refused("not_found"), ProbeWords.trouble.refused("not_found"))
        assertNotEquals("kods not_found", ProbeWords.trouble.refused("not_found"))
    }
}
