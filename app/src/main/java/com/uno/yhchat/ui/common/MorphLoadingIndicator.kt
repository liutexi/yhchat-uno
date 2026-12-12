// ============================================================
// Uno — MorphLoadingIndicator.kt
// MD3 Expressive 图形变换加载动画：一个实心图形在旋转的同时，
// 在 7 种圆角多边形之间连续 morph（形变）。相比传统转圈更有生命力。
//
// 自包含实现，不依赖 material3 的 Expressive API（当前 BOM 尚未提供），
// 仅使用稳定的 androidx.graphics.shapes 库；形状定义与形变节奏
// 遵循 Material 3 Expressive 的官方规范。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 图形变换加载指示器。
 *
 * @param modifier 外部尺寸约束；默认 48dp。传 Modifier.size(x) 可自定义。
 * @param color 图形颜色，默认 currentColor（继承文字色，便于放在按钮里）。
 * @param containerColor 容器底色；默认透明（无容器）。设为色值即为 contained 形态。
 * @param containerShape 容器裁剪形状，默认圆形。
 */
@Composable
fun MorphLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = Color.Transparent,
    containerShape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.CircleShape,
) {
    val polygons = remember { expressiveIndicatorPolygons() }
    require(polygons.size > 1) { "至少需要两个形状" }

    val morphSequence = remember(polygons) { morphSequence(polygons, circularSequence = true) }
    val scaleFactor = remember(polygons) { calculateScaleFactor(polygons) * ACTIVE_INDICATOR_SCALE }

    val morphProgress = remember { Animatable(0f) }
    var morphRotationTarget by remember { mutableFloatStateOf(90f) }
    val globalRotation = remember { Animatable(0f) }
    var currentMorphIndex by remember(polygons) { mutableIntStateOf(0) }

    LaunchedEffect(polygons) {
        val morphBlock: suspend () -> Unit = {
            launch {
                val spec = spring<Float>(dampingRatio = 0.6f, stiffness = 200f, visibilityThreshold = 0.1f)
                while (true) {
                    val deferred = async {
                        val result = morphProgress.animateTo(targetValue = 1f, animationSpec = spec)
                        if (result.endReason == AnimationEndReason.Finished) {
                            currentMorphIndex = (currentMorphIndex + 1) % morphSequence.size
                            morphProgress.snapTo(0f)
                            morphRotationTarget = (morphRotationTarget + 90f) % 360f
                        }
                    }
                    delay(MORPH_INTERVAL_MS)
                    deferred.await()
                }
            }
        }
        val rotationBlock: suspend () -> Unit = {
            launch {
                globalRotation.animateTo(
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        tween(GLOBAL_ROTATION_MS, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                )
            }
        }
        when (val policy = coroutineContext[InfiniteAnimationPolicy]) {
            null -> { morphBlock(); rotationBlock() }
            else -> policy.onInfiniteOperation { morphBlock(); rotationBlock() }
        }
    }

    val path = remember { Path() }
    val scaleMatrix = remember { Matrix() }

    Box(
        modifier = modifier
            .then(
                if (containerColor != Color.Transparent) {
                    Modifier.clip(containerShape).background(containerColor)
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                .fillMaxSize()
                .drawWithContent {
                    rotate(morphProgress.value * 90f + morphRotationTarget + globalRotation.value) {
                        drawPath(
                            path = processPath(
                                path = morphSequence[currentMorphIndex].toPathCompat(
                                    progress = morphProgress.value,
                                    path = path,
                                ),
                                size = size,
                                scaleFactor = scaleFactor,
                                scaleMatrix = scaleMatrix,
                            ),
                            color = color,
                            style = Fill,
                        )
                    }
                }
        )
    }
}

// ---------------- 形状序列 ----------------

private val cornerRound15 = CornerRounding(radius = 0.15f)
private val cornerRound50 = CornerRounding(radius = 0.5f)
private val rotateNeg90 = Matrix().apply { rotateZ(-90f) }
private val rotateNeg45 = Matrix().apply { rotateZ(-45f) }

/** 官方 IndeterminateIndicatorPolygons 的 7 个形状。 */
private fun expressiveIndicatorPolygons(): List<RoundedPolygon> = listOf(
    softBurst(),
    cookie9(),
    pentagon(),
    pill(),
    sunny(),
    cookie4(),
    oval(),
)

private fun softBurst() = customPolygon(
    listOf(
        PointNRound(Offset(0.193f, 0.277f), CornerRounding(0.053f)),
        PointNRound(Offset(0.176f, 0.055f), CornerRounding(0.053f)),
    ),
    reps = 10,
)

private fun cookie9() =
    RoundedPolygon.star(numVerticesPerRadius = 9, innerRadius = 0.8f, rounding = cornerRound50)
        .transformedBy(rotateNeg90)

private fun pentagon() = customPolygon(
    listOf(
        PointNRound(Offset(0.500f, -0.009f), CornerRounding(0.172f)),
        PointNRound(Offset(1.030f, 0.365f), CornerRounding(0.164f)),
        PointNRound(Offset(0.828f, 0.970f), CornerRounding(0.169f)),
    ),
    reps = 1,
    mirroring = true,
)

private fun pill() = customPolygon(
    listOf(
        PointNRound(Offset(0.961f, 0.039f), CornerRounding(0.426f)),
        PointNRound(Offset(1.001f, 0.428f)),
        PointNRound(Offset(1.000f, 0.609f), CornerRounding(1.000f)),
    ),
    reps = 2,
    mirroring = true,
)

private fun sunny() =
    RoundedPolygon.star(numVerticesPerRadius = 8, innerRadius = 0.8f, rounding = cornerRound15)

private fun cookie4() = customPolygon(
    listOf(
        PointNRound(Offset(1.237f, 1.236f), CornerRounding(0.258f)),
        PointNRound(Offset(0.500f, 0.918f), CornerRounding(0.233f)),
    ),
    reps = 4,
)

private fun oval() =
    RoundedPolygon.circle()
        .transformedBy(Matrix().apply { scale(1f, 0.64f) })
        .transformedBy(rotateNeg45)

// ---------------- customPolygon 辅助（照官方规范）----------------

private data class PointNRound(
    val o: Offset,
    val r: CornerRounding = CornerRounding.Unrounded,
)

private fun customPolygon(
    pnr: List<PointNRound>,
    reps: Int,
    center: Offset = Offset(0.5f, 0.5f),
    mirroring: Boolean = false,
): RoundedPolygon {
    val actualPoints = doRepeat(pnr, reps, center, mirroring)
    return RoundedPolygon(
        vertices = FloatArray(actualPoints.size * 2) { ix ->
            actualPoints[ix / 2].o.let { if (ix % 2 == 0) it.x else it.y }
        },
        perVertexRounding = List(actualPoints.size) { actualPoints[it].r },
        centerX = center.x,
        centerY = center.y,
    )
}

private fun doRepeat(
    points: List<PointNRound>,
    reps: Int,
    center: Offset,
    mirroring: Boolean,
): List<PointNRound> = if (mirroring) {
    buildList {
        val angles = points.map { (it.o - center).angleDegrees() }
        val distances = points.map { (it.o - center).getDistance() }
        val actualReps = reps * 2
        val sectionAngle = 360f / actualReps
        repeat(actualReps) { i ->
            points.indices.forEach { index ->
                val k = if (i % 2 == 0) index else points.lastIndex - index
                if (k > 0 || i % 2 == 0) {
                    val a = (
                        sectionAngle * i +
                            if (i % 2 == 0) angles[k] else sectionAngle - angles[k] + 2 * angles[0]
                        ).toRadians()
                    val finalPoint = Offset(cos(a), sin(a)) * distances[k] + center
                    add(PointNRound(finalPoint, points[k].r))
                }
            }
        }
    }
} else {
    val np = points.size
    (0 until np * reps).map {
        val point = points[it % np].o.rotateDegrees((it / np) * 360f / reps, center)
        PointNRound(point, points[it % np].r)
    }
}

private fun Offset.rotateDegrees(angle: Float, center: Offset = Offset.Zero): Offset {
    val a = angle.toRadians()
    val off = this - center
    return Offset(off.x * cos(a) - off.y * sin(a), off.x * sin(a) + off.y * cos(a)) + center
}

private fun Float.toRadians(): Float = this / 360f * 2 * PI.toFloat()
private fun Offset.angleDegrees(): Float = atan2(y, x) * 180f / PI.toFloat()

// ---------------- Morph / Path 处理 ----------------

private fun morphSequence(polygons: List<RoundedPolygon>, circularSequence: Boolean): List<Morph> =
    buildList {
        for (i in polygons.indices) {
            if (i + 1 < polygons.size) {
                add(Morph(polygons[i].normalized(), polygons[i + 1].normalized()))
            } else if (circularSequence) {
                add(Morph(polygons[i].normalized(), polygons[0].normalized()))
            }
        }
    }

private fun calculateScaleFactor(polygons: List<RoundedPolygon>): Float {
    var scaleFactor = 1f
    val bounds = FloatArray(4)
    val maxBounds = FloatArray(4)
    polygons.forEach { polygon ->
        polygon.calculateBounds(bounds)
        polygon.calculateMaxBounds(maxBounds)
        val scaleX = (bounds[2] - bounds[0]) / (maxBounds[2] - maxBounds[0])
        val scaleY = (bounds[3] - bounds[1]) / (maxBounds[3] - maxBounds[1])
        scaleFactor = min(scaleFactor, max(scaleX, scaleY))
    }
    return scaleFactor
}

/** 用 Composable Matrix 变换 RoundedPolygon（material3 内部同名扩展的等价实现）。 */
private fun RoundedPolygon.transformedBy(matrix: Matrix): RoundedPolygon =
    transformed { x, y ->
        val p = matrix.map(Offset(x, y))
        TransformResult(p.x, p.y)
    }

private fun Morph.toPathCompat(progress: Float, path: Path = Path()): Path {
    pathFromCubics(path, asCubics(progress))
    return path
}

private fun pathFromCubics(path: Path, cubics: List<Cubic>) {
    path.rewind()
    var first = true
    cubics.forEach {
        if (first) {
            path.moveTo(it.anchor0X, it.anchor0Y)
            first = false
        }
        path.cubicTo(
            it.control0X, it.control0Y,
            it.control1X, it.control1Y,
            it.anchor1X, it.anchor1Y,
        )
    }
    path.close()
}

private fun processPath(
    path: Path,
    size: androidx.compose.ui.geometry.Size,
    scaleFactor: Float,
    scaleMatrix: Matrix,
): Path {
    scaleMatrix.reset()
    scaleMatrix.scale(x = size.width * scaleFactor, y = size.height * scaleFactor)
    path.transform(scaleMatrix)
    path.translate(size.center - path.getBounds().center)
    return path
}

// ---------------- 常量 ----------------
private const val GLOBAL_ROTATION_MS = 4666
private const val MORPH_INTERVAL_MS = 650L
private const val ACTIVE_INDICATOR_SCALE = 0.666f
