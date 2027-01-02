// ============================================================
// Uno — AnimationSettingsContent.kt
// 「设置 → 动画」子选项卡：用 Mochi 滚筒选择器与步进器高度自定义
// 全应用动效（预设、转场、缓动、时长、位移、弹簧、按压与触感），
// 并提供实时预览。修改后经 SettingsDataStore 持久化，整棵树实时生效。
// ============================================================
package com.uno.yhchat.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uno.yhchat.data.local.SettingsDataStore
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.MotionConfig
import com.uno.yhchat.ui.common.MotionEasing
import com.uno.yhchat.ui.common.MotionPreset
import com.uno.yhchat.ui.common.MotionTransition
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiStepper
import ui.feice.mochi.picker.MochiWheelPicker
import ui.feice.mochi.picker.MochiWheelPickerDefaults

private val PRESET_ORDER = listOf(
    MotionPreset.OFF, MotionPreset.GENTLE, MotionPreset.STANDARD,
    MotionPreset.LIVELY, MotionPreset.CUSTOM
)
private val TRANSITION_ORDER = MotionTransition.entries
private val EASING_ORDER = MotionEasing.entries

@Composable
internal fun AnimationSettingsContent(
    config: MotionConfig,
    settings: SettingsDataStore,
    scope: CoroutineScope
) {
    val colors = MaterialTheme.colorScheme
    var previewTick by remember { mutableIntStateOf(0) }

    fun update(transform: (MotionConfig) -> MotionConfig) {
        scope.launch { settings.setMotionConfig(transform(config)) }
    }

    // 实时预览：按当前配置播放一次进场 / 退场，并可按压缩放体验 pressScale
    MxGroupHeader("实时预览")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val density = LocalDensity.current
        val px = remember(density, config.distanceDp, config.intensity) {
            with(density) { (config.distanceDp * config.intensity).dp.roundToPx() }
        }
        AnimatedContent(
            targetState = previewTick,
            transitionSpec = {
                Motion.enter(true, px, config) togetherWith Motion.exit(true, px, config)
            },
            label = "motionPreview"
        ) { tick ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (config.enabled) "动效预览 #${tick + 1}" else "动效已关闭",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        MochiButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = 10.dp) {
            MochiButton(
                onClick = { previewTick++ },
                style = MochiButtonStyle.Tonal,
                modifier = Modifier.weight(1f)
            ) { Text("播放转场") }
            MochiButton(
                onClick = {},
                style = MochiButtonStyle.Tonal,
                modifier = Modifier.weight(1f)
            ) { Text("按住体验") }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "按住按钮感受融球连接与按压弹性",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }

    // 预设：滚筒选择器
    MxGroupHeader("动效预设")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MochiWheelPicker(
            items = PRESET_ORDER.map { it.label }.toImmutableList(),
            selectedIndex = PRESET_ORDER.indexOf(config.preset).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                val preset = PRESET_ORDER.getOrNull(index) ?: return@MochiWheelPicker
                update { MotionConfig.fromPreset(preset, it) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(180.dp),
            visibleCount = 5,
            itemHeight = 36.dp,
            colors = wheelColors(),
            textStyle = MaterialTheme.typography.titleMedium
        )
    }

    // 转场方向与缓动曲线：滚筒选择器
    MxGroupHeader("转场与缓动")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "转场方向",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        MochiWheelPicker(
            items = TRANSITION_ORDER.map { it.label }.toImmutableList(),
            selectedIndex = TRANSITION_ORDER.indexOf(config.transition).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                val transition = TRANSITION_ORDER.getOrNull(index) ?: return@MochiWheelPicker
                update { it.copy(transition = transition, preset = MotionPreset.CUSTOM) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(160.dp),
            visibleCount = 5,
            itemHeight = 32.dp,
            colors = wheelColors(),
            textStyle = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "缓动曲线",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        MochiWheelPicker(
            items = EASING_ORDER.map { it.label }.toImmutableList(),
            selectedIndex = EASING_ORDER.indexOf(config.easing).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                val easing = EASING_ORDER.getOrNull(index) ?: return@MochiWheelPicker
                update { it.copy(easing = easing, preset = MotionPreset.CUSTOM) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(160.dp),
            visibleCount = 5,
            itemHeight = 32.dp,
            colors = wheelColors(),
            textStyle = MaterialTheme.typography.bodyLarge
        )
    }

    // 时长与幅度：Mochi 步进器
    MxGroupHeader("时长与幅度")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StepperRow(
            title = "进场时长",
            value = config.enterMs,
            range = 60..400,
            step = 10,
            format = { "${it}ms" },
            onChange = { update { c -> c.copy(enterMs = it, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "退场时长",
            value = config.exitMs,
            range = 40..320,
            step = 10,
            format = { "${it}ms" },
            onChange = { update { c -> c.copy(exitMs = it, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "Tab 切换时长",
            value = config.tabMs,
            range = 40..280,
            step = 10,
            format = { "${it}ms" },
            onChange = { update { c -> c.copy(tabMs = it, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "推进距离",
            value = config.distanceDp,
            range = 0..64,
            step = 4,
            format = { "${it}dp" },
            onChange = { update { c -> c.copy(distanceDp = it, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "弹簧阻尼",
            value = (config.dampingRatio * 100).toInt().coerceIn(40..150),
            range = 40..150,
            step = 5,
            format = { "%.2f".format(it / 100f) },
            onChange = { update { c -> c.copy(dampingRatio = it / 100f, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "弹簧刚度",
            value = (config.stiffnessScale * 100).toInt().coerceIn(50..200),
            range = 50..200,
            step = 10,
            format = { "%.2fx".format(it / 100f) },
            onChange = { update { c -> c.copy(stiffnessScale = it / 100f, preset = MotionPreset.CUSTOM) } }
        )
        StepperRow(
            title = "按压缩放",
            value = (config.pressScale * 100).toInt().coerceIn(80..99),
            range = 80..99,
            step = 1,
            format = { "%.2f".format(it / 100f) },
            onChange = { update { c -> c.copy(pressScale = it / 100f, preset = MotionPreset.CUSTOM) } }
        )
    }

    MxGroupHeader("交互反馈")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "按压触感反馈",
                subtitle = "悬浮按钮与共享顶栏按下时轻微震动",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = config.haptics) },
                onClick = { update { it.copy(haptics = !it.haptics, preset = MotionPreset.CUSTOM) } }
            )
            else -> MxSettingsItem(
                title = "恢复标准预设",
                subtitle = "还原全部动效参数为推荐值",
                isTop = isTop, isBottom = isBottom,
                trailing = {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = { update { MotionConfig.fromPreset(MotionPreset.STANDARD, it) } }
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        text = "修改即时生效，作用于页面转场、底部 Tab、面板展开、悬浮按钮与共享顶部按钮。",
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun wheelColors() = MochiWheelPickerDefaults.colors(
    content = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
    disabledContent = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
    selection = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
)

@Composable
private fun StepperRow(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    format: (Long) -> String,
    onChange: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        MochiStepper(
            value = value,
            onValueChange = onChange,
            range = range,
            step = step,
            showValue = true,
            format = format
        )
    }
}
