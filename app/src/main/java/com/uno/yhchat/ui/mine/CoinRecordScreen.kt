// ============================================================
// Uno — CoinRecordScreen.kt
// 金币增减记录页（MD3e 风格）：汇总卡 + 变动明细列表 + 下拉刷新 + 分页。
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.CoinRecordItem
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.squircleShape

/** 金币增减记录页。@param currentCoin 当前金币余额（来自「我的」页） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoinRecordScreen(
    currentCoin: Double = 0.0,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CoinRecordViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: CoinRecordViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val pullState = rememberPullToRefreshState()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }
    // 滚动到底部自动加载下一页
    LaunchedEffect(listState, state.hasMore, state.isLoadingMore) {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (last >= state.records.size - 3 && state.hasMore && !state.isLoadingMore && !state.isLoading) {
            viewModel.loadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // 顶栏：圆形返回 + 标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, "返回",
                    tint = colors.onSurface, modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "金币记录",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
        }

        // 汇总卡
        Surface(
            color = colors.surfaceContainerLow,
            shape = squircleShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("当前余额", style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(formatCoin(currentCoin), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("记录总数", style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("${state.total}", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = { viewModel.refresh() },
            state = pullState,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state.records.isEmpty() && !state.isLoading && state.error == null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂无金币变动记录", style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant)
                        }
                    }
                }

                items(state.records, key = { it.id }) { record ->
                    CoinRecordRow(record = record)
                }

                if (state.isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }

            // 首次加载指示器
            if (state.isLoading && state.records.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                }
            }

            // 错误态 / 空态重试
            if (state.error != null && state.records.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(state.error.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                        color = colors.error, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .clickable { viewModel.refresh() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Refresh, "重试", tint = colors.primary,
                            modifier = Modifier.size(20.dp))
                    }
                }
            }

            // 下拉刷新指示
            PullToRefreshDefaults.IndicatorBox(
                state = pullState,
                isRefreshing = state.isLoading && state.records.isNotEmpty(),
                modifier = Modifier.align(Alignment.TopCenter),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                containerColor = colors.surfaceContainerHigh
            ) {
                AppLoadingIndicator(modifier = Modifier.size(28.dp), color = colors.primary)
            }
        }
    }
}

@Composable
private fun CoinRecordRow(record: CoinRecordItem) {
    val colors = MaterialTheme.colorScheme
    val increase = record.changeAmount > 0
    val deltaText = (if (increase) "+" else "") + formatCoin(record.changeAmount)
    val deltaColor = if (increase) colors.primary else colors.onSurfaceVariant

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.reason.ifBlank { "金币变动" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = formatTime(record.createTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                if (record.remark.isNotBlank()) {
                    Text(
                        text = record.remark,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = deltaColor
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${formatCoin(record.beforeAmount)} → ${formatCoin(record.afterAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

private fun formatCoin(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.2f", value)

private fun formatTime(seconds: Long): String {
    if (seconds <= 0) return ""
    return try {
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(seconds * 1000))
    } catch (_: Exception) {
        ""
    }
}
