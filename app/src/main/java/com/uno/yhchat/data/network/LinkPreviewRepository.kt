package com.uno.yhchat.data.network

import android.content.Context
import android.net.Uri
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ShareInfoRequest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.nio.charset.Charset
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class LinkPreviewData(
    val originalUrl: String,
    val resolvedUrl: String,
    val title: String,
    val description: String = "",
    val siteName: String = "",
    val imageUrl: String? = null,
    val faviconUrl: String? = null,
    val badgeLabel: String? = null,
    val isYunhuNative: Boolean = false
)

/**
 * 内置原生外链与云湖内链解析引擎：
 * - 纯原生 Kotlin + OkHttp 流式解析 HTML `<head>` / OpenGraph / Twitter Card / `<title>` / favicon 与重定向；
 * - 原生识别并解析 `yunhu://` 内链、`yhfx.jwznb.com/share` 分享页、`yhchat.com` 文章/分区、OAuth2 授权链；
 * - 具备内存 LRU 缓存、并发请求去重、私有网段防 SSRF 拦截与 96KB 体积上限。
 */
object LinkPreviewRepository {
    private const val MAX_CACHE_ENTRIES = 256
    private const val MAX_HTML_BYTES = 96 * 1024
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private sealed interface CacheSlot {
        data class Hit(val data: LinkPreviewData) : CacheSlot
        data object Miss : CacheSlot
    }

    private val cache: MutableMap<String, CacheSlot> = Collections.synchronizedMap(
        object : LinkedHashMap<String, CacheSlot>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheSlot>?): Boolean {
                return size > MAX_CACHE_ENTRIES
            }
        }
    )

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<LinkPreviewData?>>()

    private val previewHttpClient by lazy {
        ApiClient.okHttp().newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val fencedCodeRegex = Regex("(?s)(```|~~~).*?\\1")
    private val inlineCodeRegex = Regex("`[^`\\n]+`")
    private val markdownImageRegex = Regex("""!\[[^\]\n]*]\([^)\n]+\)""")
    private val markdownLinkRegex = Regex("""\[[^\]\n]+]\(([^)\s\n]+)(?:\s+"[^"]*")?\)""")
    private val bareUrlRegex = Regex(
        """(yunhu://[\w\-._~:/?#\[\]@!$&'()*+,;=%]+|https?://[\w\-._~:/?#\[\]@!$&'()*+,;=%]+|www\.[\w\-._~:/?#\[\]@!$&'()*+,;=%]+)""",
        RegexOption.IGNORE_CASE
    )

    private val nonHtmlExtensions = setOf(
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "ico", "avif",
        "mp4", "mkv", "mov", "webm", "avi", "flv", "m3u8",
        "mp3", "wav", "ogg", "flac", "aac", "m4a", "opus",
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz",
        "apk", "exe", "dmg", "msi", "deb", "rpm", "iso",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "ttf", "otf", "woff", "woff2"
    )

    /**
     * 从纯文本或 Markdown 中提取适合生成原生外链/内链预览卡片的链接列表（去重，跳过代码块与图片链接）。
     */
    fun extractPreviewableLinks(
        text: String,
        isMarkdown: Boolean,
        maxLinks: Int = 2
    ): List<String> {
        if (text.isBlank() || maxLinks <= 0) return emptyList()
        if (!text.contains("://") && !text.contains("www.", ignoreCase = true)) {
            return emptyList()
        }

        val cleaned = if (isMarkdown) {
            text.replace(fencedCodeRegex, " ")
                .replace(inlineCodeRegex, " ")
                .replace(markdownImageRegex, " ")
        } else {
            text
        }

        val found = LinkedHashSet<String>()

        if (isMarkdown) {
            markdownLinkRegex.findAll(cleaned).forEach { match ->
                val normalized = sanitizeExtractedUrl(match.groupValues[1])
                if (normalized != null && isPreviewCandidate(normalized)) {
                    found += normalized
                    if (found.size >= maxLinks) return found.toList()
                }
            }
        }

        val plainForBare = if (isMarkdown) {
            cleaned.replace(markdownLinkRegex, " ")
        } else {
            cleaned
        }

        bareUrlRegex.findAll(plainForBare).forEach { match ->
            val normalized = sanitizeExtractedUrl(match.value)
            if (normalized != null && isPreviewCandidate(normalized)) {
                found += normalized
                if (found.size >= maxLinks) return found.toList()
            }
        }

        return found.toList()
    }

    fun getCached(rawUrl: String): LinkPreviewData? {
        val key = sanitizeExtractedUrl(rawUrl) ?: return null
        return when (val slot = synchronized(cache) { cache[key] }) {
            is CacheSlot.Hit -> slot.data
            else -> null
        }
    }

    fun isCached(rawUrl: String): Boolean {
        val key = sanitizeExtractedUrl(rawUrl) ?: return false
        return synchronized(cache) { cache.containsKey(key) }
    }

    suspend fun resolvePreview(context: Context, rawUrl: String): LinkPreviewData? {
        val normalized = sanitizeExtractedUrl(rawUrl) ?: return null
        synchronized(cache) {
            when (val slot = cache[normalized]) {
                is CacheSlot.Hit -> return slot.data
                CacheSlot.Miss -> return null
                null -> Unit
            }
        }

        val existing = inFlight[normalized]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<LinkPreviewData?>()
        val raced = inFlight.putIfAbsent(normalized, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val result = withContext(Dispatchers.IO) {
                resolveInternal(context.applicationContext, normalized)
            }
            synchronized(cache) {
                cache[normalized] = if (result != null) CacheSlot.Hit(result) else CacheSlot.Miss
            }
            deferred.complete(result)
            result
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (_: Exception) {
            synchronized(cache) {
                cache[normalized] = CacheSlot.Miss
            }
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(normalized, deferred)
        }
    }

    private suspend fun resolveInternal(appContext: Context, url: String): LinkPreviewData? {
        // 1. 优先尝试原生解析云湖内链与官方网页链
        resolveYunhuNativeLink(appContext, url)?.let { return it }

        // 2. 外部 HTTP(S) 链接优先使用多平台免登录解析引擎（B站/酷安/抖音/快手/小红书/知乎/微博/GitHub）
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        if (!isSafePublicHost(httpUrl.host)) return null

        if (ExternalContentParserRepository.isSupportedShareUrl(url)) {
            val rich = ExternalContentParserRepository.parse(url)
            if (rich != null) {
                val cleanSummary = rich.summary
                    .lines()
                    .firstOrNull { line ->
                        line.isNotBlank() &&
                            !line.contains("下载 App", ignoreCase = true) &&
                            !line.contains("立即打开", ignoreCase = true) &&
                            !line.contains("wplayer", ignoreCase = true)
                    }.orEmpty()
                val metaLine = listOfNotNull(
                    rich.authorName.takeIf { it.isNotBlank() },
                    rich.publishTime.takeIf { it.isNotBlank() },
                    cleanSummary.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                return LinkPreviewData(
                    originalUrl = url,
                    resolvedUrl = rich.resolvedUrl,
                    title = rich.title,
                    description = metaLine.take(180),
                    siteName = rich.platformName,
                    imageUrl = rich.coverUrl,
                    badgeLabel = "${rich.platformName} · 免登录",
                    isYunhuNative = false
                )
            }
        }

        return fetchHtmlPreview(appContext, url, httpUrl)
    }

    private suspend fun resolveYunhuNativeLink(
        appContext: Context,
        url: String
    ): LinkPreviewData? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()

        // OAuth2 授权链（yunhu://oauth/app/open 或 https://oauth2.jwzhd.com/oauth/app/open）
        val oauthReqId = extractOAuthRequestId(url)
        if (oauthReqId != null && (scheme == "yunhu" || host == "oauth2.jwzhd.com")) {
            return LinkPreviewData(
                originalUrl = url,
                resolvedUrl = url,
                title = "云湖 OAuth2 授权登录",
                description = "点击确认第三方应用授权请求",
                siteName = "云湖安全中心",
                badgeLabel = "OAuth2 授权",
                isYunhuNative = true
            )
        }

        // 云湖分享链接（https://yhfx.jwznb.com/share?key=...&ts=... 或 yunhu://jwznb.com/share?... / yunhu://share?...）
        val isShareUrl = ((host == "yhfx.jwznb.com" || host == "jwznb.com") && path.startsWith("/share")) ||
            (scheme == "yunhu" && (host == "share" || host == "jwznb.com" || host == "yhfx.jwznb.com"))
        if (isShareUrl) {
            val key = uri.getQueryParameter("key") ?: uri.getQueryParameter("share_key")
            val ts = uri.getQueryParameter("ts") ?: uri.getQueryParameter("share_ts")
            if (!key.isNullOrBlank() && !ts.isNullOrBlank()) {
                val token = runCatching {
                    UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                }.getOrNull()
                if (!token.isNullOrBlank()) {
                    val info = runCatching {
                        ApiClient.apiService.getShareInfo(token, ShareInfoRequest(key.trim(), ts.trim()))
                            .body()?.data?.share
                    }.getOrNull()
                    if (info != null && info.chatId.isNotBlank()) {
                        val badge = when (info.chatType) {
                            2 -> "云湖群聊"
                            3 -> "云湖机器人"
                            else -> "云湖用户"
                        }
                        return LinkPreviewData(
                            originalUrl = url,
                            resolvedUrl = url,
                            title = info.chatName.ifBlank { "云湖会话 ${info.chatId}" },
                            description = "ID ${info.chatId} · 点击查看会话详情",
                            siteName = "云湖分享",
                            imageUrl = info.imageUrl.takeIf { it.isNotBlank() },
                            badgeLabel = badge,
                            isYunhuNative = true
                        )
                    }
                }
                return LinkPreviewData(
                    originalUrl = url,
                    resolvedUrl = url,
                    title = "云湖会话分享链接",
                    description = "点击在应用内解析并查看会话详情",
                    siteName = "云湖分享",
                    badgeLabel = "云湖内链",
                    isYunhuNative = true
                )
            }
        }

        // yunhu:// 内链协议
        if (scheme == "yunhu") {
            return when (host) {
                "chat-add", "chat" -> {
                    val id = uri.getQueryParameter("id")
                        ?: uri.getQueryParameter("chatId")
                        ?: uri.getQueryParameter("chat_id")
                        ?: return null
                    val chatType = chatTypeOf(
                        uri.getQueryParameter("type")
                            ?: uri.getQueryParameter("chatType")
                            ?: uri.getQueryParameter("chat_type")
                    )
                    val (badge, label) = when (chatType) {
                        2 -> "云湖群聊" to "群聊 $id"
                        3 -> "云湖机器人" to "机器人 $id"
                        else -> "云湖用户" to "用户 $id"
                    }
                    LinkPreviewData(
                        originalUrl = url,
                        resolvedUrl = url,
                        title = label,
                        description = "点击查看详情或发起聊天",
                        siteName = "云湖内链",
                        badgeLabel = badge,
                        isYunhuNative = true
                    )
                }

                "group", "user", "bot" -> {
                    val id = uri.getQueryParameter("id")
                        ?: uri.getQueryParameter("chatId")
                        ?: uri.lastPathSegment
                        ?: return null
                    val (badge, label) = when (host) {
                        "group" -> "云湖群聊" to "群聊 $id"
                        "bot" -> "云湖机器人" to "机器人 $id"
                        else -> "云湖用户" to "用户 $id"
                    }
                    LinkPreviewData(
                        originalUrl = url,
                        resolvedUrl = url,
                        title = label,
                        description = "点击查看详情或发起聊天",
                        siteName = "云湖内链",
                        badgeLabel = badge,
                        isYunhuNative = true
                    )
                }

                "post-detail", "post" -> {
                    val id = (uri.getQueryParameter("id")
                        ?: uri.getQueryParameter("postId")
                        ?: uri.lastPathSegment)?.toIntOrNull()
                        ?: return null
                    LinkPreviewData(
                        originalUrl = url,
                        resolvedUrl = url,
                        title = "云湖社区文章 #$id",
                        description = "点击直接跳转至文章详情页",
                        siteName = "云湖社区",
                        badgeLabel = "云湖文章",
                        isYunhuNative = true
                    )
                }

                "alley-detail", "board-detail", "ba-detail", "alley", "board" -> {
                    val id = (uri.getQueryParameter("id")
                        ?: uri.getQueryParameter("boardId")
                        ?: uri.lastPathSegment)?.toIntOrNull()
                        ?: return null
                    LinkPreviewData(
                        originalUrl = url,
                        resolvedUrl = url,
                        title = "云湖社区分区 #$id",
                        description = "点击浏览分区内容与文章",
                        siteName = "云湖社区",
                        badgeLabel = "云湖分区",
                        isYunhuNative = true
                    )
                }

                else -> null
            }
        }

        // 云湖官网社区外链（https://www.yhchat.com/c/p/{id} 与 /c/b/{id}）
        if (host == "www.yhchat.com" || host == "yhchat.com") {
            val postId = extractNumericPathId(path, listOf("/c/p/", "/post/"))
                ?: uri.getQueryParameter("postId")?.toIntOrNull()
            if (postId != null && postId > 0) {
                val htmlMeta = url.toHttpUrlOrNull()?.let { fetchHtmlPreview(appContext, url, it) }
                return LinkPreviewData(
                    originalUrl = url,
                    resolvedUrl = url,
                    title = htmlMeta?.title?.takeIf { it.isNotBlank() } ?: "云湖社区文章 #$postId",
                    description = htmlMeta?.description?.takeIf { it.isNotBlank() } ?: "点击直接打开社区文章详情",
                    siteName = "云湖社区",
                    imageUrl = htmlMeta?.imageUrl,
                    faviconUrl = htmlMeta?.faviconUrl,
                    badgeLabel = "云湖文章",
                    isYunhuNative = true
                )
            }

            val boardId = extractNumericPathId(path, listOf("/c/b/", "/c/ba/", "/c/alley/", "/ba/"))
                ?: uri.getQueryParameter("boardId")?.toIntOrNull()
            if (boardId != null && boardId > 0) {
                val htmlMeta = url.toHttpUrlOrNull()?.let { fetchHtmlPreview(appContext, url, it) }
                return LinkPreviewData(
                    originalUrl = url,
                    resolvedUrl = url,
                    title = htmlMeta?.title?.takeIf { it.isNotBlank() } ?: "云湖社区分区 #$boardId",
                    description = htmlMeta?.description?.takeIf { it.isNotBlank() } ?: "点击直接打开社区分区",
                    siteName = "云湖社区",
                    imageUrl = htmlMeta?.imageUrl,
                    faviconUrl = htmlMeta?.faviconUrl,
                    badgeLabel = "云湖分区",
                    isYunhuNative = true
                )
            }
        }

        return null
    }

    private suspend fun fetchHtmlPreview(
        appContext: Context,
        originalUrl: String,
        httpUrl: HttpUrl
    ): LinkPreviewData? {
        val request = Request.Builder()
            .url(httpUrl)
            .header("User-Agent", MOBILE_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .get()
            .build()

        previewHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val finalUrl = response.request.url
            val finalUrlString = finalUrl.toString()

            // 如果短链接重定向到了云湖内链/分享页，则直接转为原生云湖解析卡片
            if (!finalUrlString.equals(originalUrl, ignoreCase = true)) {
                resolveYunhuNativeLink(appContext, finalUrlString)?.let { nativePreview ->
                    return nativePreview.copy(originalUrl = originalUrl)
                }
            }

            if (!isSafePublicHost(finalUrl.host)) return null

            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.isNotEmpty() &&
                !contentType.contains("text/html") &&
                !contentType.contains("application/xhtml+xml")
            ) {
                return null
            }

            val body = response.body ?: return null
            val rawBytes = readLimitedBytes(body.byteStream(), MAX_HTML_BYTES)
            if (rawBytes.isEmpty()) return null

            val charset = detectCharset(contentType, rawBytes)
            val html = String(rawBytes, charset)

            // 检查 <meta http-equiv="refresh" content="0;url=..."> 是否指向云湖链接
            extractMetaRefreshTarget(html, finalUrl)?.let { refreshTarget ->
                if (refreshTarget.startsWith("yunhu://", ignoreCase = true) ||
                    refreshTarget.contains("yhfx.jwznb.com/share", ignoreCase = true) ||
                    refreshTarget.contains("yhchat.com/c/", ignoreCase = true)
                ) {
                    resolveYunhuNativeLink(appContext, refreshTarget)?.let { nativePreview ->
                        return nativePreview.copy(originalUrl = originalUrl)
                    }
                }
            }

            val headHtml = extractHeadSection(html)
            val metaTags = parseMetaTags(headHtml)

            val title = firstNonBlank(
                metaTags["og:title"],
                metaTags["twitter:title"],
                metaTags["title"],
                extractHtmlTitle(headHtml)
            )?.let(::cleanText)

            val description = firstNonBlank(
                metaTags["og:description"],
                metaTags["twitter:description"],
                metaTags["description"]
            )?.let(::cleanText).orEmpty()

            if (title.isNullOrBlank() && description.isBlank()) return null

            val rawImage = firstNonBlank(
                metaTags["og:image"],
                metaTags["og:image:secure_url"],
                metaTags["twitter:image"],
                metaTags["twitter:image:src"]
            )
            val imageUrl = resolveRelativeHttpUrl(finalUrl, rawImage)
            val rawFavicon = extractFaviconHref(headHtml)
            val faviconUrl = resolveRelativeHttpUrl(finalUrl, rawFavicon)
                ?: "${finalUrl.scheme}://${finalUrl.host}/favicon.ico"
            val siteName = firstNonBlank(
                metaTags["og:site_name"],
                metaTags["application-name"]
            )?.let(::cleanText) ?: friendlySiteName(finalUrl.host)

            return LinkPreviewData(
                originalUrl = originalUrl,
                resolvedUrl = finalUrlString,
                title = title?.take(120) ?: finalUrl.host,
                description = description.take(200),
                siteName = siteName.take(40),
                imageUrl = imageUrl,
                faviconUrl = faviconUrl,
                badgeLabel = siteBadgeForHost(finalUrl.host),
                isYunhuNative = false
            )
        }
    }

    private fun readLimitedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
        val buffer = ByteArray(4096)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun detectCharset(contentType: String, bytes: ByteArray): Charset {
        val headerMatch = Regex("""charset\s*=\s*["']?([a-zA-Z0-9_\-]+)""", RegexOption.IGNORE_CASE)
            .find(contentType)
            ?.groupValues
            ?.getOrNull(1)
        if (!headerMatch.isNullOrBlank()) {
            resolveCharset(headerMatch)?.let { return it }
        }

        val probe = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        val metaMatch = Regex(
            """<meta[^>]+charset\s*=\s*["']?\s*([a-zA-Z0-9_\-]+)""",
            RegexOption.IGNORE_CASE
        ).find(probe)?.groupValues?.getOrNull(1)
        if (!metaMatch.isNullOrBlank()) {
            resolveCharset(metaMatch)?.let { return it }
        }
        return Charsets.UTF_8
    }

    private fun resolveCharset(name: String): Charset? {
        val normalized = when (name.trim().lowercase()) {
            "gb2312", "gbk" -> "GB18030"
            else -> name.trim()
        }
        return runCatching { Charset.forName(normalized) }.getOrNull()
    }

    private fun extractHeadSection(html: String): String {
        val headEnd = html.indexOf("</head>", ignoreCase = true)
        return if (headEnd > 0) {
            html.substring(0, minOf(headEnd + 7, html.length))
        } else {
            html.take(32 * 1024)
        }
    }

    private val metaTagRegex = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val attrRegex = Regex(
        """([a-zA-Z0-9_:\-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))"""
    )
    private val titleTagRegex = Regex("""<title\b[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val linkTagRegex = Regex("""<link\b[^>]*>""", RegexOption.IGNORE_CASE)

    private fun parseMetaTags(headHtml: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        metaTagRegex.findAll(headHtml).forEach { tagMatch ->
            val attrs = parseAttributes(tagMatch.value)
            val key = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])
                ?.trim()
                ?.lowercase()
                ?: return@forEach
            val content = attrs["content"]?.trim().orEmpty()
            if (content.isNotEmpty() && !map.containsKey(key)) {
                map[key] = content
            }
        }
        return map
    }

    private fun extractMetaRefreshTarget(html: String, baseUrl: HttpUrl): String? {
        val head = extractHeadSection(html)
        metaTagRegex.findAll(head).forEach { tagMatch ->
            val attrs = parseAttributes(tagMatch.value)
            if (attrs["http-equiv"]?.equals("refresh", ignoreCase = true) == true) {
                val content = attrs["content"].orEmpty()
                val urlPart = Regex("""url\s*=\s*['"]?([^'";\s>]+)""", RegexOption.IGNORE_CASE)
                    .find(content)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim()
                    ?: return@forEach
                if (urlPart.startsWith("yunhu://", ignoreCase = true)) {
                    return normalizeUrl(urlPart)
                }
                return resolveRelativeHttpUrl(baseUrl, urlPart)
            }
        }
        return null
    }

    private fun extractHtmlTitle(headHtml: String): String? =
        titleTagRegex.find(headHtml)?.groupValues?.getOrNull(1)

    private fun extractFaviconHref(headHtml: String): String? {
        var fallback: String? = null
        linkTagRegex.findAll(headHtml).forEach { tagMatch ->
            val attrs = parseAttributes(tagMatch.value)
            val rel = attrs["rel"]?.lowercase().orEmpty()
            val href = attrs["href"]?.trim().orEmpty()
            if (href.isEmpty()) return@forEach
            if (rel.contains("apple-touch-icon")) {
                return href
            }
            if (rel.contains("icon") && fallback == null) {
                fallback = href
            }
        }
        return fallback
    }

    private fun parseAttributes(tag: String): Map<String, String> {
        val attrs = HashMap<String, String>()
        attrRegex.findAll(tag).forEach { m ->
            val name = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty {
                m.groupValues[3].ifEmpty { m.groupValues[4] }
            }
            attrs[name] = value
        }
        return attrs
    }

    private fun resolveRelativeHttpUrl(baseUrl: HttpUrl, raw: String?): String? {
        val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (cleaned.startsWith("data:", ignoreCase = true) || cleaned.startsWith("javascript:", ignoreCase = true)) {
            return null
        }
        val resolved = baseUrl.resolve(cleaned) ?: return null
        val scheme = resolved.scheme.lowercase()
        if (scheme != "http" && scheme != "https") return null
        return resolved.toString()
    }

    private fun sanitizeExtractedUrl(raw: String): String? {
        val normalized = normalizeUrl(raw)
        if (normalized.isBlank()) return null
        var end = normalized.length
        while (end > 0) {
            val ch = normalized[end - 1]
            val trim = when (ch) {
                '.', ',', ';', ':', '!', '?', '。', '，', '；', '：', '！', '？', '、', '》', '】', '”', '’' -> true
                ')' -> normalized.substring(0, end).count { it == ')' } > normalized.substring(0, end).count { it == '(' }
                ']' -> normalized.substring(0, end).count { it == ']' } > normalized.substring(0, end).count { it == '[' }
                else -> false
            }
            if (!trim) break
            end--
        }
        val trimmed = normalized.substring(0, end)
        if (trimmed.isBlank()) return null
        return when {
            trimmed.startsWith("yunhu://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            else -> null
        }
    }

    private fun isPreviewCandidate(url: String): Boolean {
        if (url.startsWith("yunhu://", ignoreCase = true)) {
            val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull().orEmpty()
            return host != "ad" && host.isNotEmpty()
        }
        val httpUrl = url.toHttpUrlOrNull() ?: return false
        val lastSeg = httpUrl.pathSegments.lastOrNull().orEmpty()
        val ext = lastSeg.substringAfterLast('.', "").lowercase()
        if (ext.isNotEmpty() && ext in nonHtmlExtensions) return false
        return true
    }

    private fun isSafePublicHost(host: String): Boolean {
        val lower = host.lowercase()
        if (lower.isBlank() || lower == "localhost" || lower.endsWith(".local") || lower.endsWith(".internal")) {
            return false
        }
        return runCatching {
            val addresses = InetAddress.getAllByName(lower)
            addresses.isNotEmpty() && addresses.none { addr ->
                addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
            }
        }.getOrDefault(false)
    }

    private fun extractNumericPathId(path: String, prefixes: List<String>): Int? {
        for (prefix in prefixes) {
            if (path.startsWith(prefix, ignoreCase = true)) {
                val id = path.substring(prefix.length)
                    .substringBefore('/')
                    .substringBefore('?')
                    .toIntOrNull()
                if (id != null && id > 0) return id
            }
        }
        return null
    }

    private fun friendlySiteName(host: String): String {
        val clean = host.lowercase().removePrefix("www.").removePrefix("m.")
        return when {
            clean == "github.com" -> "GitHub"
            clean.endsWith("bilibili.com") || clean == "b23.tv" -> "哔哩哔哩"
            clean.endsWith("coolapk.com") -> "酷安"
            clean.endsWith("douyin.com") || clean.endsWith("iesdouyin.com") -> "抖音"
            clean.endsWith("kuaishou.com") -> "快手"
            clean.endsWith("xiaohongshu.com") || clean == "xhslink.com" -> "小红书"
            clean.endsWith("zhihu.com") -> "知乎"
            clean.endsWith("weibo.com") || clean.endsWith("weibo.cn") -> "微博"
            clean.endsWith("toutiao.com") -> "今日头条"
            clean == "youtube.com" || clean == "youtu.be" -> "YouTube"
            clean == "yhchat.com" || clean == "yhfx.jwznb.com" -> "云湖"
            clean == "gitee.com" -> "Gitee"
            else -> clean
        }
    }

    private fun siteBadgeForHost(host: String): String? {
        val clean = host.lowercase().removePrefix("www.").removePrefix("m.")
        return when {
            clean == "github.com" -> "GitHub"
            clean.endsWith("bilibili.com") || clean == "b23.tv" -> "B站"
            clean.endsWith("coolapk.com") -> "酷安"
            clean.endsWith("douyin.com") || clean.endsWith("iesdouyin.com") -> "抖音"
            clean.endsWith("kuaishou.com") -> "快手"
            clean.endsWith("xiaohongshu.com") || clean == "xhslink.com" -> "小红书"
            clean.endsWith("zhihu.com") -> "知乎"
            clean.endsWith("weibo.com") || clean.endsWith("weibo.cn") -> "微博"
            clean.endsWith("toutiao.com") -> "今日头条"
            clean == "youtube.com" || clean == "youtu.be" -> "YouTube"
            clean == "gitee.com" -> "Gitee"
            else -> null
        }
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }

    private fun cleanText(raw: String): String =
        unescapeHtmlEntities(raw)
            .replace(Regex("\\s+"), " ")
            .trim()

    private val numericEntityRegex = Regex("""&#(x?[0-9a-fA-F]+);""")

    private fun unescapeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var text = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        if (text.contains("&#")) {
            text = numericEntityRegex.replace(text) { m ->
                val token = m.groupValues[1]
                val codePoint = if (token.startsWith("x", ignoreCase = true)) {
                    token.substring(1).toIntOrNull(16)
                } else {
                    token.toIntOrNull(10)
                }
                if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                    String(Character.toChars(codePoint))
                } else {
                    m.value
                }
            }
        }
        return text
    }

/** 移送自 Mx-Pri：URL 首尾清洗与 HTML 实体还原 */
private fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim().removePrefix("<").removeSuffix(">").trim()
    return if (trimmed.contains("&amp;", ignoreCase = true)) {
        trimmed.replace("&amp;", "&", ignoreCase = true)
    } else trimmed
}

private fun chatTypeOf(type: String?): Int = when (type?.trim()?.lowercase()) {
    "user", "1" -> 1
    "group", "2" -> 2
    "bot", "3" -> 3
    else -> 1
}

private fun extractOAuthRequestId(input: String): String? {
    val uri = runCatching { Uri.parse(input.trim()) }.getOrNull() ?: return null
    return uri.getQueryParameter("req_id")
        ?: uri.getQueryParameter("request_id")
        ?: uri.getQueryParameter("requestId")
}
}
