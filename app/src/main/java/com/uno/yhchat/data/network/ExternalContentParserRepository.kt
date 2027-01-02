package com.uno.yhchat.data.network

import android.net.Uri
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ParsedExternalContent(
    val originalUrl: String,
    val resolvedUrl: String,
    val platformId: String,
    val platformName: String,
    val title: String,
    val body: String = "",
    val summary: String = "",
    val authorName: String = "",
    val authorAvatar: String? = null,
    val publishTime: String = "",
    val locationLabel: String = "",
    val coverUrl: String? = null,
    val images: List<String> = emptyList(),
    val stats: List<Pair<String, String>> = emptyList(),
    val tags: List<String> = emptyList(),
    val imageReferer: String? = null
)

/**
 * 多平台免登录内容解析引擎：
 * 支持 B站、酷安、抖音、快手、小红书、知乎、微博、今日头条、GitHub 及通用文章页的免登录元数据与正文解析。
 * 严格执行公网地址校验（防 SSRF）、响应体积上限与纯文本安全清洗。
 */
object ExternalContentParserRepository {
    private const val MAX_CACHE_SIZE = 128
    private const val MAX_RESPONSE_BYTES = 512 * 1024
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val client by lazy {
        ApiClient.okHttp().newBuilder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val noRedirectClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /** 内存 CookieJar：B 站等站点 API 需要首页下发的 buvid3/b_nut 才能通过风控。 */
    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()
    private val cookieClient by lazy {
        client.newBuilder()
            .cookieJar(object : CookieJar {
                override fun loadForRequest(url: HttpUrl): List<Cookie> =
                    cookieStore[url.host].orEmpty()
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    if (cookies.isNotEmpty()) cookieStore[url.host] = cookies
                }
            })
            .build()
    }

    private val cache: MutableMap<String, ParsedExternalContent> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ParsedExternalContent>(MAX_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedExternalContent>?): Boolean =
                size > MAX_CACHE_SIZE
        }
    )

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ParsedExternalContent?>>()

    enum class Platform(val id: String, val displayName: String, val referer: String) {
        BILIBILI("bilibili", "哔哩哔哩", "https://www.bilibili.com/"),
        COOLAPK("coolapk", "酷安", "https://www.coolapk.com/"),
        DOUYIN("douyin", "抖音", "https://www.douyin.com/"),
        KUAISHOU("kuaishou", "快手", "https://www.kuaishou.com/"),
        XIAOHONGSHU("xiaohongshu", "小红书", "https://www.xiaohongshu.com/"),
        ZHIHU("zhihu", "知乎", "https://www.zhihu.com/"),
        WEIBO("weibo", "微博", "https://m.weibo.cn/"),
        TOUTIAO("toutiao", "今日头条", "https://www.toutiao.com/"),
        GITHUB("github", "GitHub", "https://github.com/"),
        GENERIC("generic", "网页速览", "")
    }

    fun detectPlatform(url: String): Platform? {
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isBlank()) return null
        return when {
            host.endsWith("bilibili.com") || host == "b23.tv" || host.endsWith(".b23.tv") || host == "bili2233.cn" ->
                Platform.BILIBILI
            host.endsWith("coolapk.com") ->
                Platform.COOLAPK
            host.endsWith("douyin.com") || host.endsWith("iesdouyin.com") ->
                Platform.DOUYIN
            host.endsWith("kuaishou.com") || host.endsWith("chenzhongtech.com") ->
                Platform.KUAISHOU
            host.endsWith("xiaohongshu.com") || host == "xhslink.com" || host.endsWith(".xhslink.com") ->
                Platform.XIAOHONGSHU
            host.endsWith("zhihu.com") ->
                Platform.ZHIHU
            host.endsWith("weibo.com") || host.endsWith("weibo.cn") ->
                Platform.WEIBO
            host.endsWith("toutiao.com") || host.endsWith("snssdk.com") ->
                Platform.TOUTIAO
            host == "github.com" ->
                Platform.GITHUB
            else -> null
        }
    }

    fun isSupportedShareUrl(url: String): Boolean {
        val platform = detectPlatform(url) ?: return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val path = uri.path.orEmpty()
        // 避免拦截平台首页根目录，仅解析具体分享内容页
        return when (platform) {
            Platform.GITHUB -> path.split('/').filter { it.isNotBlank() }.size >= 2
            Platform.BILIBILI -> uri.host?.lowercase() == "b23.tv" || path.length > 2
            Platform.XIAOHONGSHU -> uri.host?.lowercase()?.contains("xhslink") == true || path.length > 2
            Platform.DOUYIN -> uri.host?.lowercase()?.startsWith("v.") == true || path.length > 2
            Platform.KUAISHOU -> uri.host?.lowercase()?.startsWith("v.") == true || path.length > 2
            else -> path.length > 2
        }
    }

    fun getCached(url: String): ParsedExternalContent? = synchronized(cache) { cache[url] }

    suspend fun parse(rawUrl: String, forceRefresh: Boolean = false): ParsedExternalContent? {
        val normalized = rawUrl.trim()
        if (!normalized.startsWith("http://", ignoreCase = true) &&
            !normalized.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        if (!forceRefresh) {
            synchronized(cache) { cache[normalized] }?.let { return it }
        }
        val existing = inFlight[normalized]
        if (existing != null && !forceRefresh) return existing.await()

        val deferred = CompletableDeferred<ParsedExternalContent?>()
        val raced = inFlight.putIfAbsent(normalized, deferred)
        if (raced != null && !forceRefresh) return raced.await()

        return try {
            val result = withContext(Dispatchers.IO) {
                parseInternal(normalized)
            }
            if (result != null) {
                synchronized(cache) { cache[normalized] = result }
            }
            deferred.complete(result)
            result
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (_: Exception) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(normalized, deferred)
        }
    }

    private fun parseInternal(originalUrl: String): ParsedExternalContent? {
        val initialHttp = originalUrl.toHttpUrlOrNull() ?: return null
        if (!isSafePublicHost(initialHttp.host)) return null

        val resolvedUrl = resolveShortLinkIfNeeded(originalUrl) ?: originalUrl
        val resolvedHttp = resolvedUrl.toHttpUrlOrNull() ?: return null
        if (!isSafePublicHost(resolvedHttp.host)) return null

        val platform = detectPlatform(resolvedUrl) ?: detectPlatform(originalUrl) ?: Platform.GENERIC

        val parsed = when (platform) {
            Platform.BILIBILI -> parseBilibili(originalUrl, resolvedUrl)
            Platform.COOLAPK -> parseCoolApk(originalUrl, resolvedUrl)
            Platform.DOUYIN -> parseDouyin(originalUrl, resolvedUrl)
            Platform.KUAISHOU -> parseKuaishou(originalUrl, resolvedUrl)
            Platform.XIAOHONGSHU -> parseXiaohongshu(originalUrl, resolvedUrl)
            Platform.ZHIHU -> parseZhihu(originalUrl, resolvedUrl)
            Platform.WEIBO -> parseWeibo(originalUrl, resolvedUrl)
            Platform.TOUTIAO -> parseToutiao(originalUrl, resolvedUrl)
            Platform.GITHUB -> parseGitHub(originalUrl, resolvedUrl)
            Platform.GENERIC -> null
        }

        if (parsed != null && parsed.title.isNotBlank() && !isNoiseLine(parsed.title)) {
            return parsed
        }
        return parseGenericHtml(originalUrl, resolvedUrl, platform)
    }

    private fun resolveShortLinkIfNeeded(url: String): String? {
        val host = url.toHttpUrlOrNull()?.host?.lowercase().orEmpty()
        val isShort = host == "b23.tv" ||
            host.endsWith(".b23.tv") ||
            host == "bili2233.cn" ||
            host == "v.douyin.com" ||
            host == "v.kuaishou.com" ||
            host == "xhslink.com" ||
            host.endsWith(".xhslink.com") ||
            host == "t.cn"
        if (!isShort) return url

        var current = url
        repeat(5) {
            val httpUrl = current.toHttpUrlOrNull() ?: return current
            if (!isSafePublicHost(httpUrl.host)) return null
            val req = Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_UA)
                .get()
                .build()
            val next = runCatching {
                noRedirectClient.newCall(req).execute().use { resp ->
                    val location = resp.header("Location")?.trim()
                    if (resp.code in 300..399 && !location.isNullOrBlank()) {
                        httpUrl.resolve(location)?.toString()
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (next == null) {
                // 部分短链直接返回 200 + JS 跳转或由客户端跟随重定向，再试一次跟随模式
                val followed = runCatching {
                    client.newCall(req).execute().use { resp -> resp.request.url.toString() }
                }.getOrNull()
                return if (followed != null && followed != current) followed else current
            }
            current = next
        }
        return current
    }

    private fun parseBilibili(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val bvMatch = Regex("""(BV[0-9A-Za-z]{10})""").find(resolvedUrl)
        val avMatch = Regex("""/av(\d+)""", RegexOption.IGNORE_CASE).find(resolvedUrl)
        val cvMatch = Regex("""/read/cv(\d+)""", RegexOption.IGNORE_CASE).find(resolvedUrl)
        val opusMatch = Regex("""/(?:opus|dynamic)/(\d+)""").find(resolvedUrl)

        if (bvMatch != null || avMatch != null) {
            val apiUrl = if (bvMatch != null) {
                "https://api.bilibili.com/x/web-interface/view?bvid=${bvMatch.groupValues[1]}"
            } else {
                "https://api.bilibili.com/x/web-interface/view?aid=${avMatch!!.groupValues[1]}"
            }
            val json = fetchBiliJson(apiUrl)
            val data = json?.optJSONObject("data")
            if (data != null && json.optInt("code", -1) == 0) {
                val title = cleanBiliTitle(data.optString("title"))
                val desc = data.optString("desc").trim()
                val owner = data.optJSONObject("owner")
                val stat = data.optJSONObject("stat")
                val pic = normalizeMediaUrl(data.optString("pic"))
                val pubDate = data.optLong("pubdate", 0L)
                val duration = data.optInt("duration", 0)
                val tname = data.optString("tname").trim()
                val stats = buildList {
                    stat?.optLong("view", -1)?.takeIf { it >= 0 }?.let { add("播放" to formatCount(it)) }
                    stat?.optLong("like", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                    stat?.optLong("coin", -1)?.takeIf { it >= 0 }?.let { add("投币" to formatCount(it)) }
                    stat?.optLong("favorite", -1)?.takeIf { it >= 0 }?.let { add("收藏" to formatCount(it)) }
                    stat?.optLong("danmaku", -1)?.takeIf { it >= 0 }?.let { add("弹幕" to formatCount(it)) }
                    if (duration > 0) add("时长" to formatDurationSec(duration))
                }
                val tags = buildList {
                    if (tname.isNotBlank()) add(tname)
                }
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = resolvedUrl,
                    platformId = Platform.BILIBILI.id,
                    platformName = Platform.BILIBILI.displayName,
                    title = title,
                    body = desc.ifBlank { "B站视频，点击下方按钮可在内置浏览器中观看。" },
                    summary = desc.take(140),
                    authorName = owner?.optString("name").orEmpty(),
                    authorAvatar = normalizeMediaUrl(owner?.optString("face")),
                    publishTime = formatEpochSeconds(pubDate),
                    coverUrl = pic,
                    images = listOfNotNull(pic),
                    stats = stats,
                    tags = tags,
                    imageReferer = Platform.BILIBILI.referer
                )
            }
        }

        if (cvMatch != null) {
            val cvId = cvMatch.groupValues[1]
            val viewInfo = fetchJson(
                "https://api.bilibili.com/x/article/viewinfo?id=$cvId",
                referer = Platform.BILIBILI.referer
            )?.optJSONObject("data")
            val html = fetchText(resolvedUrl, userAgent = DESKTOP_UA, referer = Platform.BILIBILI.referer)?.second.orEmpty()
            val title = viewInfo?.optString("title")?.takeIf { it.isNotBlank() }
                ?: extractMeta(html, "og:title")
                ?: "B站专栏 cv$cvId"
            val author = viewInfo?.optString("author_name").orEmpty()
            val banner = normalizeMediaUrl(viewInfo?.optString("banner_url"))
                ?: normalizeMediaUrl(extractMeta(html, "og:image"))
            val statsObj = viewInfo?.optJSONObject("stats")
            val stats = buildList {
                statsObj?.optLong("view", -1)?.takeIf { it >= 0 }?.let { add("阅读" to formatCount(it)) }
                statsObj?.optLong("like", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                statsObj?.optLong("reply", -1)?.takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
            }
            val articleBody = extractArticleSectionText(html)
                .ifBlank { extractMeta(html, "description").orEmpty() }
            val images = buildList {
                banner?.let { add(it) }
                addAll(extractImageUrlsFromHtml(html, "https://www.bilibili.com").filter { it != banner }.take(8))
            }
            return ParsedExternalContent(
                originalUrl = originalUrl,
                resolvedUrl = resolvedUrl,
                platformId = Platform.BILIBILI.id,
                platformName = "哔哩哔哩专栏",
                title = cleanText(title),
                body = articleBody,
                summary = articleBody.take(140),
                authorName = author,
                publishTime = formatEpochSeconds(viewInfo?.optLong("publish_time", 0L) ?: 0L),
                coverUrl = banner,
                images = images.distinct(),
                stats = stats,
                imageReferer = Platform.BILIBILI.referer
            )
        }

        if (opusMatch != null) {
            val dynamicId = opusMatch.groupValues[1]
            val json = fetchJson(
                "https://api.bilibili.com/x/polymer/web-dynamic/v1/detail?id=$dynamicId",
                referer = Platform.BILIBILI.referer
            )
            val item = json?.optJSONObject("data")?.optJSONObject("item")
            val modules = item?.optJSONObject("modules")
            val author = modules?.optJSONObject("module_author")
            val dynamic = modules?.optJSONObject("module_dynamic")
            val stat = modules?.optJSONObject("module_stat")
            val major = dynamic?.optJSONObject("major")
            val opus = major?.optJSONObject("opus")
            val title = opus?.optString("title").orEmpty().trim()
            val body = opus?.optJSONObject("summary")?.optString("text").orEmpty()
                .ifBlank { dynamic?.optJSONObject("desc")?.optString("text").orEmpty() }
            val pics = mutableListOf<String>()
            val picArray = opus?.optJSONArray("pics") ?: major?.optJSONObject("draw")?.optJSONArray("items")
            if (picArray != null) {
                for (i in 0 until picArray.length()) {
                    val picObj = picArray.optJSONObject(i)
                    normalizeMediaUrl(picObj?.optString("url") ?: picObj?.optString("src"))?.let { pics.add(it) }
                }
            }
            if (title.isNotBlank() || body.isNotBlank()) {
                val stats = buildList {
                    stat?.optJSONObject("like")?.optLong("count", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                    stat?.optJSONObject("comment")?.optLong("count", -1)?.takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                    stat?.optJSONObject("forward")?.optLong("count", -1)?.takeIf { it >= 0 }?.let { add("转发" to formatCount(it)) }
                }
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = resolvedUrl,
                    platformId = Platform.BILIBILI.id,
                    platformName = "哔哩哔哩动态",
                    title = title.ifBlank { "${author?.optString("name").orEmpty()} 的动态".trim() },
                    body = body,
                    summary = body.take(140),
                    authorName = author?.optString("name").orEmpty(),
                    authorAvatar = normalizeMediaUrl(author?.optString("face")),
                    publishTime = author?.optString("pub_time").orEmpty()
                        .ifBlank { formatEpochSeconds(author?.optLong("pub_ts", 0L) ?: 0L) },
                    coverUrl = pics.firstOrNull(),
                    images = pics.distinct(),
                    stats = stats,
                    imageReferer = Platform.BILIBILI.referer
                )
            }
        }
        // B 站 API 被风控时，直接从视频页 SSR 的 window.__INITIAL_STATE__ 提取结构化数据
        return parseBilibiliVideoFromHtml(originalUrl, resolvedUrl)
    }

    private fun parseBilibiliVideoFromHtml(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = DESKTOP_UA, referer = Platform.BILIBILI.referer)
            ?: return null
        val (finalUrl, html) = fetched
        val state = extractJsonObjectAfter(html, "window.__INITIAL_STATE__")
        val data = state?.optJSONObject("videoData")
        if (data != null && data.optString("title").isNotBlank()) {
            val title = cleanBiliTitle(data.optString("title"))
            val desc = data.optString("desc").trim()
            val owner = data.optJSONObject("owner")
            val stat = data.optJSONObject("stat")
            val pic = normalizeMediaUrl(data.optString("pic"))
            val pubDate = data.optLong("pubdate", 0L)
            val duration = data.optInt("duration", 0)
            val tname = data.optString("tname").trim()
            val stats = buildList {
                stat?.optLong("view", -1)?.takeIf { it >= 0 }?.let { add("播放" to formatCount(it)) }
                stat?.optLong("like", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                stat?.optLong("coin", -1)?.takeIf { it >= 0 }?.let { add("投币" to formatCount(it)) }
                stat?.optLong("favorite", -1)?.takeIf { it >= 0 }?.let { add("收藏" to formatCount(it)) }
                stat?.optLong("danmaku", -1)?.takeIf { it >= 0 }?.let { add("弹幕" to formatCount(it)) }
                if (duration > 0) add("时长" to formatDurationSec(duration))
            }
            return ParsedExternalContent(
                originalUrl = originalUrl,
                resolvedUrl = finalUrl,
                platformId = Platform.BILIBILI.id,
                platformName = Platform.BILIBILI.displayName,
                title = title,
                body = desc.ifBlank { "B站视频，点击下方按钮可在内置浏览器中观看。" },
                summary = desc.take(140),
                authorName = owner?.optString("name").orEmpty(),
                authorAvatar = normalizeMediaUrl(owner?.optString("face")),
                publishTime = formatEpochSeconds(pubDate),
                coverUrl = pic,
                images = listOfNotNull(pic),
                stats = stats,
                tags = buildList {
                    if (tname.isNotBlank()) add(tname)
                },
                imageReferer = Platform.BILIBILI.referer
            )
        }
        // 没有 SSR 状态时，只用干净的 meta 信息，不抓整页 DOM 文本
        val metaTitle = cleanBiliTitle(firstNonBlank(extractMeta(html, "og:title"), extractHtmlTitle(html)).orEmpty())
        val metaDesc = cleanText(firstNonBlank(
            extractMeta(html, "og:description"),
            extractMeta(html, "description")
        ).orEmpty())
        val metaCover = normalizeMediaUrl(extractMeta(html, "og:image"), baseUrl = finalUrl)
        if (metaTitle.isBlank()) return null
        return ParsedExternalContent(
            originalUrl = originalUrl,
            resolvedUrl = finalUrl,
            platformId = Platform.BILIBILI.id,
            platformName = Platform.BILIBILI.displayName,
            title = metaTitle,
            body = metaDesc.ifBlank { "B站视频，点击下方按钮可在内置浏览器中观看。" },
            summary = metaDesc.take(140),
            coverUrl = metaCover,
            images = listOfNotNull(metaCover),
            imageReferer = Platform.BILIBILI.referer
        )
    }

    internal fun cleanBiliTitle(raw: String): String = cleanText(raw)
        .replace(Regex("""[\s_—－-]*(哔哩哔哩_bilibili|bilibili|哔哩哔哩)\s*$""", RegexOption.IGNORE_CASE), "")
        .trim()

    internal fun cleanPageTitle(raw: String): String = cleanText(raw)
        .replace(Regex("""[\s_—－|·-]*(哔哩哔哩_bilibili|bilibili|哔哩哔哩|酷安|知乎|微博|今日头条)\s*$""", RegexOption.IGNORE_CASE), "")
        .trim()

    /** 从 HTML 中按大括号配对提取某个赋值语句后的 JSON 对象（如 window.__INITIAL_STATE__={...}）。 */
    internal fun extractJsonObjectAfter(html: String, marker: String): JSONObject? {
        val start = html.indexOf(marker)
        if (start < 0) return null
        val braceStart = html.indexOf('{', start + marker.length)
        if (braceStart < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in braceStart until html.length) {
            val c = html[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        return runCatching { JSONObject(html.substring(braceStart, i + 1)) }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    private fun parseCoolApk(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = Platform.COOLAPK.referer) ?: return null
        val (finalUrl, html) = fetched
        val jsonLd = extractJsonLdObject(html)
        val rawTitle = firstNonBlank(
            jsonLd?.optString("headline"),
            extractMeta(html, "og:title"),
            extractHtmlTitle(html)
        ).orEmpty().removeSuffix(" - 酷安").trim()

        val author = firstNonBlank(
            jsonLd?.optJSONObject("author")?.optString("name"),
            Regex("""class="[^"]*username[^"]*"[^>]*>(.*?)<""", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.getOrNull(1)?.let { stripHtmlToText(it) },
            extractMeta(html, "author")
        ).orEmpty()

        val publishTime = firstNonBlank(
            jsonLd?.optString("datePublished"),
            Regex("""(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}(?::\d{2})?)""").find(html)?.groupValues?.getOrNull(1)
        ).orEmpty()

        val bodyFromMessage = Regex(
            """<div[^>]+class="[^"]*(?:feed-message|article-content|message)[^"]*"[^>]*>(.*?)</div>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(html)?.groupValues?.getOrNull(1)?.let { stripHtmlToText(it) }.orEmpty()

        val body = firstNonBlank(
            bodyFromMessage.takeIf { it.length > 12 },
            jsonLd?.optString("articleBody"),
            extractMeta(html, "og:description"),
            extractMeta(html, "description"),
            extractArticleSectionText(html)
        ).orEmpty()

        val cover = normalizeMediaUrl(extractMeta(html, "og:image"))
        val images = buildList {
            cover?.let { add(it) }
            addAll(
                extractImageUrlsFromHtml(html, finalUrl)
                    .filter { it.contains("image.coolapk.com") && !it.contains("avatar") && !it.contains("logo") }
                    .take(9)
            )
        }.distinct()

        return ParsedExternalContent(
            originalUrl = originalUrl,
            resolvedUrl = finalUrl,
            platformId = Platform.COOLAPK.id,
            platformName = Platform.COOLAPK.displayName,
            title = cleanText(rawTitle.ifBlank { body.take(40) }),
            body = body,
            summary = body.take(140),
            authorName = cleanText(author),
            publishTime = formatIsoOrRawTime(publishTime),
            coverUrl = images.firstOrNull(),
            images = images,
            imageReferer = Platform.COOLAPK.referer
        )
    }

    private fun parseDouyin(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val videoId = Regex("""/(?:video|note|slides)/(\d+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("""modal_id=(\d+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)
        val shareUrl = if (!videoId.isNullOrBlank()) {
            "https://www.iesdouyin.com/share/video/$videoId/"
        } else {
            resolvedUrl
        }
        val fetched = fetchText(shareUrl, userAgent = MOBILE_UA, referer = Platform.DOUYIN.referer) ?: return null
        val (finalUrl, html) = fetched

        // 解析 window._ROUTER_DATA JSON
        val routerDataRaw = Regex("""window\._ROUTER_DATA\s*=\s*(\{.*?\})\s*</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1)
        if (!routerDataRaw.isNullOrBlank()) {
            val item = runCatching {
                val root = JSONObject(routerDataRaw)
                val loaderData = root.optJSONObject("loaderData") ?: return@runCatching null
                var foundItem: JSONObject? = null
                val keys = loaderData.keys()
                while (keys.hasNext()) {
                    val pageObj = loaderData.optJSONObject(keys.next()) ?: continue
                    val videoInfo = pageObj.optJSONObject("videoInfoRes") ?: continue
                    val list = videoInfo.optJSONArray("item_list")
                    if (list != null && list.length() > 0) {
                        foundItem = list.optJSONObject(0)
                        break
                    }
                }
                foundItem
            }.getOrNull()

            if (item != null) {
                val desc = item.optString("desc").trim()
                val author = item.optJSONObject("author")
                val statsObj = item.optJSONObject("statistics")
                val createTime = item.optLong("create_time", 0L)
                val avatar = normalizeMediaUrl(
                    author?.optJSONObject("avatar_thumb")?.optJSONArray("url_list")?.optString(0)
                )
                val cover = normalizeMediaUrl(
                    item.optJSONObject("video")?.optJSONObject("cover")?.optJSONArray("url_list")?.optString(0)
                )
                val images = mutableListOf<String>()
                val imagesArray = item.optJSONArray("images")
                if (imagesArray != null) {
                    for (i in 0 until imagesArray.length()) {
                        val imgObj = imagesArray.optJSONObject(i)
                        normalizeMediaUrl(imgObj?.optJSONArray("url_list")?.optString(0))?.let { images.add(it) }
                    }
                }
                if (images.isEmpty() && cover != null) images.add(cover)

                val stats = buildList {
                    statsObj?.optLong("digg_count", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                    statsObj?.optLong("comment_count", -1)?.takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                    statsObj?.optLong("collect_count", -1)?.takeIf { it >= 0 }?.let { add("收藏" to formatCount(it)) }
                    statsObj?.optLong("share_count", -1)?.takeIf { it >= 0 }?.let { add("分享" to formatCount(it)) }
                }

                val authorName = author?.optString("nickname").orEmpty()
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = finalUrl,
                    platformId = Platform.DOUYIN.id,
                    platformName = Platform.DOUYIN.displayName,
                    title = desc.lineSequence().firstOrNull()?.take(80).orEmpty()
                        .ifBlank { "${authorName} 的抖音作品".trim() },
                    body = desc,
                    summary = desc.take(140),
                    authorName = authorName,
                    authorAvatar = avatar,
                    publishTime = formatEpochSeconds(createTime),
                    coverUrl = cover ?: images.firstOrNull(),
                    images = images.distinct(),
                    stats = stats,
                    imageReferer = Platform.DOUYIN.referer
                )
            }
        }
        return parseGenericHtmlFromRaw(originalUrl, finalUrl, html, Platform.DOUYIN)
    }

    private fun parseKuaishou(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = Platform.KUAISHOU.referer) ?: return null
        val (finalUrl, html) = fetched

        val pageDataMatch = Regex("""window\.pageData\s*=\s*(\{.*?\})\s*;?\s*</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""window\.INIT_STATE\s*=\s*(\{.*?\})\s*;?\s*</script>""", RegexOption.DOT_MATCHES_ALL)
                .find(html)?.groupValues?.getOrNull(1)

        if (!pageDataMatch.isNullOrBlank()) {
            val parsed = runCatching {
                val root = JSONObject(pageDataMatch)
                val video = root.optJSONObject("video") ?: findNestedObjectWithKey(root, "caption")
                val caption = video?.optString("caption").orEmpty().ifBlank { video?.optString("title").orEmpty() }
                val poster = normalizeMediaUrl(video?.optString("poster") ?: video?.optString("coverUrl"))
                val user = root.optJSONObject("user") ?: findNestedObjectWithKey(root, "userName")
                val authorName = firstNonBlank(
                    user?.optString("name"),
                    user?.optString("userName"),
                    video?.optString("userName")
                ).orEmpty()
                val avatar = normalizeMediaUrl(user?.optString("avatar") ?: user?.optString("headUrl"))
                val ts = video?.optLong("timestamp", 0L) ?: 0L
                val publishTime = if (ts > 1_000_000_000_000L) formatEpochMillis(ts) else formatEpochSeconds(ts)
                val stats = buildList {
                    video?.optLong("likeCount", -1)?.takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                    video?.optLong("commentCount", -1)?.takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                    video?.optLong("viewCount", -1)?.takeIf { it >= 0 }?.let { add("播放" to formatCount(it)) }
                }
                if (caption.isNotBlank() || authorName.isNotBlank()) {
                    ParsedExternalContent(
                        originalUrl = originalUrl,
                        resolvedUrl = finalUrl,
                        platformId = Platform.KUAISHOU.id,
                        platformName = Platform.KUAISHOU.displayName,
                        title = caption.lineSequence().firstOrNull()?.take(80).orEmpty()
                            .ifBlank { "${authorName} 的快手作品".trim() },
                        body = caption,
                        summary = caption.take(140),
                        authorName = authorName,
                        authorAvatar = avatar,
                        publishTime = publishTime,
                        coverUrl = poster,
                        images = listOfNotNull(poster),
                        stats = stats,
                        imageReferer = Platform.KUAISHOU.referer
                    )
                } else null
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return parseGenericHtmlFromRaw(originalUrl, finalUrl, html, Platform.KUAISHOU)
    }

    private fun parseXiaohongshu(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = DESKTOP_UA, referer = Platform.XIAOHONGSHU.referer)
            ?: fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = Platform.XIAOHONGSHU.referer)
            ?: return null
        val (finalUrl, html) = fetched

        val stateRaw = Regex(
            """window\.__INITIAL_STATE__\s*=\s*(\{.*?\})\s*</script>""",
            RegexOption.DOT_MATCHES_ALL
        ).find(html)?.groupValues?.getOrNull(1)

        if (!stateRaw.isNullOrBlank()) {
            val sanitized = stateRaw.replace(":undefined", ":null").replace(",undefined", ",null")
            val parsed = runCatching {
                val root = JSONObject(sanitized)
                val noteObj = root.optJSONObject("note")
                val detailMap = noteObj?.optJSONObject("noteDetailMap")
                var note: JSONObject? = null
                if (detailMap != null) {
                    val keys = detailMap.keys()
                    while (keys.hasNext()) {
                        val entry = detailMap.optJSONObject(keys.next())
                        val candidate = entry?.optJSONObject("note")
                        if (candidate != null && (candidate.optString("title").isNotBlank() || candidate.optString("desc").isNotBlank())) {
                            note = candidate
                            break
                        }
                    }
                }
                if (note == null) {
                    note = root.optJSONObject("noteData")?.optJSONObject("data")?.optJSONObject("noteData")
                }
                note?.let { n ->
                    val title = n.optString("title").trim()
                    val desc = n.optString("desc").trim()
                    val user = n.optJSONObject("user")
                    val authorName = user?.optString("nickname").orEmpty()
                    val avatar = normalizeMediaUrl(user?.optString("avatar"))
                    val timeMs = n.optLong("time", 0L)
                    val ipLoc = n.optString("ipLocation").trim()
                    val images = mutableListOf<String>()
                    val imgArr = n.optJSONArray("imageList")
                    if (imgArr != null) {
                        for (i in 0 until imgArr.length()) {
                            val obj = imgArr.optJSONObject(i)
                            val url = firstNonBlank(
                                obj?.optString("urlDefault"),
                                obj?.optString("urlPre"),
                                obj?.optString("url")
                            )
                            normalizeMediaUrl(url)?.let { images.add(it) }
                        }
                    }
                    val interact = n.optJSONObject("interactInfo")
                    val stats = buildList {
                        interact?.optString("likedCount")?.takeIf { it.isNotBlank() }?.let { add("点赞" to it) }
                        interact?.optString("collectedCount")?.takeIf { it.isNotBlank() }?.let { add("收藏" to it) }
                        interact?.optString("commentCount")?.takeIf { it.isNotBlank() }?.let { add("评论" to it) }
                    }
                    val tags = mutableListOf<String>()
                    val tagArr = n.optJSONArray("tagList")
                    if (tagArr != null) {
                        for (i in 0 until tagArr.length()) {
                            tagArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { tags.add(it) }
                        }
                    }
                    ParsedExternalContent(
                        originalUrl = originalUrl,
                        resolvedUrl = finalUrl,
                        platformId = Platform.XIAOHONGSHU.id,
                        platformName = Platform.XIAOHONGSHU.displayName,
                        title = title.ifBlank { desc.lineSequence().firstOrNull()?.take(60).orEmpty().ifBlank { "小红书笔记" } },
                        body = desc,
                        summary = desc.take(140),
                        authorName = authorName,
                        authorAvatar = avatar,
                        publishTime = if (timeMs > 0L) formatEpochMillis(timeMs) else "",
                        locationLabel = ipLoc,
                        coverUrl = images.firstOrNull(),
                        images = images.distinct(),
                        stats = stats,
                        tags = tags.take(6),
                        imageReferer = Platform.XIAOHONGSHU.referer
                    )
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return parseGenericHtmlFromRaw(originalUrl, finalUrl, html, Platform.XIAOHONGSHU)
    }

    private fun parseZhihu(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val articleMatch = Regex("""zhuanlan\.zhihu\.com/p/(\d+)""").find(resolvedUrl)
        if (articleMatch != null) {
            val articleId = articleMatch.groupValues[1]
            val json = fetchJson(
                "https://zhuanlan.zhihu.com/api/articles/$articleId",
                referer = "https://zhuanlan.zhihu.com/"
            )
            if (json != null && json.optString("title").isNotBlank()) {
                val title = json.optString("title").trim()
                val contentHtml = json.optString("content")
                val body = stripHtmlToText(contentHtml)
                val author = json.optJSONObject("author")
                val cover = normalizeMediaUrl(json.optString("image_url"))
                val images = buildList {
                    cover?.let { add(it) }
                    addAll(extractImageUrlsFromHtml(contentHtml, "https://zhuanlan.zhihu.com").take(10))
                }.distinct()
                val stats = buildList {
                    json.optLong("voteup_count", -1).takeIf { it >= 0 }?.let { add("赞同" to formatCount(it)) }
                    json.optLong("comment_count", -1).takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                }
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = resolvedUrl,
                    platformId = Platform.ZHIHU.id,
                    platformName = "知乎专栏",
                    title = cleanText(title),
                    body = body,
                    summary = body.take(150),
                    authorName = author?.optString("name").orEmpty(),
                    authorAvatar = normalizeMediaUrl(author?.optString("avatar_url")),
                    publishTime = formatEpochSeconds(json.optLong("created", 0L)),
                    coverUrl = cover ?: images.firstOrNull(),
                    images = images,
                    stats = stats,
                    imageReferer = Platform.ZHIHU.referer
                )
            }
        }

        val answerMatch = Regex("""/answer/(\d+)""").find(resolvedUrl)
        val fetched = fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = Platform.ZHIHU.referer)
        if (fetched != null) {
            val (finalUrl, html) = fetched
            val initialJsonRaw = Regex(
                """<script[^>]+id="js-initialData"[^>]*>(.*?)</script>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(html)?.groupValues?.getOrNull(1)
            if (!initialJsonRaw.isNullOrBlank()) {
                val parsed = runCatching {
                    val root = JSONObject(initialJsonRaw)
                    val entities = root.optJSONObject("initialState")?.optJSONObject("entities")
                    val answerId = answerMatch?.groupValues?.getOrNull(1)
                    val answers = entities?.optJSONObject("answers")
                    val answerObj = if (!answerId.isNullOrBlank()) {
                        answers?.optJSONObject(answerId)
                    } else {
                        answers?.keys()?.takeIf { it.hasNext() }?.let { answers.optJSONObject(it.next()) }
                    }
                    val articles = entities?.optJSONObject("articles")
                    val articleObj = articles?.keys()?.takeIf { it.hasNext() }?.let { articles.optJSONObject(it.next()) }
                    val questions = entities?.optJSONObject("questions")
                    val questionObj = questions?.keys()?.takeIf { it.hasNext() }?.let { questions.optJSONObject(it.next()) }

                    when {
                        articleObj != null -> {
                            val contentHtml = articleObj.optString("content")
                            val body = stripHtmlToText(contentHtml)
                            val author = articleObj.optJSONObject("author")
                            val cover = normalizeMediaUrl(articleObj.optString("imageUrl"))
                            val images = (listOfNotNull(cover) + extractImageUrlsFromHtml(contentHtml, finalUrl).take(10)).distinct()
                            ParsedExternalContent(
                                originalUrl = originalUrl,
                                resolvedUrl = finalUrl,
                                platformId = Platform.ZHIHU.id,
                                platformName = "知乎专栏",
                                title = cleanText(articleObj.optString("title")),
                                body = body,
                                summary = body.take(150),
                                authorName = author?.optString("name").orEmpty(),
                                authorAvatar = normalizeMediaUrl(author?.optString("avatarUrl")),
                                publishTime = formatEpochSeconds(articleObj.optLong("created", 0L)),
                                coverUrl = images.firstOrNull(),
                                images = images,
                                stats = buildList {
                                    articleObj.optLong("voteupCount", -1).takeIf { it >= 0 }?.let { add("赞同" to formatCount(it)) }
                                    articleObj.optLong("commentCount", -1).takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                                },
                                imageReferer = Platform.ZHIHU.referer
                            )
                        }
                        answerObj != null -> {
                            val qTitle = answerObj.optJSONObject("question")?.optString("title")
                                ?: questionObj?.optString("title").orEmpty()
                            val contentHtml = answerObj.optString("content")
                            val body = stripHtmlToText(contentHtml)
                            val author = answerObj.optJSONObject("author")
                            val images = extractImageUrlsFromHtml(contentHtml, finalUrl).take(10).distinct()
                            ParsedExternalContent(
                                originalUrl = originalUrl,
                                resolvedUrl = finalUrl,
                                platformId = Platform.ZHIHU.id,
                                platformName = "知乎回答",
                                title = cleanText(qTitle.ifBlank { "知乎回答" }),
                                body = body,
                                summary = body.take(150),
                                authorName = author?.optString("name").orEmpty(),
                                authorAvatar = normalizeMediaUrl(author?.optString("avatarUrl")),
                                publishTime = formatEpochSeconds(answerObj.optLong("createdTime", 0L)),
                                coverUrl = images.firstOrNull(),
                                images = images,
                                stats = buildList {
                                    answerObj.optLong("voteupCount", -1).takeIf { it >= 0 }?.let { add("赞同" to formatCount(it)) }
                                    answerObj.optLong("commentCount", -1).takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                                },
                                imageReferer = Platform.ZHIHU.referer
                            )
                        }
                        questionObj != null -> {
                            val detail = stripHtmlToText(questionObj.optString("detail"))
                            ParsedExternalContent(
                                originalUrl = originalUrl,
                                resolvedUrl = finalUrl,
                                platformId = Platform.ZHIHU.id,
                                platformName = "知乎问答",
                                title = cleanText(questionObj.optString("title")),
                                body = detail.ifBlank { "知乎问题详情" },
                                summary = detail.take(150),
                                publishTime = formatEpochSeconds(questionObj.optLong("created", 0L)),
                                stats = buildList {
                                    questionObj.optLong("answerCount", -1).takeIf { it >= 0 }?.let { add("回答" to formatCount(it)) }
                                    questionObj.optLong("followerCount", -1).takeIf { it >= 0 }?.let { add("关注" to formatCount(it)) }
                                },
                                imageReferer = Platform.ZHIHU.referer
                            )
                        }
                        else -> null
                    }
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return parseGenericHtmlFromRaw(originalUrl, finalUrl, html, Platform.ZHIHU)
        }
        return null
    }

    private fun parseWeibo(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val statusId = Regex("""/(?:detail|status)/([A-Za-z0-9]+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)
            ?: Regex("""weibo\.com/\d+/([A-Za-z0-9]+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)
        if (!statusId.isNullOrBlank()) {
            val json = fetchJson(
                "https://m.weibo.cn/statuses/show?id=$statusId",
                referer = "https://m.weibo.cn/"
            )
            val data = json?.optJSONObject("data")
            if (data != null) {
                val body = stripHtmlToText(data.optString("text"))
                val user = data.optJSONObject("user")
                val pics = mutableListOf<String>()
                val picArr = data.optJSONArray("pics")
                if (picArr != null) {
                    for (i in 0 until picArr.length()) {
                        val p = picArr.optJSONObject(i)
                        val large = p?.optJSONObject("large")?.optString("url") ?: p?.optString("url")
                        normalizeMediaUrl(large)?.let { pics.add(it) }
                    }
                }
                val authorName = user?.optString("screen_name").orEmpty()
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = resolvedUrl,
                    platformId = Platform.WEIBO.id,
                    platformName = Platform.WEIBO.displayName,
                    title = "${authorName.ifBlank { "微博" }} 的微博",
                    body = body,
                    summary = body.take(140),
                    authorName = authorName,
                    authorAvatar = normalizeMediaUrl(user?.optString("profile_image_url")),
                    publishTime = data.optString("created_at").trim(),
                    locationLabel = data.optString("region_name").trim(),
                    coverUrl = pics.firstOrNull(),
                    images = pics.distinct(),
                    stats = buildList {
                        data.optLong("attitudes_count", -1).takeIf { it >= 0 }?.let { add("点赞" to formatCount(it)) }
                        data.optLong("comments_count", -1).takeIf { it >= 0 }?.let { add("评论" to formatCount(it)) }
                        data.optLong("reposts_count", -1).takeIf { it >= 0 }?.let { add("转发" to formatCount(it)) }
                    },
                    imageReferer = Platform.WEIBO.referer
                )
            }
        }
        return null
    }

    private fun parseToutiao(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = Platform.TOUTIAO.referer) ?: return null
        return parseGenericHtmlFromRaw(originalUrl, fetched.first, fetched.second, Platform.TOUTIAO)
    }

    private fun parseGitHub(originalUrl: String, resolvedUrl: String): ParsedExternalContent? {
        val uri = runCatching { Uri.parse(resolvedUrl) }.getOrNull() ?: return null
        val segments = uri.pathSegments.orEmpty().filter { it.isNotBlank() }
        if (segments.size == 2) {
            val owner = segments[0]
            val repo = segments[1].removeSuffix(".git")
            val json = fetchJson("https://api.github.com/repos/$owner/$repo", referer = "https://github.com/")
            if (json != null && json.optString("full_name").isNotBlank()) {
                val fullName = json.optString("full_name")
                val desc = json.optString("description").trim()
                val ownerObj = json.optJSONObject("owner")
                val language = json.optString("language").trim()
                val topicsArr = json.optJSONArray("topics")
                val tags = buildList {
                    if (language.isNotBlank()) add(language)
                    if (topicsArr != null) {
                        for (i in 0 until minOf(topicsArr.length(), 5)) {
                            topicsArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                return ParsedExternalContent(
                    originalUrl = originalUrl,
                    resolvedUrl = resolvedUrl,
                    platformId = Platform.GITHUB.id,
                    platformName = Platform.GITHUB.displayName,
                    title = fullName,
                    body = desc.ifBlank { "GitHub 开源仓库 $fullName" },
                    summary = desc.take(150),
                    authorName = ownerObj?.optString("login").orEmpty(),
                    authorAvatar = normalizeMediaUrl(ownerObj?.optString("avatar_url")),
                    publishTime = formatIsoOrRawTime(json.optString("updated_at")),
                    coverUrl = normalizeMediaUrl(ownerObj?.optString("avatar_url")),
                    stats = buildList {
                        add("Stars" to formatCount(json.optLong("stargazers_count", 0)))
                        add("Forks" to formatCount(json.optLong("forks_count", 0)))
                        add("Issues" to formatCount(json.optLong("open_issues_count", 0)))
                    },
                    tags = tags,
                    imageReferer = "https://github.com/"
                )
            }
        }
        return null
    }

    private fun parseGenericHtml(
        originalUrl: String,
        resolvedUrl: String,
        platform: Platform
    ): ParsedExternalContent? {
        val fetched = fetchText(resolvedUrl, userAgent = MOBILE_UA, referer = platform.referer) ?: return null
        return parseGenericHtmlFromRaw(originalUrl, fetched.first, fetched.second, platform)
    }

    private fun parseGenericHtmlFromRaw(
        originalUrl: String,
        finalUrl: String,
        html: String,
        platform: Platform
    ): ParsedExternalContent? {
        val jsonLd = extractJsonLdObject(html)
        val title = firstNonBlank(
            jsonLd?.optString("headline"),
            extractMeta(html, "og:title"),
            extractMeta(html, "twitter:title"),
            extractHtmlTitle(html)
        )?.let { cleanPageTitle(it) }.orEmpty()
        if (title.isBlank() || isNoiseLine(title)) return null

        val articleText = extractArticleSectionText(html)
        val desc = firstNonBlank(
            jsonLd?.optString("articleBody"),
            articleText.takeIf { it.length >= 40 },
            extractMeta(html, "og:description"),
            extractMeta(html, "description"),
            articleText
        ).orEmpty()

        if (title.isBlank() && desc.isBlank()) return null

        val author = firstNonBlank(
            jsonLd?.optJSONObject("author")?.optString("name"),
            extractMeta(html, "author"),
            extractMeta(html, "article:author")
        ).orEmpty()

        val publishTime = firstNonBlank(
            jsonLd?.optString("datePublished"),
            extractMeta(html, "article:published_time"),
            extractMeta(html, "og:release_date"),
            extractMeta(html, "pubdate")
        ).orEmpty()

        val cover = normalizeMediaUrl(
            firstNonBlank(extractMeta(html, "og:image"), extractMeta(html, "twitter:image")),
            baseUrl = finalUrl
        )
        val images = buildList {
            cover?.let { add(it) }
            addAll(extractImageUrlsFromHtml(html, finalUrl).filter { it != cover }.take(6))
        }.distinct()

        return ParsedExternalContent(
            originalUrl = originalUrl,
            resolvedUrl = finalUrl,
            platformId = platform.id,
            platformName = platform.displayName,
            title = title.ifBlank { finalUrl },
            body = desc,
            summary = desc.take(150),
            authorName = cleanText(author),
            publishTime = formatIsoOrRawTime(publishTime),
            coverUrl = cover ?: images.firstOrNull(),
            images = images,
            imageReferer = platform.referer.takeIf { it.isNotBlank() }
        )
    }

    private fun fetchJson(url: String, referer: String = ""): JSONObject? {
        val text = fetchText(url, userAgent = DESKTOP_UA, referer = referer)?.second ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun fetchBiliJson(url: String): JSONObject? {
        // 先访问主站获取 buvid3 / b_nut Cookie，降低 API -412 风控概率
        runCatching {
            val warmup = Request.Builder()
                .url("https://www.bilibili.com/")
                .header("User-Agent", DESKTOP_UA)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()
            cookieClient.newCall(warmup).execute().use { it.code }
        }
        val text = fetchText(
            url,
            userAgent = DESKTOP_UA,
            referer = Platform.BILIBILI.referer,
            httpClient = cookieClient
        )?.second ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun fetchText(
        url: String,
        userAgent: String = MOBILE_UA,
        referer: String = "",
        httpClient: okhttp3.OkHttpClient = client
    ): Pair<String, String>? {
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        if (!isSafePublicHost(httpUrl.host)) return null
        val builder = Request.Builder()
            .url(httpUrl)
            .header("User-Agent", userAgent)
            .header("Accept", "text/html,application/json,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
        if (referer.isNotBlank()) {
            builder.header("Referer", referer)
        }
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val finalUrl = resp.request.url
                if (!isSafePublicHost(finalUrl.host)) return@use null
                val body = resp.body ?: return@use null
                val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                val bytes = readBounded(body.byteStream(), MAX_RESPONSE_BYTES)
                finalUrl.toString() to bytes.toString(charset)
            }
        }.getOrNull()
    }

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun extractMeta(html: String, key: String): String? {
        val escaped = Regex.escape(key)
        val p1 = Regex(
            """<meta[^>]+(?:property|name)\s*=\s*["']$escaped["'][^>]+content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val p2 = Regex(
            """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$escaped["']""",
            RegexOption.IGNORE_CASE
        )
        val raw = p1.find(html)?.groupValues?.getOrNull(1)
            ?: p2.find(html)?.groupValues?.getOrNull(1)
            ?: return null
        return unescapeEntities(raw).trim().takeIf { it.isNotBlank() }
    }

    private fun extractHtmlTitle(html: String): String? {
        val raw = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1) ?: return null
        return cleanText(raw).takeIf { it.isNotBlank() }
    }

    private fun extractJsonLdObject(html: String): JSONObject? {
        val matches = Regex(
            """<script[^>]+type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html)
        for (m in matches) {
            val raw = m.groupValues[1].trim()
            val obj = runCatching {
                if (raw.startsWith("[")) JSONArray(raw).optJSONObject(0) else JSONObject(raw)
            }.getOrNull()
            if (obj != null && (obj.has("headline") || obj.has("articleBody"))) return obj
        }
        return null
    }

    private val PAGE_NOISE_LINE = Regex(
        """(?i)^(下载\s*app|在\s*app.*|打开\s*app.*|立即打开|相关推荐|查看更多|.*(?:wplayer|embedded\s*player).*|登录.*|注册.*|扫码.*|客户端.*|点击.*打开.*|前往.*下载.*)$"""
    )

    internal fun isNoiseLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 12) return true
        if (PAGE_NOISE_LINE.matches(trimmed)) return true
        if (Regex("""^[\d.,:：+\s万千]+$""").matches(trimmed)) return true
        return false
    }

    private fun cleanArticleLines(text: String): String = text
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() && !isNoiseLine(it) }
        .joinToString("\n\n")
        .trim()

    internal fun extractArticleSectionText(html: String): String {
        val withoutChrome = html
            .replace(Regex("""(?is)<(script|style|noscript|nav|header|footer|aside)[^>]*>.*?</\1>"""), "")
        val articleMatch = Regex(
            """<article[^>]*>(.*?)</article>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(withoutChrome)?.groupValues?.getOrNull(1)
        if (!articleMatch.isNullOrBlank()) {
            val cleaned = cleanArticleLines(stripHtmlToText(articleMatch))
            if (cleaned.length > 30) return cleaned
        }
        val paragraphs = Regex(
            """<p[^>]*>(.*?)</p>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(withoutChrome)
            .map { cleanArticleLines(stripHtmlToText(it.groupValues[1])) }
            .filter { it.length >= 12 && !isNoiseLine(it) }
            .take(30)
            .toList()
        return paragraphs.joinToString("\n\n")
    }

    private fun extractImageUrlsFromHtml(html: String, baseUrl: String): List<String> {
        val base = baseUrl.toHttpUrlOrNull()
        val regex = Regex("""<img[^>]+(?:data-original|data-actualsrc|data-src|src)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val result = LinkedHashSet<String>()
        regex.findAll(html).forEach { m ->
            val candidate = normalizeMediaUrl(m.groupValues[1], baseUrl = base?.toString())
            if (candidate != null &&
                !candidate.endsWith(".svg", ignoreCase = true) &&
                !candidate.contains("emoji", ignoreCase = true) &&
                !candidate.contains("icon", ignoreCase = true)
            ) {
                result.add(candidate)
            }
        }
        return result.toList()
    }

    private fun findNestedObjectWithKey(obj: JSONObject, targetKey: String, depth: Int = 0): JSONObject? {
        if (depth > 4) return null
        if (obj.has(targetKey)) return obj
        val keys = obj.keys()
        while (keys.hasNext()) {
            val child = obj.optJSONObject(keys.next()) ?: continue
            val found = findNestedObjectWithKey(child, targetKey, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun normalizeMediaUrl(raw: String?, baseUrl: String? = null): String? {
        val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (cleaned.startsWith("data:", ignoreCase = true) || cleaned.startsWith("javascript:", ignoreCase = true)) {
            return null
        }
        return when {
            cleaned.startsWith("https://", ignoreCase = true) -> cleaned
            cleaned.startsWith("http://", ignoreCase = true) -> cleaned.replaceFirst("http://", "https://")
            cleaned.startsWith("//") -> "https:$cleaned"
            baseUrl != null -> baseUrl.toHttpUrlOrNull()?.resolve(cleaned)?.toString()
            else -> null
        }
    }

    private fun stripHtmlToText(html: String): String {
        if (html.isBlank()) return ""
        val withoutScripts = html
            .replace(Regex("""(?is)<(script|style|noscript)[^>]*>.*?</\1>"""), "")
            .replace(Regex("""(?i)<br\s*/?>"""), "\n")
            .replace(Regex("""(?i)</(p|div|li|h[1-6]|blockquote)>"""), "\n")
            .replace(Regex("""<[^>]+>"""), "")
        return unescapeEntities(withoutScripts)
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
            .trim()
    }

    private fun cleanText(raw: String): String =
        unescapeEntities(raw).replace(Regex("""\s+"""), " ").trim()

    private fun unescapeEntities(input: String): String {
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
            text = Regex("""&#(x?[0-9a-fA-F]+);""").replace(text) { m ->
                val tok = m.groupValues[1]
                val cp = if (tok.startsWith("x", ignoreCase = true)) {
                    tok.substring(1).toIntOrNull(16)
                } else {
                    tok.toIntOrNull(10)
                }
                if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
            }
        }
        return text
    }

    private fun formatEpochSeconds(sec: Long): String {
        if (sec <= 0L) return ""
        return formatEpochMillis(sec * 1000L)
    }

    private fun formatEpochMillis(ms: Long): String {
        if (ms <= 0L) return ""
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(ms))
        }.getOrDefault("")
    }

    private fun formatIsoOrRawTime(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return ""
        return cleaned.replace('T', ' ').substringBefore('.').removeSuffix("Z").take(19)
    }

    private fun formatCount(value: Long): String = when {
        value >= 100_000_000L -> String.format(Locale.CHINA, "%.1f亿", value / 100_000_000.0)
        value >= 10_000L -> String.format(Locale.CHINA, "%.1f万", value / 10_000.0)
        else -> value.toString()
    }

    private fun formatDurationSec(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.CHINA, "%02d:%02d", mins, secs)
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }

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
}
