// ============================================================
// Uno — LatexMarkdown.kt
// Markdown 兼容 LaTeX：把 $...$ / $$...$$ / \(...\) / \[...\] 公式
// 预处理为 latex:// 图片链接，由 LatexImageTransformer 用 jlatexmath 渲染，
// 其余图片仍走 CoilImageTransformer。
// ============================================================
package com.uno.yhchat.ui.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import ru.noties.jlatexmath.JLatexMathDrawable

object LatexImageTransformer : ImageTransformer {

    private val BLOCK_PREFIX = "latex://b/"
    private val INLINE_PREFIX = "latex://i/"

    @Composable
    override fun transform(link: String): ImageData {
        val isBlock = link.startsWith(BLOCK_PREFIX)
        val isInline = link.startsWith(INLINE_PREFIX)
        if (!isBlock && !isInline) return CoilImageTransformer.transform(link)

        val encoded = link.removePrefix(if (isBlock) BLOCK_PREFIX else INLINE_PREFIX)
        val latex = remember(encoded) { decode(encoded) }
        val textColor = androidx.compose.material3.LocalContentColor.current
        val density = androidx.compose.ui.platform.LocalDensity.current

        val painter = remember(latex, isBlock, textColor, density) {
            renderLatex(latex, isBlock, textColor.toArgb(), density)
        }
        return ImageData(
            painter = painter,
            contentDescription = latex,
            contentScale = ContentScale.Fit
        )
    }

    private fun decode(encoded: String): String = runCatching {
        String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
    }.getOrDefault(encoded)

    private fun renderLatex(
        latex: String,
        isBlock: Boolean,
        colorArgb: Int,
        density: Density
    ): Painter {
        val sizePx = with(density) { (if (isBlock) 17.sp else 14.sp).toPx() }
        val padPx = with(density) { (if (isBlock) 4.dp else 2.dp).toPx().toInt() }
        val bitmap = runCatching {
            val drawable = JLatexMathDrawable.builder(latex)
                .textSize(sizePx)
                .color(colorArgb)
                .padding(padPx)
                .build()
            val w = drawable.intrinsicWidth.coerceAtLeast(1)
            val h = drawable.intrinsicHeight.coerceAtLeast(1)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                drawable.setBounds(0, 0, w, h)
                drawable.draw(Canvas(bmp))
            }
        }.getOrNull() ?: fallbackBitmap(latex, sizePx, colorArgb)
        return BitmapPainter(bitmap.asImageBitmap())
    }

    private fun fallbackBitmap(latex: String, sizePx: Float, colorArgb: Int): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            color = colorArgb
        }
        val width = paint.measureText(latex).toInt().coerceAtLeast(1) + 8
        val height = (sizePx * 1.4f).toInt().coerceAtLeast(1) + 8
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
            Canvas(bmp).drawText(latex, 4f, height - 6f, paint)
        }
    }

    fun encode(latex: String, isBlock: Boolean): String {
        val prefix = if (isBlock) BLOCK_PREFIX else INLINE_PREFIX
        val safe = Base64.encodeToString(
            latex.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$prefix$safe"
    }
}

private val BLOCK_DOLLAR = Regex("""\$\$([\s\S]+?)\$\$""")
private val BLOCK_BRACKET = Regex("""\\\[([\s\S]+?)\\\]""")
private val INLINE_DOLLAR = Regex("""(?<!\\)\$(?!\$)([^$\n]+?)\$(?!\$)""")
private val INLINE_PAREN = Regex("""(?<!\\)\\\(([^)\n]+?)\\\)""")
private val CODE_FENCE = Regex("""```[\s\S]*?```|`[^`\n]*`""")

/** 把 Markdown 中的 LaTeX 公式转成图片语法，代码块内的内容保持原样。 */
fun preprocessLatex(markdown: String): String {
    if (markdown.isBlank() || !containsLatex(markdown)) return markdown
    return buildString {
        var cursor = 0
        for (match in CODE_FENCE.findAll(markdown)) {
            if (match.range.first > cursor) {
                append(replaceLatex(markdown.substring(cursor, match.range.first)))
            }
            append(match.value)
            cursor = match.range.last + 1
        }
        if (cursor < markdown.length) append(replaceLatex(markdown.substring(cursor)))
    }
}

private fun containsLatex(text: String): Boolean =
    text.indexOf('$') >= 0 || text.indexOf("\\(") >= 0 || text.indexOf("\\[") >= 0

private fun replaceLatex(text: String): String {
    var out = BLOCK_DOLLAR.replace(text) { m ->
        "\n\n![latex](${LatexImageTransformer.encode(m.groupValues[1].trim(), true)})\n\n"
    }
    out = BLOCK_BRACKET.replace(out) { m ->
        "\n\n![latex](${LatexImageTransformer.encode(m.groupValues[1].trim(), true)})\n\n"
    }
    out = INLINE_DOLLAR.replace(out) { m ->
        "![latex](${LatexImageTransformer.encode(m.groupValues[1].trim(), false)})"
    }
    out = INLINE_PAREN.replace(out) { m ->
        "![latex](${LatexImageTransformer.encode(m.groupValues[1].trim(), false)})"
    }
    return out
}
