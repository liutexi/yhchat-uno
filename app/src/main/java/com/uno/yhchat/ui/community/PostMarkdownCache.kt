// ============================================================
// Uno — PostMarkdownCache.kt
// 文章 Markdown AST 预解析缓存：把昂贵的 Markdown 解析从 UI 线程移到后台，
// 社区列表点击时预热，进入详情页直接复用已解析 AST，避免首帧卡顿。
// ============================================================
package com.uno.yhchat.ui.community

import com.mikepenz.markdown.model.MarkdownState
import com.mikepenz.markdown.model.ReferenceLinkHandlerImpl
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.parseMarkdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PostMarkdownCache {
    private const val MAX_ENTRIES = 24
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val cache = object : LinkedHashMap<Long, Entry>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?): Boolean =
            size > MAX_ENTRIES
    }
    private val inflight = HashMap<Long, Job>()
    private val listeners = HashMap<Long, MutableList<(State) -> Unit>>()

    private class Entry(val content: String, val parsed: State)

    /** 命中缓存时直接返回带已解析 AST 的 MarkdownState，零主线程解析开销。 */
    fun getState(id: Long, content: String): MarkdownState? {
        if (content.isBlank()) return null
        val parsed = synchronized(lock) { cache[id]?.takeIf { it.content == content }?.parsed }
        return parsed?.takeIf { it is State.Success }?.let(::CachedMarkdownState)
    }

    /** 后台预热：社区列表点击 / 详情刷新时调用，不阻塞 UI 线程。 */
    fun prewarm(id: Long, content: String) {
        if (id <= 0L || content.isBlank()) return
        requestParse(id, content, null)
    }

    /**
     * 获取渲染用 MarkdownState：命中缓存立即带上 AST；
     * 未命中时先返回 Loading，后台解析完成后自动推送 Success。
     */
    fun stateFor(id: Long, content: String): MarkdownState {
        getState(id, content)?.let { return it }
        if (content.isBlank()) return CachedMarkdownState(State.Loading())
        val state = AsyncMarkdownState()
        requestParse(id, content) { state.update(it) }
        return state
    }

    fun remove(id: Long) {
        synchronized(lock) {
            cache.remove(id)
            inflight.remove(id)?.cancel()
            listeners.remove(id)
        }
    }

    /** 后台解析并写入缓存：未命中时先完成解析，再让页面首帧直接渲染 AST。 */
    suspend fun ensureParsed(id: Long, content: String): State {
        getState(id, content)?.let { return it.state.value }
        return withContext(Dispatchers.Default) {
            val parsed = runCatching { parseMarkdown(content, true) }
                .getOrElse { State.Error(it, ReferenceLinkHandlerImpl()) }
            val pending = synchronized(lock) {
                cache[id] = Entry(content, parsed)
                inflight.remove(id)?.cancel()
                listeners.remove(id).orEmpty()
            }
            pending.forEach { runCatching { it(parsed) } }
            parsed
        }
    }

    private fun requestParse(id: Long, content: String, listener: ((State) -> Unit)?) {
        synchronized(lock) {
            val cached = cache[id]
            if (cached != null && cached.content == content) {
                if (listener != null) listener(cached.parsed)
                return
            }
            if (listener != null) {
                listeners.getOrPut(id) { mutableListOf() }.add(listener)
            }
            if (inflight[id]?.isActive == true) return
            val job = scope.launch {
                val parsed = runCatching { parseMarkdown(content, true) }
                    .getOrElse { State.Error(it, ReferenceLinkHandlerImpl()) }
                val pending = synchronized(lock) {
                    cache[id] = Entry(content, parsed)
                    inflight.remove(id)
                    listeners.remove(id).orEmpty()
                }
                pending.forEach { runCatching { it(parsed) } }
            }
            inflight[id] = job
        }
    }
}

private class CachedMarkdownState(parsed: State) : MarkdownState {
    override val state: StateFlow<State> = MutableStateFlow(parsed)
    override val links: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())
    override suspend fun parse(): State = state.value
}

private class AsyncMarkdownState : MarkdownState {
    private val stateFlow = MutableStateFlow<State>(State.Loading())
    override val state: StateFlow<State> = stateFlow
    override val links: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())
    override suspend fun parse(): State = stateFlow.value
    fun update(parsed: State) {
        stateFlow.value = parsed
    }
}
