package com.wheezyturbo.recall

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject
import kotlin.math.roundToInt

enum class Grade { AGAIN, HARD, GOOD, EASY }

/** [firstSeen] is null until the card has been studied once. Days are epoch days. */
data class Flash(
    val id: String = newId(),
    val front: String,
    val back: String,
    val ease: Double = 2.5,
    val interval: Int = 0,
    val due: Long = 0,
    val firstSeen: Long? = null,
)

/** Spaced repetition in the SM-2 family: each success stretches the gap, a miss resets it. */
fun Flash.graded(grade: Grade, today: Long): Flash {
    val fresh = interval == 0
    val hard = if (fresh) 1 else maxOf(interval + 1, (interval * 1.2).roundToInt())
    val good = if (fresh) 2 else maxOf(hard + 1, (interval * ease).roundToInt())
    val easy = if (fresh) 4 else maxOf(good + 1, (interval * ease * 1.3).roundToInt())
    val (days, change) = when (grade) {
        Grade.AGAIN -> 0 to -0.2
        Grade.HARD -> hard to -0.15
        Grade.GOOD -> good to 0.0
        Grade.EASY -> easy to 0.15
    }
    val gap = days.coerceAtMost(365)
    return copy(
        interval = gap,
        ease = (ease + change).coerceIn(1.3, 3.0),
        due = today + gap,
        firstSeen = firstSeen ?: today,
    )
}

data class Deck(val id: String = newId(), val name: String, val color: Int, val cards: List<Flash> = emptyList()) {
    /** Reviews that are due, then new cards up to the daily limit. */
    fun queue(today: Long, newPerDay: Int = NEW_PER_DAY): List<Flash> {
        val reviews = cards.filter { it.firstSeen != null && it.due <= today }.sortedBy { it.due }
        val started = cards.count { it.firstSeen == today }
        return reviews + cards.filter { it.firstSeen == null }.take((newPerDay - started).coerceAtLeast(0))
    }

    /** Share of cards remembered for three weeks or more. */
    val mastery: Float get() = if (cards.isEmpty()) 0f else cards.count { it.interval >= 21 }.toFloat() / cards.size
    val started: Float get() = if (cards.isEmpty()) 0f else cards.count { it.firstSeen != null }.toFloat() / cards.size
}

const val NEW_PER_DAY = 20

/** [log] counts answers per day. */
data class Library(val decks: List<Deck> = emptyList(), val log: Map<Long, Int> = emptyMap()) {
    fun save(deck: Deck) =
        if (decks.any { it.id == deck.id }) copy(decks = decks.map { if (it.id == deck.id) deck else it }) else copy(decks = decks + deck)

    fun edit(id: String, change: (Deck) -> Deck) = copy(decks = decks.map { if (it.id == id) change(it) else it })

    fun answer(deckId: String, cardId: String, grade: Grade, today: Long) =
        edit(deckId) { d -> d.copy(cards = d.cards.map { if (it.id == cardId) it.graded(grade, today) else it }) }
            .copy(log = log + (today to (log[today] ?: 0) + 1))

    /** Days in a row, still counting if today has not been studied yet. */
    fun streak(today: Long): Int {
        var day = if ((log[today] ?: 0) > 0) today else today - 1
        var n = 0
        while ((log[day] ?: 0) > 0) { n++; day-- }
        return n
    }

    fun toJson(): JSONObject = JSONObject()
        .put("log", JSONObject().also { j -> log.forEach { (d, n) -> j.put(d.toString(), n) } })
        .put("decks", decks.toJsonArray { d ->
            JSONObject().put("id", d.id).put("name", d.name).put("color", d.color).put("cards", d.cards.toJsonArray { c ->
                JSONObject().put("id", c.id).put("front", c.front).put("back", c.back).put("ease", c.ease)
                    .put("interval", c.interval).put("due", c.due)
                    .also { if (c.firstSeen != null) it.put("firstSeen", c.firstSeen) }
            })
        })

    companion object {
        fun fromJson(j: JSONObject): Library {
            val log = j.getJSONObject("log")
            return Library(
                decks = j.getJSONArray("decks").mapObjects { d ->
                    Deck(
                        d.getString("id"), d.getString("name"), d.getInt("color"),
                        d.getJSONArray("cards").mapObjects { c ->
                            Flash(
                                c.getString("id"), c.getString("front"), c.getString("back"), c.getDouble("ease"),
                                c.getInt("interval"), c.getLong("due"), if (c.has("firstSeen")) c.getLong("firstSeen") else null,
                            )
                        },
                    )
                },
                log = log.keys().asSequence().associate { it.toLong() to log.getInt(it) },
            )
        }
    }
}

/** Reads one card per line, split on a tab, " - ", " = " or the first comma. Skips lines with one side missing. */
fun parseCards(text: String): List<Flash> = text.lines().mapNotNull { line ->
    val cut = listOf("\t", " - ", " \u2013 ", " = ", ",").firstOrNull { it in line } ?: return@mapNotNull null
    val front = line.substringBefore(cut).trim()
    val back = line.substringAfter(cut).trim()
    if (front.isEmpty() || back.isEmpty()) null else Flash(front = front, back = back)
}

typealias Update = ((Library) -> Library) -> Unit

fun starterDeck() = Deck(
    name = "World capitals", color = 0,
    cards = parseCards(
        """
        Australia - Canberra
        Brazil - Brasília
        Canada - Ottawa
        Kenya - Nairobi
        Morocco - Rabat
        New Zealand - Wellington
        Norway - Oslo
        Peru - Lima
        Switzerland - Bern
        Türkiye - Ankara
        Vietnam - Hanoi
        South Korea - Seoul
        """.trimIndent(),
    ),
)
