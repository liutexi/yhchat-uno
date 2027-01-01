// ============================================================
// Uno — LatexMarkdown.kt
// 移植自 Canary 的 LaTeX 分段渲染（io.github.huarangmeng:latex-renderer）：
// 按 $$...$$ / $...$ 把内容拆成 Markdown / LatexInline / LatexBlock 段，
// 普通段仍由 mikepenz Markdown 渲染，公式段交给 Latex / LatexAutoWrap。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.Latex
import com.hrm.latex.renderer.LatexAutoWrap
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.hrm.latex.renderer.model.LatexThemeColors
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownState
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.rememberMarkdownState

private sealed interface LatexSegment {
    data class Markdown(val content: String) : LatexSegment
    data class LatexInline(val content: String) : LatexSegment
    data class LatexBlock(val content: String) : LatexSegment
}

private val LATEX_BLOCK = Regex("(?s)(^|\\n)\\$\\$(.+?)\\$\\$(?=\\n|$)")
private val LATEX_INLINE = Regex("(?<!\\\\)\\$(.+?)(?<!\\\\)\\$")

/** Markdown 渲染入口，兼容 LaTeX；无公式时直接走 mikepenz Markdown。 */
@Composable
fun LatexMarkdown(
    content: String,
    colors: MarkdownColors,
    typography: MarkdownTypography,
    imageTransformer: ImageTransformer,
    modifier: Modifier = Modifier,
    markdownState: MarkdownState? = null
) {
    val segments = remember(content) { splitLatexSegments(content) }
    if (segments.size == 1 && segments.first() is LatexSegment.Markdown) {
        val state = markdownState ?: rememberMarkdownState(content)
        Markdown(
            markdownState = state,
            colors = colors,
            typography = typography,
            imageTransformer = imageTransformer,
            modifier = modifier
        )
        return
    }

    val latexConfig = remember(colors.text) {
        LatexConfig(
            fontSize = 16.sp,
            theme = LatexTheme.auto(
                light = LatexThemeColors(color = colors.text),
                dark = LatexThemeColors(color = colors.text)
            )
        )
    }

    if (segments.none { it is LatexSegment.LatexBlock }) {
        InlineLatexContent(
            segments = segments,
            latexConfig = latexConfig,
            colors = colors,
            typography = typography,
            imageTransformer = imageTransformer,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        segments.forEach { segment ->
            when (segment) {
                is LatexSegment.Markdown -> if (segment.content.isNotBlank()) {
                    Markdown(
                        content = segment.content,
                        colors = colors,
                        typography = typography,
                        imageTransformer = imageTransformer,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                is LatexSegment.LatexInline -> LatexInlineText(segment.content, latexConfig)
                is LatexSegment.LatexBlock -> LatexAutoWrap(
                    latex = segment.content,
                    modifier = Modifier.fillMaxWidth(),
                    config = latexConfig
                )
            }
        }
    }
}

@Composable
private fun InlineLatexContent(
    segments: List<LatexSegment>,
    latexConfig: LatexConfig,
    colors: MarkdownColors,
    typography: MarkdownTypography,
    imageTransformer: ImageTransformer,
    modifier: Modifier = Modifier
) {
    val lines = remember(segments) { splitByLine(segments) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lines.forEach { line ->
            if (line.isEmpty()) {
                Spacer(Modifier.height(20.dp))
            } else {
                FlowRow(Modifier.fillMaxWidth()) {
                    line.forEach { segment ->
                        when (segment) {
                            is LatexSegment.Markdown -> if (segment.content.isNotEmpty()) {
                                Markdown(
                                    content = segment.content,
                                    colors = colors,
                                    typography = typography,
                                    imageTransformer = imageTransformer,
                                    modifier = Modifier.wrapContentWidth()
                                )
                            }

                            is LatexSegment.LatexInline -> LatexInlineText(segment.content, latexConfig)
                            is LatexSegment.LatexBlock -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LatexInlineText(latex: String, latexConfig: LatexConfig) {
    val density = LocalDensity.current
    val measurer = rememberLatexMeasurer(latexConfig)
    val dimensions = remember(latex, latexConfig) {
        runCatching { measurer.measure(latex, latexConfig) }.getOrNull()
    }
    if (dimensions == null) {
        Latex(latex = latex, config = latexConfig)
        return
    }
    val id = remember(latex) { "latex_inline_$latex" }
    val annotated = remember(id) { buildAnnotatedString { appendInlineContent(id, "[latex]") } }
    val inlineContent = remember(id, dimensions, latex, latexConfig, density) {
        mapOf(
            id to InlineTextContent(
                Placeholder(
                    width = with(density) { dimensions.widthPx.toDp().toSp() },
                    height = with(density) { dimensions.heightPx.toDp().toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                Latex(latex = latex, config = latexConfig)
            }
        )
    }
    BasicText(text = annotated, inlineContent = inlineContent)
}

private fun splitByLine(segments: List<LatexSegment>): List<List<LatexSegment>> {
    if (segments.isEmpty()) return emptyList()
    val lines = mutableListOf<MutableList<LatexSegment>>()
    var current = mutableListOf<LatexSegment>()
    fun flush() {
        lines += current
        current = mutableListOf()
    }
    segments.forEach { segment ->
        when (segment) {
            is LatexSegment.Markdown -> {
                val parts = segment.content.split('\n')
                parts.forEachIndexed { index, part ->
                    val normalized = part.removeSuffix("  ")
                    if (normalized.isNotEmpty()) current += LatexSegment.Markdown(normalized)
                    if (index != parts.lastIndex) flush()
                }
            }

            is LatexSegment.LatexInline, is LatexSegment.LatexBlock -> current += segment
        }
    }
    lines += current
    return lines
}

private fun splitLatexSegments(content: String): List<LatexSegment> {
    if (!content.contains('$')) return listOf(LatexSegment.Markdown(content))
    val segments = mutableListOf<LatexSegment>()
    var current = 0
    LATEX_BLOCK.findAll(content).forEach { match ->
        val prefixLen = match.groups[1]?.value?.length ?: 0
        val start = match.range.first + prefixLen
        if (start > current) appendInline(content.substring(current, start), segments)
        val latex = match.groups[2]?.value?.trim().orEmpty()
        if (latex.isNotBlank()) segments += LatexSegment.LatexBlock(latex)
        current = match.range.last + 1
    }
    if (current < content.length) appendInline(content.substring(current), segments)
    return segments.ifEmpty { listOf(LatexSegment.Markdown(content)) }
}

private fun appendInline(content: String, segments: MutableList<LatexSegment>) {
    if (content.isEmpty()) return
    if (!content.contains('$')) {
        segments += LatexSegment.Markdown(content)
        return
    }
    var current = 0
    LATEX_INLINE.findAll(content).forEach { match ->
        if (match.range.first > current) {
            segments += LatexSegment.Markdown(content.substring(current, match.range.first))
        }
        val latex = match.groups[1]?.value?.trim().orEmpty()
        segments += if (latex.isNotBlank()) LatexSegment.LatexInline(latex)
        else LatexSegment.Markdown(match.value)
        current = match.range.last + 1
    }
    if (current < content.length) {
        segments += LatexSegment.Markdown(content.substring(current))
    }
}
