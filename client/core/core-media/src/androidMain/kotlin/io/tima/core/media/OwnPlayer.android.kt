package io.tima.core.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * Свой движок на Android — Media3 ExoPlayer (ПЛАН-(ВМ) ВМ5): файлы, HLS, скорость с тоном.
 *
 * **Сам ExoPlayer заводится при первом обращении** — открыли ссылку или показали окно (беда 2026-12-31). Движок
 * звука один на приложение и создаётся вместе с корнем: его полсекунды на Redmi стояли в первом кадре у всех, хотя
 * звук по ссылке включают редко. До первого обращения здесь только скорость и «без звука» — применятся потом.
 */
internal class ExoOwnPlayer(val context: Context) : OwnPlayer {
    private var made: ExoPlayer? = null
    private var released = false
    private var muted = false

    val exo: ExoPlayer get() = made ?: make().also { made = it }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(OwnPlayerState())
    override val state: StateFlow<OwnPlayerState> = _state.asStateFlow()

    private fun make(): ExoPlayer {
        // Заголовок браузера — тот же, что у запроса страницы VK: её ссылка на поток помнит браузер (ВМ8).
        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                    androidx.media3.datasource.DefaultDataSource.Factory(
                        context,
                        androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent(MEDIA_USER_AGENT).setAllowCrossProtocolRedirects(true),
                    ),
                ),
            )
            .build()
        if (_state.value.speed != 1f) player.playbackParameters = PlaybackParameters(_state.value.speed)
        if (muted) player.volume = 0f
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) = refresh()
            override fun onIsPlayingChanged(isPlaying: Boolean) = refresh()
            override fun onRenderedFirstFrame() {
                _state.value = _state.value.copy(started = true)
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                _state.value = _state.value.copy(width = videoSize.width, height = videoSize.height)
            }
            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
                val title = listOfNotNull(mediaMetadata.artist?.toString(), mediaMetadata.title?.toString())
                    .filter { it.isNotBlank() }.joinToString(" — ")
                _state.value = _state.value.copy(title = title.ifBlank { null })
            }
            override fun onPlayerError(error: PlaybackException) {
                _state.value = _state.value.copy(error = error.errorCodeName, playing = false)
            }
        })
        scope.launch {
            while (isActive) {
                refresh()
                delay(250)
            }
        }
        return player
    }

    private fun refresh() {
        val exo = made ?: return
        val s = _state.value
        val duration = exo.duration.takeIf { it > 0 } ?: 0
        val live = exo.isCurrentMediaItemLive
        // Звук без картинки «начался», когда позиция пошла вперёд: первого кадра у него не бывает.
        val started = s.started || (exo.isPlaying && exo.currentPosition > 300)
        _state.value = s.copy(
            playing = exo.isPlaying,
            positionMs = exo.currentPosition.coerceAtLeast(0),
            durationMs = if (live) 0 else duration,
            buffering = exo.playbackState == Player.STATE_BUFFERING,
            ended = exo.playbackState == Player.STATE_ENDED,
            live = live,
            started = started,
        )
    }

    override fun open(url: String, startMs: Long, play: Boolean, hls: Boolean) {
        if (released) return
        _state.value = OwnPlayerState(speed = _state.value.speed)
        val item = MediaItem.Builder().setUri(url).apply { if (hls) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8) }.build()
        exo.setMediaItem(item, startMs.coerceAtLeast(0))
        exo.playWhenReady = play
        exo.prepare()
    }

    override fun play() {
        val exo = made ?: return
        if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0)
        exo.play()
    }

    override fun pause() {
        made?.pause()
    }

    override fun seek(ms: Long) {
        made?.seekTo(ms.coerceAtLeast(0))
    }

    override fun setSpeed(speed: Float) {
        made?.playbackParameters = PlaybackParameters(speed)
        _state.value = _state.value.copy(speed = speed)
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        made?.volume = if (muted) 0f else 1f
    }

    override fun release() {
        released = true
        scope.cancel()
        made?.release()
    }
}

@Composable
actual fun rememberOwnPlayer(): OwnPlayer? {
    val context = LocalContext.current
    val player = remember { ExoOwnPlayer(context.applicationContext) }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

@OptIn(UnstableApi::class)
@Composable
actual fun OwnPlayerSurface(player: OwnPlayer, modifier: Modifier) {
    val exo = (player as? ExoOwnPlayer)?.exo ?: return
    AndroidView(
        factory = { c ->
            PlayerView(c).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                this.player = exo
            }
        },
        modifier = modifier,
    )
}

/**
 * Миниатюры Android — `MediaMetadataRetriever` по сети: открывается при первом кадре, держится до ухода
 * из окна. Вызовы по одному: каждый — чтение куска файла. Не открылся — дальше без миниатюр.
 */
private class RetrieverPeek(private val url: String) : FramePeek {
    private val lock = kotlinx.coroutines.sync.Mutex()
    private var retriever: android.media.MediaMetadataRetriever? = null
    private var broken = false

    override suspend fun frame(atMs: Long): androidx.compose.ui.graphics.ImageBitmap? = lock.withLock {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            if (broken) return@withContext null
            runCatching {
                val r = retriever ?: android.media.MediaMetadataRetriever().also {
                    it.setDataSource(url, mapOf("User-Agent" to MEDIA_USER_AGENT))
                    retriever = it
                }
                val us = atMs.coerceAtLeast(0) * 1000
                val option = android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                val bitmap = if (android.os.Build.VERSION.SDK_INT >= 27) {
                    r.getScaledFrameAtTime(us, option, PEEK_WIDTH, PEEK_WIDTH * 9 / 16)
                } else {
                    r.getFrameAtTime(us, option)?.let { android.graphics.Bitmap.createScaledBitmap(it, PEEK_WIDTH, PEEK_WIDTH * it.height / it.width.coerceAtLeast(1), true) }
                }
                bitmap?.asImageBitmap()
            }.onFailure { if (retriever == null) broken = true }.getOrNull()
        }
    }

    /** Закрыть после текущего кадра: освобождать посреди чтения нельзя. */
    fun close() = kotlinx.coroutines.runBlocking {
        lock.withLock {
            runCatching { retriever?.release() }
            retriever = null
            broken = true
        }
    }
}

private const val PEEK_WIDTH = 320

@Composable
actual fun rememberFramePeek(url: String?): FramePeek? {
    val peek = remember(url) { url?.let { RetrieverPeek(it) } }
    DisposableEffect(peek) { onDispose { peek?.let { p -> Thread { p.close() }.start() } } }
    return peek
}