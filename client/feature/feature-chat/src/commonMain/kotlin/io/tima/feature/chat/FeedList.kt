package io.tima.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Метка кнопки «вниз» общего списка — для сценариев. */
const val FEED_DOWN_TAG = "feed:down"

/**
 * Общий список ленты (ПЛАН-(КВ) 30; заказчик 2026-12-09: «отображение и возможности должны быть одни… мы не склеиваем
 * их, а архитектурно программируем»). Строки — сверху вниз, у каждой ключ; что за строка и как её рисовать, знает тот,
 * кто список держит (комментарии, позже — переписка). Здесь — то, что у ленты общее:
 *
 * - **с чего открыть** (2а а): с первого нового — над ним черта [newLabel]; нового нет — внизу ([openAtBottom]); первый
 *   раз — сверху. Место ставится один раз, когда [ready];
 * - **своё отправленное** — к нему ([follow], [followSeq]): только что написали, его и видно;
 * - **переход к строке с подсветкой** ([focus]) — как по указателю;
 * - **«вниз»**, пока последнее не на экране.
 */
@Composable
fun FeedList(
    keys: List<Any>,
    modifier: Modifier = Modifier,
    /** Всё, что нужно для места открытия, приехало (страницы до нового дочитаны). */
    ready: Boolean = true,
    /** С какой строки открыть; `null` — сверху (или внизу при [openAtBottom]). */
    openAt: Any? = null,
    openAtBottom: Boolean = false,
    /** Над этой строкой — черта «Новые …»; `null` — черты нет. */
    newBefore: Any? = null,
    newLabel: String = "",
    /** Перейти и подсветить (как по указателю); `null` — нет. */
    focus: Any? = null,
    /** Своё только что отправленное: [followSeq] растёт — прокрутка к [follow]. */
    follow: Any? = null,
    followSeq: Int = 0,
    padding: PaddingValues = PaddingValues(0.dp),
    spacing: Dp = 0.dp,
    /** Поверх списка — то, что едет вместе с ним (шар «скрыть ответы» у комментариев). */
    overlay: @Composable BoxScope.(LazyListState) -> Unit = {},
    row: @Composable (index: Int, lit: Boolean) -> Unit,
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var placed by remember { mutableStateOf(false) }
    var lit by remember { mutableStateOf<Any?>(null) }
    var reached by remember(focus) { mutableStateOf(focus == null) }
    var followed by remember { mutableIntStateOf(followSeq) }

    // С чего открыть — один раз; явный переход главнее.
    LaunchedEffect(ready, keys.size, openAt, openAtBottom) {
        if (placed || !ready || keys.isEmpty() || focus != null) return@LaunchedEffect
        placed = true
        when {
            openAt != null -> keys.indexOf(openAt).takeIf { it >= 0 }?.let { list.scrollToItem((it - 1).coerceAtLeast(0)) }
            openAtBottom -> list.scrollToItem(keys.lastIndex)
        }
    }
    // Как по указателю: к строке, подсветка на миг.
    LaunchedEffect(focus, keys) {
        val target = focus ?: return@LaunchedEffect
        if (reached) return@LaunchedEffect
        val i = keys.indexOf(target)
        if (i < 0) return@LaunchedEffect
        reached = true
        placed = true
        list.animateScrollToItem((i - 1).coerceAtLeast(0))
        lit = target
        delay(FEED_LIT_MS)
        lit = null
    }
    // Своё отправленное — к нему.
    LaunchedEffect(followSeq, keys) {
        if (followSeq <= followed) return@LaunchedEffect
        val i = follow?.let { keys.indexOf(it) } ?: -1
        if (i < 0) return@LaunchedEffect
        followed = followSeq
        list.animateScrollToItem(i)
    }

    Box(modifier) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            items(keys.size, key = { keys[it] }) { i ->
                androidx.compose.foundation.layout.Column {
                    if (newBefore != null && keys[i] == newBefore) NewMessagesDivider(newLabel)
                    row(i, lit != null && lit == keys[i])
                }
            }
        }
        overlay(list)
        val away by remember {
            derivedStateOf {
                val info = list.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                info.totalItemsCount > 0 && last < info.totalItemsCount - 1
            }
        }
        if (away) {
            Box(Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                JumpButton("↓", FEED_DOWN_TAG) { scope.launch { list.animateScrollToItem((keys.size - 1).coerceAtLeast(0)) } }
            }
        }
    }
}

/** Подсветка строки, к которой пришли, — как у указателя в переписке. */
internal const val FEED_LIT_MS = 1600L
