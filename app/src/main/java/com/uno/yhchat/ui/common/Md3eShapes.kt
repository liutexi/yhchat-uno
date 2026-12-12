// ============================================================
// Uno — Md3eShapes.kt
// Material 3 Expressive 的「饱满有机圆角」：超椭圆（squircle）圆角矩形。
//
// 与普通 RoundedCornerShape 的圆弧不同，超椭圆 |x/r|^n + |y/r|^n = 1
// 在 n=4 时曲线更连续饱满、更接近方形却依旧圆润，是 MD3e 标志性形状。
// 这里用 Path 采样超椭圆的四分之一弧来精确绘制，支持四角独立半径，
// 从而让「分段卡片」首尾饱满、中间贴合的拼接语义继续成立。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * 超椭圆圆角矩形。
 *
 * @param topStart 左上（RTL 下自动映射到右上）圆角半径
 * @param topEnd 右上圆角半径
 * @param bottomEnd 右下圆角半径
 * @param bottomStart 左下圆角半径
 * @param exponent 超椭圆指数，4 = 经典 squircle；值越大越接近直角
 */
class SquircleShape(
    private val topStart: Dp,
    private val topEnd: Dp,
    private val bottomEnd: Dp,
    private val bottomStart: Dp,
    private val exponent: Float = 4f
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        // RTL 下左右镜像
        val radii = with(density) {
            if (layoutDirection == LayoutDirection.Ltr) {
                floatArrayOf(topStart.toPx(), topEnd.toPx(), bottomEnd.toPx(), bottomStart.toPx())
            } else {
                floatArrayOf(topEnd.toPx(), topStart.toPx(), bottomStart.toPx(), bottomEnd.toPx())
            }
        }
        var tl = radii[0]
        var tr = radii[1]
        var br = radii[2]
        var bl = radii[3]

        // 防止相邻角半径之和超过边长导致自交
        val wScale = minOf(
            if (tl + tr > 0f) w / (tl + tr) else Float.MAX_VALUE,
            if (bl + br > 0f) w / (bl + br) else Float.MAX_VALUE,
            1f
        )
        val hScale = minOf(
            if (tr + br > 0f) h / (tr + br) else Float.MAX_VALUE,
            if (tl + bl > 0f) h / (tl + bl) else Float.MAX_VALUE,
            1f
        )
        val scale = minOf(wScale, hScale)
        tl *= scale; tr *= scale; br *= scale; bl *= scale

        val path = Path().apply {
            // 顶边：左上圆弧终点 → 右上圆弧起点
            moveTo(tl, 0f)
            lineTo(w - tr, 0f)
            appendCorner(w - tr, tr, tr, -90f, 0f, exponent)
            lineTo(w, h - br)
            appendCorner(w - br, h - br, br, 0f, 90f, exponent)
            lineTo(bl, h)
            appendCorner(bl, h - bl, bl, 90f, 180f, exponent)
            lineTo(0f, tl)
            appendCorner(tl, tl, tl, 180f, 270f, exponent)
            close()
        }
        return Outline.Generic(path)
    }

    companion object {
        /** 沿超椭圆采样一段四分之一弧，逐点 lineTo，曲线平滑且实现可靠。 */
        private fun Path.appendCorner(
            cx: Float,
            cy: Float,
            r: Float,
            fromDeg: Float,
            toDeg: Float,
            exponent: Float
        ) {
            if (r <= 0f) {
                // 半径为 0：角点退化为矩形顶点
                val a = Math.toRadians(fromDeg.toDouble())
                lineTo(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
                return
            }
            val power = 2f / exponent
            val steps = 14
            for (i in 0..steps) {
                val t = Math.toRadians((fromDeg + (toDeg - fromDeg) * i / steps).toDouble())
                val c = cos(t).toFloat()
                val s = sin(t).toFloat()
                val dx = r * sign(c) * abs(c).pow(power)
                val dy = r * sign(s) * abs(s).pow(power)
                lineTo(cx + dx, cy + dy)
            }
        }
    }
}

/** 四角相同的 squircle。 */
fun squircleShape(all: Dp, exponent: Float = 4f): Shape =
    SquircleShape(all, all, all, all, exponent)

/** 四角独立的 squircle（顺序：左上、右上、右下、左下）。 */
fun squircleShape(
    topStart: Dp,
    topEnd: Dp,
    bottomEnd: Dp,
    bottomStart: Dp,
    exponent: Float = 4f
): Shape = SquircleShape(topStart, topEnd, bottomEnd, bottomStart, exponent)

/** 分段卡片用 squircle：首尾饱满、中间贴合，与设置页分组语义一致。 */
fun settingsSquircleShape(isTop: Boolean, isBottom: Boolean, corner: Dp = 30.dp): Shape {
    val flat = 0.dp
    return when {
        isTop && isBottom -> squircleShape(corner)
        isTop -> squircleShape(corner, corner, flat, flat)
        isBottom -> squircleShape(flat, flat, corner, corner)
        else -> squircleShape(flat)
    }
}
