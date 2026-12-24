package com.example.seteasecloudmusic.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局 OkHttp [ConnectionPool] 注册与驱逐中心：
 * 1. 为 API 与流媒体客户端提供统一短保活连接池，避免后台播放数分钟后复用已被 NAT/VPN/服务端静默断开的半开连接导致读超时。
 * 2. 网络切换或播放重试时一键驱逐所有注册连接池中的空闲连接，确保下一次请求建立全新 TCP 连接。
 */
@Singleton
class HttpConnectionPoolRegistry @Inject constructor(
    networkMonitor: NetworkMonitor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pools = CopyOnWriteArrayList<ConnectionPool>()

    init {
        scope.launch {
            networkMonitor.networkChanged.collect {
                evictAll()
            }
        }
    }

    /** 注册一个连接池以便在切网或网络重试时统一驱逐。 */
    fun register(pool: ConnectionPool): ConnectionPool {
        pools.addIfAbsent(pool)
        return pool
    }

    /** 取消注册（用于随 Service 生命周期销毁的连接池）。 */
    fun unregister(pool: ConnectionPool?) {
        if (pool != null) {
            pools.remove(pool)
        }
    }

    /** 立即驱逐所有已注册连接池中的空闲连接。 */
    fun evictAll() {
        for (pool in pools) {
            runCatching { pool.evictAll() }
        }
    }

    companion object {
        internal const val MAX_IDLE_CONNECTIONS = 5
        internal const val KEEP_ALIVE_DURATION_SECONDS = 30L

        /** 构造短保活连接池（30 秒），避免歌曲播放数分钟后复用失效半开 socket。 */
        fun createShortLivedPool(): ConnectionPool =
            ConnectionPool(MAX_IDLE_CONNECTIONS, KEEP_ALIVE_DURATION_SECONDS, TimeUnit.SECONDS)
    }
}
