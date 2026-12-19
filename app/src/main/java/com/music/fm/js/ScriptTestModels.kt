package com.music.fm.js

/** 单个平台的测试结果 */
data class ScriptTestItem(
    val source: String,
    val ok: Boolean,
    /** 实际取到地址的音质（可能因目标音质不可用而降级） */
    val quality: String = "",
    val costMs: Long = 0,
    /** 失败原因 / 补充说明 */
    val detail: String = "",
)
