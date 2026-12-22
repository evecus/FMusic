package com.music.fm.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.fm.ui.theme.LumioPrimary
import com.music.fm.ui.theme.LumioPrimaryLight600

/** 细线进度条统一样式：一条直线 + 圆点表示当前进度（全端共用） */
private val TrackColor get() = LumioPrimaryLight600.copy(alpha = 0.6f)
private val TrackHeight = 2.dp

/**
 * 只读细线进度条（迷你播放条 / TV 播放页）：
 * 底部一条浅色直线，已播放部分为主色，当前进度处一个圆点。
 */
@Composable
fun ThinProgressLine(
    progress: Float,
    modifier: Modifier = Modifier,
    dotRadius: Dp = 5.dp,
) {
    Canvas(modifier = modifier.height(dotRadius * 2)) {
        val r = dotRadius.toPx()
        val stroke = TrackHeight.toPx()
        val y = size.height / 2f
        val startX = r
        val endX = (size.width - r).coerceAtLeast(startX)
        val x = startX + (endX - startX) * progress.coerceIn(0f, 1f)
        drawLine(TrackColor, Offset(startX, y), Offset(endX, y), stroke, StrokeCap.Round)
        drawLine(LumioPrimary, Offset(startX, y), Offset(x, y), stroke, StrokeCap.Round)
        drawCircle(LumioPrimary, r, Offset(x, y))
    }
}

/**
 * 可拖动的细线进度条（手机 / 平板播放页）：
 * 2dp 直线轨道 + 12dp 圆点滑块，样式与 [ThinProgressLine] 一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinSeekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = modifier,
        thumb = {
            Box(
                Modifier
                    .size(12.dp)
                    .background(LumioPrimary, CircleShape),
            )
        },
        track = { st ->
            val span = (st.valueRange.endInclusive - st.valueRange.start).coerceAtLeast(1f)
            val frac = ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(TrackHeight)
                    .clip(CircleShape)
                    .background(TrackColor),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(frac)
                        .fillMaxHeight()
                        .background(LumioPrimary),
                )
            }
        },
    )
}
