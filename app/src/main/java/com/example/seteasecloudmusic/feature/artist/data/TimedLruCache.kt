package com.example.seteasecloudmusic.feature.artist.data

/**
 * 线程安全的短时内存 LRU 缓存（按访问顺序淘汰 + 按写入时间过期）。
 * 仅用于缓存成功响应结果，避免艺人页往返跳转和重复打开专辑时的重复请求与界面闪烁。
 */
internal class TimedLruCache<K, V>(
    private val maxEntries: Int,
    private val ttlMs: Long,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private data class Entry<V>(
        val value: V,
        val cachedAtMs: Long
    )

    private val lock = Any()
    private val map = object : LinkedHashMap<K, Entry<V>>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<V>>?): Boolean {
            return size > maxEntries
        }
    }

    fun get(key: K): V? = synchronized(lock) {
        val entry = map[key] ?: return null
        if (clockMs() - entry.cachedAtMs > ttlMs) {
            map.remove(key)
            return null
        }
        entry.value
    }

    fun put(key: K, value: V) = synchronized(lock) {
        map[key] = Entry(value = value, cachedAtMs = clockMs())
    }

    fun clear() = synchronized(lock) {
        map.clear()
    }
}
