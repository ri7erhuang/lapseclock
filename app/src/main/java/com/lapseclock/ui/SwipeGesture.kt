package com.lapseclock.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * 按「主轴」识别滑动，并且不抢纵向手势。
 *
 * 系统自带的 detectDragGestures / detectHorizontalDragGestures 一超过 touchSlop 就
 * 把整段手势消费掉：从顶部往下拉状态栏时，手指难免带一点横向抖动，很容易被当成横滑，
 * 想拉通知栏看电量却切到了岁月屏；换成 detectDragGestures 后又会被当成下滑进番茄钟。
 *
 * 这里先不消费事件，等方向真正确定：
 *  - 横向位移超过 touchSlop 且压过纵向 [DOMINANCE] 倍 → 判为横滑，开始消费；
 *  - 纵向位移超过 touchSlop 且压过横向 [DOMINANCE] 倍 → 判为纵滑，但**不消费**，
 *    把事件原样留给系统下拉状态栏。
 * 判定前 / 纵向手势都不会被 App 抢走；最终位移交给调用方按自己的阈值判断。
 *
 * @param onVertical 额外带上起始 Y，调用方可以据此忽略从顶部状态栏区域开始的下滑。
 */
internal suspend fun PointerInputScope.detectAxisSwipe(
    onHorizontal: (dx: Float) -> Unit = {},
    onVertical: (dy: Float, startY: Float) -> Unit = { _, _ -> },
) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startY = down.position.y
        var dx = 0f
        var dy = 0f
        var axis: Boolean? = null // true 横向，false 纵向，null 尚未判定
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            dx += change.positionChange().x
            dy += change.positionChange().y
            if (axis == null) {
                val ax = abs(dx)
                val ay = abs(dy)
                when {
                    ax > slop && ax > ay * DOMINANCE -> axis = true
                    ay > slop && ay >= ax * DOMINANCE -> axis = false
                }
            }
            // 只有横向手势才消费；纵向留给系统下拉状态栏
            if (axis == true) change.consume()
        }
        when (axis) {
            true -> onHorizontal(dx)
            false -> onVertical(dy, startY)
            null -> Unit
        }
    }
}

/** 主轴判定门槛：横向 / 纵向至少要是另一边的这么多倍。 */
private const val DOMINANCE = 1.6f

/** 切屏 / 返回的位移阈值：太短容易把下拉状态栏时的抖动当成手势。 */
internal val SWIPE_THRESHOLD = 100.dp
