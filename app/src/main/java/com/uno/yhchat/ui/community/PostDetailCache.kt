// ============================================================
// Uno — PostDetailCache.kt
// 文章详情轻量内存缓存：社区列表 / 会话卡片已携带完整正文，
// 点进详情页先用列表数据秒开，再由详情页后台静默刷新，避免 1~2 秒白屏等待。
// ============================================================
package com.uno.yhchat.ui.community

import com.uno.yhchat.data.model.PostItem

object PostDetailCache {
    private const val MAX_ENTRIES = 40
    private val lock = Any()
    private val cache = object : LinkedHashMap<Long, PostItem>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, PostItem>?): Boolean =
            size > MAX_ENTRIES
    }

    fun get(id: Long): PostItem? = synchronized(lock) { cache[id] }

    fun put(post: PostItem) {
        if (post.id <= 0L || post.content.isBlank()) return
        synchronized(lock) { cache[post.id] = post }
    }

    fun remove(id: Long) {
        synchronized(lock) { cache.remove(id) }
    }
}
