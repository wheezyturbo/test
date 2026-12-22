package com.wheezyturbo.vital

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Period

data class Contact(val id: String = newId(), val name: String, val phone: String, val relation: String)

data class Document(val id: String = newId(), val title: String)

data class Card(
    val name: String = "",
    val birth: Long? = null,
    val blood: String = "",
    val allergies: String = "",
    val conditions: String = "",
    val medicines: String = "",
    val notes: String = "",
    val contacts: List<Contact> = emptyList(),
    val documents: List<Document> = emptyList(),
    val onLockScreen: Boolean = false,
) {
    fun age(today: LocalDate = LocalDate.now()): Int? =
        birth?.let { Period.between(LocalDate.ofEpochDay(it), today).years }?.takeIf { it >= 0 }

    /** Short text for the lock screen. Leaves out anything the person has not filled in. */
    fun summary(): String = listOfNotNull(
        blood.takeIf { it.isNotBlank() }?.let { "Blood group $it" },
        allergies.takeIf { it.isNotBlank() }?.let { "Allergies: ${it.oneLine()}" },
        conditions.takeIf { it.isNotBlank() }?.let { "Conditions: ${it.oneLine()}" },
        medicines.takeIf { it.isNotBlank() }?.let { "Medicines: ${it.oneLine()}" },
        contacts.firstOrNull()?.let { "Call ${it.name}: ${it.phone}" },
    ).joinToString("\n")

    private fun String.oneLine() = trim().lines().filter { it.isNotBlank() }.joinToString(", ") { it.trim() }

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("blood", blood).put("allergies", allergies).put("conditions", conditions)
        .put("medicines", medicines).put("notes", notes).put("onLockScreen", onLockScreen)
        .also { if (birth != null) it.put("birth", birth) }
        .put("contacts", contacts.toJsonArray {
            JSONObject().put("id", it.id).put("name", it.name).put("phone", it.phone).put("relation", it.relation)
        })
        .put("documents", documents.toJsonArray { JSONObject().put("id", it.id).put("title", it.title) })

    companion object {
        fun fromJson(j: JSONObject) = Card(
            name = j.optString("name"),
            birth = if (j.has("birth")) j.getLong("birth") else null,
            blood = j.optString("blood"),
            allergies = j.optString("allergies"),
            conditions = j.optString("conditions"),
            medicines = j.optString("medicines"),
            notes = j.optString("notes"),
            onLockScreen = j.optBoolean("onLockScreen"),
            contacts = j.optJSONArray("contacts").mapObjects {
                Contact(it.getString("id"), it.getString("name"), it.getString("phone"), it.optString("relation"))
            },
            documents = j.optJSONArray("documents").mapObjects { Document(it.getString("id"), it.getString("title")) },
        )
    }
}

typealias Update = ((Card) -> Card) -> Unit
