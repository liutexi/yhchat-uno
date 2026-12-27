// ============================================================
// Uno — BoardPanel.kt
// 群 / 机器人看板（照抄 Murexide 的 BoardPanel）
// 一个群可能有多个机器人各自的看板，用横滑 Tab 切换；
// 内容按 contentType 渲染文本 / Markdown / HTML，最多 240dp 高可滚动。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.uno.yhchat.data.model.BoardItem
import com.uno.yhchat.ui.chat.htmltext.HtmlTextMessage
import com.uno.yhchat.ui.common.LatexImageTransformer
import com.uno.yhchat.ui.common.preprocessLatex
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun BoardPanel(
    boards: List<BoardItem>,
    modifier: Modifier = Modifier,
    onImageClick: ((String) -> Unit)? = null,
    onUriClick: ((String) -> Unit)? = null
) {
    if (boards.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { boards.size })
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxWidth()) {
        if (boards.size > 1) {
            PrimaryScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                edgePadding = 8.dp,
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                boards.forEachIndexed { index, board ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        selectedContentColor = colors.primary,
                        unselectedContentColor = colors.onSurfaceVariant,
                        text = {
                            Text(
                                text = board.botName.ifBlank { "看板" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            userScrollEnabled = false
        ) { page ->
            BoardContent(board = boards[page], onImageClick = onImageClick, onUriClick = onUriClick)
        }
    }
}

@Composable
private fun BoardContent(
    board: BoardItem,
    onImageClick: ((String) -> Unit)?,
    onUriClick: ((String) -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val bodyContentColor = colors.onSurface
    val secondaryContentColor = colors.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.VolumeUp,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.width(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = board.botName.ifBlank { "看板" },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (board.lastUpdateTime > 0) {
                Text(
                    text = formatBoardTime(board.lastUpdateTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryContentColor
                )
            }
        }

        val bodyStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
        val mdTypography = markdownTypography(
                h1 = bodyStyle.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
                h2 = bodyStyle.copy(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold),
                h3 = bodyStyle.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
                h4 = bodyStyle.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
                h5 = bodyStyle,
                h6 = bodyStyle,
                text = bodyStyle,
                paragraph = bodyStyle,
                bullet = bodyStyle,
                ordered = bodyStyle,
                list = bodyStyle,
                quote = bodyStyle.copy(fontStyle = FontStyle.Italic),
                code = bodyStyle.copy(fontFamily = FontFamily.Monospace),
                inlineCode = bodyStyle.copy(fontFamily = FontFamily.Monospace),
                table = bodyStyle.copy(fontSize = 13.sp),
                textLink = androidx.compose.ui.text.TextLinkStyles(
                    style = androidx.compose.ui.text.SpanStyle(
                        color = colors.primary,
                        textDecoration = TextDecoration.Underline
                    )
                )
        )
        val mdColors = markdownColor(
                text = bodyContentColor,
                codeBackground = colors.onSurface.copy(alpha = 0.10f),
                inlineCodeBackground = colors.onSurface.copy(alpha = 0.10f),
                dividerColor = colors.outlineVariant,
                tableBackground = colors.surfaceVariant.copy(alpha = 0.4f)
        )

        SelectionContainer {
            when (board.contentType) {
                BoardItem.CONTENT_TYPE_MARKDOWN -> Markdown(
                    content = preprocessLatex(board.content),
                    colors = mdColors,
                    typography = mdTypography,
                    imageTransformer = LatexImageTransformer
                )

                BoardItem.CONTENT_TYPE_HTML -> HtmlTextMessage(
                    html = board.content,
                    color = bodyContentColor,
                    style = bodyStyle,
                    onUriClick = onUriClick,
                    onImageClick = onImageClick
                )

                else -> Text(
                    text = board.content,
                    style = bodyStyle,
                    color = bodyContentColor
                )
            }
        }
    }
}

private fun formatBoardTime(ts: Long): String {
    val millis = if (ts < 1_000_000_000_000L) ts * 1000 else ts
    return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}
