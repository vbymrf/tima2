package io.tima.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.engine.okhttp.OkHttpConfig
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Desktop и Android. Один движок на оба: расхождение поведения сети между ними в v1
 * стоило дороже, чем экономия на зависимости.
 */
actual fun httpEngine(): HttpClientEngineFactory<*> = OkHttp

actual fun channelEngine(tuning: TransportTuning, pingMs: Long): HttpClientEngineFactory<*> =
    object : HttpClientEngineFactory<OkHttpConfig> {
        override fun create(block: OkHttpConfig.() -> Unit): HttpClientEngine = OkHttp.create {
            block()
            // Сокеты открывает свой клиент OkHttp: сроки те же, перенаправления запрещены тем же
            // доводом, что в [timaDefaults] (токен не должен уехать чужому хосту), а ping — только здесь.
            webSocketFactory = OkHttpClient.Builder()
                .pingInterval(pingMs, TimeUnit.MILLISECONDS)
                .connectTimeout(tuning.connectTimeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(tuning.socketTimeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(tuning.socketTimeoutMs, TimeUnit.MILLISECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        }
    }
