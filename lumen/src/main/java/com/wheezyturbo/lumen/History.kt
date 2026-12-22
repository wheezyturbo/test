package com.wheezyturbo.lumen

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject

/** One breathing session. [day] is an epoch day. */
data class Sit(val id: String, val day: Long, val seconds: Int, val scene: Int)

data class History(val sits: List<Sit> = emptyList()) {
    /** Adds a session, or updates it while it is still running. */
    fun put(sit: Sit) = History(sits.filter { it.id != sit.id } + sit)

    fun secondsOn(day: Long) = sits.filter { it.day == day }.sumOf { it.seconds }

    /** Seconds per day for the seven days ending on [today], oldest first. */
    fun week(today: Long): List<Int> = (6 downTo 0).map { secondsOn(today - it) }

    /** Change against the seven days before, in percent. Null when there is nothing to compare. */
    fun change(today: Long): Int? {
        val before = week(today - 7).sum()
        return if (before == 0) null else (week(today).sum() - before) * 100 / before
    }

    /** Days in a row, still counting if today has no session yet. */
    fun streak(today: Long): Int {
        var day = if (secondsOn(today) > 0) today else today - 1
        var n = 0
        while (secondsOn(day) > 0) { n++; day-- }
        return n
    }

    val totalMinutes: Int get() = (sits.sumOf { it.seconds } + 30) / 60
    val favourite: Int? get() = sits.groupBy { it.scene }.maxByOrNull { (_, s) -> s.sumOf { it.seconds } }?.key

    fun toJson(): JSONObject = JSONObject().put("sits", sits.toJsonArray {
        JSONObject().put("id", it.id).put("day", it.day).put("seconds", it.seconds).put("scene", it.scene)
    })

    companion object {
        fun fromJson(j: JSONObject) = History(
            j.getJSONArray("sits").mapObjects { Sit(it.getString("id"), it.getLong("day"), it.getInt("seconds"), it.getInt("scene")) },
        )
    }
}
