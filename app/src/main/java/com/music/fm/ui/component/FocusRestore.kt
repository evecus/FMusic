package com.music.fm.ui.component

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.music.fm.ui.adaptive.LocalAdaptive

/*
 * 返回键回到上一页时恢复 TV 焦点。
 *
 * 被盖住的页面会离开组合树，因此只保存一个“最后聚焦项的 key”（随页面的 SaveableStateProvider
 * 一起存取）。返回后，key 相同的那一项重新组合时自己请求焦点。滚动位置由 rememberLazy*State /
 * rememberScrollState 自带的保存机制恢复，所以目标项会处在可见区域内。
 *
 * 只有“返回”才恢复：返回动作先调用 [FocusReturn.arm]；点导航栏切换页面不会调用，焦点留在导航栏。
 */

/** “刚刚按了返回”的一次性标记，超时自动失效，避免以后滚动到某项时突然抢焦点 */
object FocusReturn {
    private const val VALID_MS = 2000L
    private var armedAt: Long? = null

    val pending: Boolean
        get() = armedAt?.let { SystemClock.uptimeMillis() - it < VALID_MS } == true

    fun arm() {
        armedAt = SystemClock.uptimeMillis()
    }

    fun done() {
        armedAt = null
    }
}

/** 一个页面的焦点记忆（普通字段即可，写入时不需要触发重组） */
class FocusMemory(var key: String?)

val LocalFocusMemory = staticCompositionLocalOf<FocusMemory?> { null }

private val FocusMemorySaver = Saver<FocusMemory, String>(
    save = { it.key.orEmpty() },
    restore = { FocusMemory(it.ifEmpty { null }) },
)

/** 给一个页面提供焦点记忆；须放在该页面的 SaveableStateProvider / 导航目的地之内 */
@Composable
fun ProvideFocusMemory(content: @Composable () -> Unit) {
    val memory = rememberSaveable(saver = FocusMemorySaver) { FocusMemory(null) }
    CompositionLocalProvider(LocalFocusMemory provides memory, content = content)
}

/**
 * 记录并在返回时恢复本项焦点（仅 TV）。[key] 在同一页面内须唯一且稳定。
 * 须挂在可聚焦节点之前（更靠外）。
 */
fun Modifier.restorableFocus(key: String): Modifier = composed {
    val memory = LocalFocusMemory.current
    if (memory == null || !LocalAdaptive.current.isTv) return@composed this
    val requester = remember { FocusRequester() }
    val restore = remember(key) { FocusReturn.pending && memory.key == key }
    if (restore) {
        LaunchedEffect(Unit) {
            requester.requestFocusWhenReady()
            FocusReturn.done()
        }
    }
    this
        .focusRequester(requester)
        .onFocusChanged { if (it.hasFocus) memory.key = key }
}
