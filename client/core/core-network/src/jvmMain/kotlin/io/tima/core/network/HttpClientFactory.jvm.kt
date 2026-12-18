package io.tima.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.engine.okhttp.OkHttpConfig
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient

/**
 * Desktop и Android. Один движок на оба: расхождение поведения сети между ними в v1
 * стоило дороже, чем экономия на зависимости.
 */
actual fun httpEngine(): HttpClientEngineFactory<*> = OkHttp

actual fun filesEngine(): HttpClientEngineFactory<*> =
    object : HttpClientEngineFactory<OkHttpConfig> {
        override fun create(block: OkHttpConfig.() -> Unit): HttpClientEngine = OkHttp.create {
            block()
            config { socketFactory(SmallSendBuffer) }
        }
    }

/** 256 КБ: на 50 мс до сервера это ещё 40 Мбит/с, а на 64 кбит/с буфер уходит за полминуты. */
private object SmallSendBuffer : SocketFactory() {
    private const val BYTES = 256 * 1024
    private fun Socket.small() = apply { sendBufferSize = BYTES }
    override fun createSocket(): Socket = Socket().small()
    override fun createSocket(host: String, port: Int): Socket = Socket(host, port).small()
    override fun createSocket(host: String, port: Int, local: InetAddress, localPort: Int): Socket = Socket(host, port, local, localPort).small()
    override fun createSocket(host: InetAddress, port: Int): Socket = Socket(host, port).small()
    override fun createSocket(host: InetAddress, port: Int, local: InetAddress, localPort: Int): Socket = Socket(host, port, local, localPort).small()
}

actual fun channelEngine(tuning: TransportTuning, pingMs: Long, idle: IdleConnections): HttpClientEngineFactory<*> =
    object : HttpClientEngineFactory<OkHttpConfig> {
        override fun create(block: OkHttpConfig.() -> Unit): HttpClientEngine = OkHttp.create {
            block()
            val pool = ConnectionPool()
            idle.close = pool::evictAll
            config {
                connectionPool(pool)
                // По умолчанию к одному адресу — пять запросов разом. Пять зависших на мёртвом соединении не пускали бы звонок:
                // теперь пять — предел фоновых ([installGuard]), а звонку и сообщению место есть всегда.
                dispatcher(Dispatcher().apply { maxRequestsPerHost = 32 })
            }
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
