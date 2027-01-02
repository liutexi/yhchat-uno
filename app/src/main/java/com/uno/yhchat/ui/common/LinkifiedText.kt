// ============================================================
// Uno — LinkifiedText.kt
// 群聊简介 / 个人简介 / 机器人简介等纯文本里的网址自动转可点击链接。
// 用 Compose LinkAnnotation.Url 交给 LocalUriHandler 打开，保留原样式与省略规则。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink

private val BIO_URL_PATTERN = Regex(
    pattern = "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|" +
        "yunhu://[^\\s\"'<>]+|" +
        "www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|" +
        "(?<![\\w@/.-])(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:com|cn|net|org|io|app|dev|me|co|xyz|top|link|site|club|cc|tv|info|edu|gov)(?::\\d+)?(?:/[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]*)?)",
    option = RegexOption.IGNORE_CASE
)

/**
 * 简介文本：自动给网址加下划线与主题色，点击交给系统 / 应用 UriHandler。
 * @param maxLines 与 Material3 Text 一致，默认不限制
 */
@Composable
fun LinkifiedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    linkColor: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            var lastIndex = 0
            BIO_URL_PATTERN.findAll(text).forEach { match ->
                if (match.range.first > lastIndex) {
                    append(text.substring(lastIndex, match.range.first))
                }
                val raw = match.value
                val url = when {
                    raw.startsWith("www.", ignoreCase = true) -> "https://$raw"
                    raw.startsWith("http", ignoreCase = true) || raw.startsWith("yunhu://", ignoreCase = true) -> raw
                    else -> "https://$raw"
                }
                val display = raw.trimEnd('.', ',', ';', '。', '，', '）', ')')
                withLink(
                    LinkAnnotation.Url(
                        url = url.trimEnd('.', ',', ';', '。', '，', '）', ')'),
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                ) {
                    append(display)
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < text.length) append(text.substring(lastIndex))
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        color = color,
        style = style,
        maxLines = maxLines,
        overflow = overflow
    )
}
