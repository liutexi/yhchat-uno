// ============================================================
// Uno — ExpressionText.kt
// 云湖内联表情：[.表情名] 形式的文本片段渲染为 assets/fengtwemoji 里的 SVG。
// 表情正则 + Coil SvgDecoder 渲染。
// 表情包文件名里混有零宽字符（U+200B~U+200D、FE0E/FE0F），映射时统一规范化。
// ============================================================
package com.uno.yhchat.ui.chat

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest

/** 表情代码：[.表情名]，例如 [.笑哭] */
private val EXPRESSION_REGEX = Regex("\\[\\.[^\\]]+\\]")

/** 网址：http/https、www. 与 yunhu://（社区文章 deep link） */
internal val URL_REGEX = Regex(
    pattern = "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|yunhu://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    option = RegexOption.IGNORE_CASE
)

private val ARTICLE_POST_PATH_REGEX = Regex("""yhchat\.com/c/p/(\d+)""", RegexOption.IGNORE_CASE)
private val ARTICLE_SCHEME_REGEX = Regex("""yunhu://post-detail\?id=(\d+)""", RegexOption.IGNORE_CASE)

/** 从文章链接里解析文章 ID：https://www.yhchat.com/c/p/{id} 或 yunhu://post-detail?id={id} */
fun parseArticleId(url: String): Long? {
    val trimmed = url.trim()
    val postPath = ARTICLE_POST_PATH_REGEX.find(trimmed)
    if (postPath != null) return postPath.groupValues[1].toLongOrNull()
    val scheme = ARTICLE_SCHEME_REGEX.find(trimmed)
    if (scheme != null) return scheme.groupValues[1].toLongOrNull()
    return null
}

/** 表情包文件名里混入的零宽 / 变体字符 */
private val ZERO_WIDTH_REGEX = Regex("[\\u200B-\\u200D\\uFEFF\\uFE0E\\uFE0F]")

/** 规范化表情代码或文件名：去掉零宽字符并去首尾空白 */
internal fun normalizeExpression(text: String): String =
    text.replace(ZERO_WIDTH_REGEX, "").trim()

/**
 * 退格：若文本以完整的表情代码 [.xxx] 结尾，则整段删掉；否则删除末尾一个 Unicode 字符。
 * 与 [EXPRESSION_REGEX] 保持一致，避免出现删一半留下 "[.笑" 这种残缺代码。
 */
internal fun backspaceExpression(text: String): String {
    if (text.isEmpty()) return text
    if (text.endsWith("]")) {
        val open = text.lastIndexOf("[.")
        if (open >= 0) {
            val segment = text.substring(open)
            if (EXPRESSION_REGEX.matchEntire(segment) != null) {
                return text.substring(0, open)
            }
        }
    }
    // codePoint 方式删除，避免把 emoji 的代理对删成一半
    val last = text.codePointBefore(text.length)
    return text.substring(0, text.length - Character.charCount(last))
}

/** 表情资源目录 */
private const val EXPRESSION_ASSET_DIR = "fengtwemoji"

/**
 * 读取 assets 里的表情文件名，建立「规范化名称（不含 .svg）-> 真实文件名」映射。
 * 真实文件名带零宽字符，加载时必须用它；匹配时用规范化名称。
 */
@Composable
internal fun rememberExpressionAssets(): Map<String, String> {
    val context = LocalContext.current
    return remember(context) {
        val files: List<String> = runCatching {
            context.assets.list(EXPRESSION_ASSET_DIR)?.toList() ?: emptyList()
        }.getOrDefault(emptyList())
        files.filter { it.endsWith(".svg", ignoreCase = true) }
            .associate { file -> normalizeExpression(file.removeSuffix(".svg")) to file }
    }
}

/** 供表情面板与消息渲染共用的 Coil 请求：从 assets 加载 SVG */
@Composable
internal fun expressionImageRequest(code: String): ImageRequest {
    val context = LocalContext.current
    val assets = rememberExpressionAssets()
    val fileName = assets[normalizeExpression(code)] ?: "$code.svg"
    return remember(context, code, assets) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/$EXPRESSION_ASSET_DIR/${Uri.encode(fileName)}")
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(true)
            .build()
    }
}

/**
 * 把消息文本构建成 AnnotatedString：表情代码替换为内联 SVG，网址变成可点击链接。
 *
 * @param reserveId 可选：末尾追加的时间戳占位 id
 * @param reserveWidthSp 占位宽度（sp）
 * @param onPostClick 点击社区文章链接时的回调（传入文章 ID）；为空则用系统浏览器打开
 * @return annotated 与配套 inlineContent
 */
@Composable
fun rememberMessageAnnotatedString(
    text: String,
    linkColor: Color,
    reserveId: String? = null,
    reserveWidthSp: Float = 0f,
    onPostClick: ((Long) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val assets = rememberExpressionAssets()

    return remember(text, linkColor, reserveId, reserveWidthSp, onPostClick, onOpenLink, assets) {
        val inline = mutableMapOf<String, InlineTextContent>()

        val annotated = buildAnnotatedString {
            var lastIndex = 0
            // 表情与网址共用一次扫描，按出现位置顺序处理
            val matches = buildList {
                EXPRESSION_REGEX.findAll(text).forEach { add(it.range.first to it.value) }
                URL_REGEX.findAll(text).forEach { add(it.range.first to it.value) }
            }.sortedBy { it.first }

            matches.forEach { (start, value) ->
                if (start < lastIndex) return@forEach   // 跳过与已处理区间重叠的匹配
                if (start > lastIndex) append(text.substring(lastIndex, start))

                if (value.startsWith("[.")) {
                    val id = "expr_$start"
                    appendInlineContent(id, value)
                    val fileName = assets[normalizeExpression(value)] ?: "$value.svg"
                    inline[id] = InlineTextContent(
                        Placeholder(
                            width = 20.sp,
                            height = 20.sp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                        )
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(
                                    "file:///android_asset/$EXPRESSION_ASSET_DIR/${
                                        Uri.encode(fileName)
                                    }"
                                )
                                .decoderFactory(SvgDecoder.Factory())
                                .crossfade(true)
                                .build(),
                            contentDescription = value,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val fullUrl = if (value.startsWith("www.", ignoreCase = true)) {
                        "https://$value"
                    } else {
                        value
                    }
                    val linkStyle = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        )
                    )
                    val articleId = parseArticleId(fullUrl)
                    if (articleId != null && onPostClick != null) {
                        // 社区文章链接：在 Uno 内打开文章详情
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = fullUrl,
                                styles = linkStyle,
                                linkInteractionListener = { onPostClick(articleId) }
                            )
                        ) {
                            append(value)
                        }
                    } else if (onOpenLink != null) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = fullUrl,
                                styles = linkStyle,
                                linkInteractionListener = { onOpenLink(fullUrl) }
                            )
                        ) {
                            append(value)
                        }
                    } else {
                        withLink(
                            LinkAnnotation.Url(url = fullUrl, styles = linkStyle)
                        ) {
                            append(value)
                        }
                    }
                }
                lastIndex = start + value.length
            }

            if (lastIndex < text.length) append(text.substring(lastIndex))

            if (reserveId != null) {
                appendInlineContent(reserveId, "\u00A0")
                inline[reserveId] = InlineTextContent(
                    Placeholder(
                        // 除时间文本本身，还要让出时间戳左侧间距与测量误差，
                        // 否则最后一行文字会压到时间戳上
                        width = (reserveWidthSp + 12f).sp,
                        height = 16.sp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                    )
                ) { }
            }
        }

        annotated to inline.toMap()
    }
}
