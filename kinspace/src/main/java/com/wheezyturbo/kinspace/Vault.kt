package com.wheezyturbo.kinspace

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

enum class Kind(val label: String) {
    MEDICAL("Medical"), IDENTITY("Identity"), INSURANCE("Insurance"), SCHOOL("School"), MONEY("Money"),
    HOME("Home"), TRAVEL("Travel"), LEGAL("Legal"), OTHER("Other")
}

/** Anything that syncs. The copy with the newest [changed] wins; [gone] marks a deletion so it spreads too. */
interface Synced {
    val id: String
    val changed: Long
    val gone: Boolean
}

data class Member(
    override val id: String = newId(),
    val name: String,
    val relation: String = "",
    val color: Int = 0,
    val birth: Long? = null,
    val phone: String = "",
    val blood: String = "",
    val allergies: String = "",
    val notes: String = "",
    override val changed: Long = System.currentTimeMillis(),
    override val gone: Boolean = false,
) : Synced

/** [pages] are ids of encrypted pictures. [text] is what was read from them, for search. */
data class Doc(
    override val id: String = newId(),
    val title: String,
    val kind: Kind,
    val memberId: String?,
    val due: Long? = null,
    val pages: List<String> = emptyList(),
    val text: String = "",
    val notes: String = "",
    val added: Long = System.currentTimeMillis(),
    override val changed: Long = System.currentTimeMillis(),
    override val gone: Boolean = false,
) : Synced

private fun <E : Synced> newest(a: List<E>, b: List<E>): List<E> {
    // On an exact tie both phones must pick the same copy, so fall back to comparing contents.
    val order = compareBy<E>({ it.changed }, { it.toString() })
    return (a + b).groupBy { it.id }.map { (_, copies) -> copies.maxWith(order) }
}

data class Vault(
    val family: String,
    val code: String,
    val members: List<Member> = emptyList(),
    val docs: List<Doc> = emptyList(),
) {
    val people: List<Member> get() = members.filter { !it.gone }
    val live: List<Doc> get() = docs.filter { !it.gone }
    val pageIds: Set<String> get() = live.flatMap { it.pages }.toSet()

    fun member(id: String?) = people.find { it.id == id }
    fun save(m: Member) = copy(members = members.filter { it.id != m.id } + m.copy(changed = now(m.changed)))
    fun save(d: Doc) = copy(docs = docs.filter { it.id != d.id } + d.copy(changed = now(d.changed)))

    /** Later than the copy being replaced even if this phone's clock runs behind. */
    private fun now(before: Long) = maxOf(System.currentTimeMillis(), before + 1)

    /** A phone that is still joining has no family name yet, so it takes the other's. */
    fun merge(other: Vault) = copy(family = family.ifEmpty { other.family }, members = newest(members, other.members), docs = newest(docs, other.docs))

    /** Documents with a date, soonest first. */
    fun dated(): List<Doc> = live.filter { it.due != null }.sortedBy { it.due }

    /** Overdue, or due in the next [days] days. */
    fun attention(today: Long, days: Int = 60): List<Doc> = dated().filter { it.due!! <= today + days }

    /**
     * Every word must match somewhere: title, person, kind, notes or the text on the page.
     * Titles and names count for more. Small question words are ignored.
     */
    fun search(query: String, today: Long): List<Doc> {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it !in Filler }
        if (words.isEmpty()) return emptyList()
        return live.mapNotNull { d ->
            val who = member(d.memberId)
            val strong = "${d.title} ${who?.name.orEmpty()} ${who?.relation.orEmpty()} ${d.kind.label}".lowercase()
            val weak = "${d.notes} ${d.text}".lowercase()
            val scores = words.map { w ->
                val stem = w.removeSuffix("s")
                when {
                    stem in strong -> 3
                    w in DueWords && d.due != null && d.due <= today + 60 -> 3
                    stem in weak -> 1
                    else -> 0
                }
            }
            if (scores.any { it == 0 }) null else d to scores.sum()
        }.sortedWith(compareByDescending<Pair<Doc, Int>> { it.second }.thenByDescending { it.first.added }).map { it.first }
    }

    fun toJson(): JSONObject = JSONObject().put("family", family).put("code", code)
        .put("members", members.toJsonArray { m ->
            JSONObject().put("id", m.id).put("name", m.name).put("relation", m.relation).put("color", m.color)
                .put("phone", m.phone).put("blood", m.blood).put("allergies", m.allergies).put("notes", m.notes)
                .put("changed", m.changed).put("gone", m.gone).also { if (m.birth != null) it.put("birth", m.birth) }
        })
        .put("docs", docs.toJsonArray { d ->
            JSONObject().put("id", d.id).put("title", d.title).put("kind", d.kind.name).put("text", d.text).put("notes", d.notes)
                .put("pages", JSONArray(d.pages)).put("added", d.added).put("changed", d.changed).put("gone", d.gone)
                .also { if (d.memberId != null) it.put("member", d.memberId); if (d.due != null) it.put("due", d.due) }
        })

    companion object {
        private val Filler = setOf(
            "a", "an", "the", "what", "which", "where", "is", "are", "does", "do", "my", "our", "have", "has", "show", "me",
            "find", "s", "of", "for", "in", "on", "to", "and", "documents", "document",
        )
        private val DueWords = setOf("expiring", "expire", "expires", "due", "soon", "renew", "renewal", "refill", "overdue")

        fun fromJson(j: JSONObject) = Vault(
            j.getString("family"), j.getString("code"),
            j.getJSONArray("members").mapObjects { m ->
                Member(
                    m.getString("id"), m.getString("name"), m.optString("relation"), m.optInt("color"),
                    if (m.has("birth")) m.getLong("birth") else null, m.optString("phone"), m.optString("blood"),
                    m.optString("allergies"), m.optString("notes"), m.getLong("changed"), m.optBoolean("gone"),
                )
            },
            j.getJSONArray("docs").mapObjects { d ->
                Doc(
                    d.getString("id"), d.getString("title"), Kind.entries.find { it.name == d.getString("kind") } ?: Kind.OTHER,
                    if (d.has("member")) d.getString("member") else null, if (d.has("due")) d.getLong("due") else null,
                    d.getJSONArray("pages").let { a -> List(a.length()) { a.getString(it) } },
                    d.optString("text"), d.optString("notes"), d.getLong("added"), d.getLong("changed"), d.optBoolean("gone"),
                )
            },
        )
    }
}

/** "in 12 days", "today", "3 days ago". */
fun away(due: Long, today: Long = LocalDate.now().toEpochDay()): String {
    val n = due - today
    return when {
        n == 0L -> "today"
        n == 1L -> "tomorrow"
        n == -1L -> "yesterday"
        n < 0 -> "${-n} days ago"
        n < 60 -> "in $n days"
        n < 730 -> "in ${n / 30} months"
        else -> "in ${n / 365} years"
    }
}

typealias Update = ((Vault) -> Vault) -> Unit
