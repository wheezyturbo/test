package com.wheezyturbo.tally

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject

/** Positive [amount]: you gave, so they owe you more. Negative: you received. */
data class Entry(
    val id: String = newId(),
    val amount: Long,
    val note: String,
    val day: Long,
    val at: Long = System.currentTimeMillis(),
)

data class Person(
    val id: String = newId(),
    val name: String,
    val phone: String = "",
    val entries: List<Entry> = emptyList(),
    val created: Long = System.currentTimeMillis(),
) {
    val balance: Long get() = entries.sumOf { it.amount }
    val sorted: List<Entry> get() = entries.sortedWith(compareBy({ it.day }, { it.at }))
    val lastTouched: Long get() = entries.maxOfOrNull { it.at } ?: created

    /** Entries oldest first, each with the balance after it. */
    fun running(): List<Pair<Entry, Long>> {
        var sum = 0L
        return sorted.map { sum += it.amount; it to sum }
    }
}

/** Applies a change to whatever the book is now, so an Undo never rolls back later work. */
typealias Update = ((Book) -> Book) -> Unit

data class Book(
    val people: List<Person> = emptyList(),
    val business: String = "",
    val symbol: String,
) {
    val toCollect: Long get() = people.sumOf { it.balance.coerceAtLeast(0) }
    val toPay: Long get() = people.sumOf { (-it.balance).coerceAtLeast(0) }

    fun with(person: Person): Book =
        if (people.any { it.id == person.id }) copy(people = people.map { if (it.id == person.id) person else it })
        else copy(people = people + person)

    fun edit(id: String, change: (Person) -> Person) =
        copy(people = people.map { if (it.id == id) change(it) else it })

    fun without(id: String) = copy(people = people.filter { it.id != id })

    fun toJson(): JSONObject = JSONObject()
        .put("business", business)
        .put("symbol", symbol)
        .put("people", people.toJsonArray { p ->
            JSONObject().put("id", p.id).put("name", p.name).put("phone", p.phone).put("created", p.created)
                .put("entries", p.entries.toJsonArray { e ->
                    JSONObject().put("id", e.id).put("amount", e.amount).put("note", e.note)
                        .put("day", e.day).put("at", e.at)
                })
        })

    companion object {
        fun fromJson(json: JSONObject, symbol: String) = Book(
            business = json.optString("business"),
            symbol = json.optString("symbol", symbol),
            people = json.getJSONArray("people").mapObjects { p ->
                Person(
                    id = p.getString("id"),
                    name = p.getString("name"),
                    phone = p.optString("phone"),
                    created = p.optLong("created"),
                    entries = p.getJSONArray("entries").mapObjects { e ->
                        Entry(e.getString("id"), e.getLong("amount"), e.optString("note"), e.getLong("day"), e.getLong("at"))
                    },
                )
            },
        )
    }
}
