// ============================================================
// Uno — OnboardingScreen.kt
// 新人引导（轻昼 GuideActivity 风格）：
// · 6 页 AnimatedContent 水平滑动切换（前进右进左出，后退左进右出）。
// · 右上角 320dp 半透明装饰大图标，随页变化。
// · 底部：左侧返回(60dp) / 右侧下一步或完成(60dp) / 中间 80dp 进度条。
// · 首次登录成功后展示一次，看完由调用方置 onboardingDone。
// ============================================================
package com.uno.yhchat.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val TOTAL_PAGES = 6

/** 每一页：图标 + 标题 + 副标题 */
private data class GuidePage(val icon: ImageVector, val title: String, val subtitle: String)

private val PAGES = listOf(
    GuidePage(Icons.Rounded.Terrain, "欢迎使用 Uno", "克制、流畅、统一的云湖客户端"),
    GuidePage(Icons.Rounded.FormatListBulleted, "会话与置顶", "置顶常用会话，搜索一目了然"),
    GuidePage(Icons.Rounded.ChatBubbleOutline, "消息与引用", "长按引用、编辑、撤回，消息尽在掌握"),
    GuidePage(Icons.Rounded.EmojiEmotions, "表情与表情包", "内置表情、云湖表情包与表情市场"),
    GuidePage(Icons.Rounded.Palette, "外观随心", "深浅主题、气泡风格、动效与玻璃质感可调"),
    GuidePage(Icons.Rounded.Check, "准备就绪", "开始你的 Uno 之旅")
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var page by remember { mutableIntStateOf(1) }
    val colors = MaterialTheme.colorScheme

    val targetProgress = page / TOTAL_PAGES.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 500),
        label = "onboarding-progress"
    )

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            // 右上角半透明装饰大图标
            Icon(
                imageVector = PAGES[page - 1].icon,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 100.dp, y = (-60).dp)
                    .size(320.dp)
                    .alpha(0.08f),
                tint = colors.primary
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // 内容区：水平滑动切页
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    AnimatedContent(
                        targetState = page,
                        transitionSpec = {
                            if (targetState > initialState) {
                                (slideInHorizontally { w -> w } + fadeIn()) togetherWith
                                        (slideOutHorizontally { w -> -w } + fadeOut())
                            } else {
                                (slideInHorizontally { w -> -w } + fadeIn()) togetherWith
                                        (slideOutHorizontally { w -> w } + fadeOut())
                            }.using(SizeTransform(clip = false))
                        },
                        label = "onboarding-page"
                    ) { targetPage ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GuidePageContent(targetPage)
                        }
                    }
                }

                // 底部：返回 / 下一步 / 进度条
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (page != 1) {
                            FilledTonalIconButton(
                                modifier = Modifier.size(60.dp),
                                onClick = { page -= 1 }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "上一页"
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        FilledIconButton(
                            modifier = Modifier.size(60.dp),
                            onClick = {
                                if (page < TOTAL_PAGES) page += 1
                                else onFinish()
                            }
                        ) {
                            Icon(
                                imageVector = if (page != TOTAL_PAGES)
                                    Icons.AutoMirrored.Rounded.ArrowForward
                                else Icons.Rounded.Check,
                                contentDescription = if (page != TOTAL_PAGES) "下一步" else "完成"
                            )
                        }
                    }
                    LinearProgressIndicator(
                        modifier = Modifier.width(80.dp).align(Alignment.Center),
                        progress = { animatedProgress }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidePageContent(page: Int) {
    val item = PAGES[page - 1]
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            modifier = Modifier.size(100.dp),
            tint = colors.primary
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = item.title,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineLarge,
            color = colors.primary,
            textAlign = TextAlign.Center
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp).alpha(0.8f)
        )
    }
}
