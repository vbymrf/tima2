package io.tima.shared

import androidx.compose.runtime.mutableStateOf
import io.tima.feature.shell.SettingsItem
import io.tima.feature.shell.Window
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Переходы приложения — `Navigator` (ПЛАН-(РФ) РФ1): окно общее с хранилищем окна, подокно — своё; код подокна для
 * журнала не меняется от переноса.
 */
class NavigatorTest {

    @Test
    fun окно_общее_с_хранилищем_окна() {
        val kept = mutableStateOf(Window.Phone)
        val nav = Navigator(kept)
        nav.window = Window.Social
        assertEquals(Window.Social, kept.value, "окно пишется туда же, где его помнит CallKeep")
        kept.value = Window.Page
        assertEquals(Window.Page, nav.window)
    }

    @Test
    fun подокно_открывается_и_закрывается() {
        val nav = Navigator(mutableStateOf(Window.Phone))
        assertEquals(Where.Nothing, nav.where)
        nav.where = Where.Chat("c-1", "Аня")
        assertEquals(Where.Chat("c-1", "Аня"), nav.where)
        nav.where = Where.Nothing
        assertEquals(Where.Nothing, nav.where)
    }

    @Test
    fun коды_подокон_для_журнала_прежние() {
        val codes = mapOf(
            Where.Nothing to "list", Where.New to "chat.new", Where.Profile to "profile", Where.SelfPage to "page.self",
            Where.NewGroup to "group.new", Where.NewVirtual to "virtual.new", Where.Members("g", null) to "group.members",
            Where.Chat("c", null) to "chat", Where.Person("u") to "page.person", Where.Access("g", null) to "group.access",
            Where.Comments("ch", 1) to "comments", Where.Community("co") to "community",
            Where.Showcase("group", "g", "т") to "showcase", Where.Link("x") to "link.confirm",
            Where.Certify("x") to "device.certify", Where.Transfer(null) to "account.take",
            Where.Transfer("u") to "account.give", Where.Settings() to "settings",
            Where.Settings(SettingsItem.DEVICES) to "settings.devices",
        )
        for ((where, code) in codes) assertEquals(code, whereCode(where), "код у $where")
    }

    @Test
    fun открытое_ниже_по_цепочке_возвращает_к_нему_а_не_углубляет() {
        // Отчёт QV7K (2026-11-23): переписка → страница → Управление → Сообщения → переписка — по кругу, цепочка росла.
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.Chat("g", "gruppa"))
        nav.open(Where.Showcase("group", "g", "gruppa"))
        nav.open(Where.Manage("group", "g", "gruppa"))
        nav.open(Where.ManageMessages("group", "g", "gruppa"))
        nav.open(Where.Chat("g", "gruppa"))
        assertEquals(Where.Chat("g", "gruppa"), nav.where)
        nav.back()
        assertEquals(Where.Nothing, nav.where, "«Назад» из переписки — туда, откуда в неё вошли, а не по кругу")
    }

    @Test
    fun шапка_комментариев_возвращает_в_ленту_на_запись_без_нового_звена() {
        // Заказчик 2026-12-09: шапка «Комментарии · N» ведёт к сообщению. Лента под окном — возврат к ней, на запись.
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.ChannelFeed("ch", "канал"))
        nav.open(Where.Comments("ch", 5))
        nav.open(Where.ChannelFeed("ch", "канал", jumpTo = 5))
        assertEquals(listOf<Where>(Where.ChannelFeed("ch", "канал", jumpTo = 5)), nav.chain())
    }

    @Test
    fun возврат_к_родителю_без_сообщения_держит_прежнее_звено() {
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.ChannelFeed("ch", "канал", jumpTo = 7))
        nav.open(Where.Comments("ch", 5))
        nav.open(Where.ChannelFeed("ch", "канал"))
        assertEquals(listOf<Where>(Where.ChannelFeed("ch", "канал", jumpTo = 7)), nav.chain(), "«назад», назвавший родителя, его не меняет")
    }

    @Test
    fun круг_ответы_комментарии_лента_комментарии_не_растит_цепочку() {
        // «Общение → Ответы» → комментарии → шапка → лента → пузырь комментариев той же записи → …: повтор срезается,
        // «Назад» выходит туда, откуда вошли.
        val nav = Navigator(mutableStateOf(Window.Activity))
        repeat(3) {
            nav.open(Where.Comments("ch", 5))
            nav.open(Where.ChannelFeed("ch", "канал", jumpTo = 5))
        }
        assertEquals(listOf<Where>(Where.Comments("ch", 5), Where.ChannelFeed("ch", "канал", jumpTo = 5)), nav.chain())
        nav.open(Where.Comments("ch", 5))
        assertEquals(listOf<Where>(Where.Comments("ch", 5)), nav.chain())
        nav.back()
        assertEquals(Where.Nothing, nav.where, "из комментариев «Назад» — в «Ответы»")
    }

    @Test
    fun шапка_комментариев_описания_возвращает_в_описание_на_сообщение() {
        // Заказчик 2026-12-09: «Сделай переход к сообщению в Описании». Описание под окном — возврат к нему, на сообщение.
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.Showcase("group", "g", "gruppa"))
        nav.open(Where.Comments("g", 127, kind = "group", fromShowcase = true))
        nav.open(Where.Showcase("group", "g", "gruppa", jumpTo = 127))
        assertEquals(listOf<Where>(Where.Showcase("group", "g", "gruppa", jumpTo = 127)), nav.chain())
    }

    @Test
    fun шапка_описания_ведёт_в_переписку_а_круг_срезается() {
        // Заказчик 2026-12-09: шапка «Описания» — в переписку сущности. Переписка → аватар → «Описание» → шапка: возврат.
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.Chat("g", "gruppa"))
        nav.open(Where.Showcase("group", "g", "gruppa"))
        nav.open(Where.Chat("g", "gruppa"))
        assertEquals(listOf<Where>(Where.Chat("g", "gruppa")), nav.chain())
    }

    @Test
    fun шапка_ветки_группы_ведёт_на_корень_в_той_же_переписке() {
        val nav = Navigator(mutableStateOf(Window.Social))
        nav.open(Where.Chat("g", "gruppa"))
        nav.open(Where.Chat("g", "gruppa", jumpTo = 42))
        assertEquals(listOf<Where>(Where.Chat("g", "gruppa", jumpTo = 42)), nav.chain(), "та же переписка — звено заменено")
    }
}
