package com.music.fm.data

import com.music.fm.data.model.MusicInfo
import com.music.fm.data.model.Qualitys
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * 换源公共逻辑（播放失败自动换源 / 下载失败自动换源共用，对齐 lx-music getOnlineOtherSourceMusicUrl）。
 */
object SourceToggle {
    /**
     * 候选歌曲的取址音质顺序（对齐 lx getPlayQuality）：
     * 目标音质 → 候选平台支持的更低高品质（取最接近的）→ 128k 兜底，去重。
     */
    fun candidateQualities(candidate: MusicInfo, wanted: String): List<String> {
        val tryList = listOf(Qualitys.FLAC24, Qualitys.FLAC, Qualitys.Q320)
        val supported = (candidate.raw["_types"] as? JsonObject)?.keys ?: emptySet()
        val picked = if (wanted in tryList) {
            tryList.drop(tryList.indexOf(wanted)).firstOrNull { it in supported } ?: Qualitys.Q128
        } else {
            wanted
        }
        return listOf(picked, Qualitys.Q128).distinct()
    }

    /** 解析 findMusic 返回的候选歌曲数组 */
    fun parseCandidates(json: String): List<MusicInfo> = runCatching {
        val el = Json.parseToJsonElement(json)
        (el as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let { o -> MusicInfo.parse(o) } }
            ?: emptyList()
    }.getOrDefault(emptyList())
}
