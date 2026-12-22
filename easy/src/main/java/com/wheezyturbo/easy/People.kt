package com.wheezyturbo.easy

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject

data class Person(val id: String = newId(), val name: String, val phone: String, val photo: Boolean = false)

data class Home(val people: List<Person> = emptyList()) {
    fun save(person: Person) =
        if (people.any { it.id == person.id }) copy(people = people.map { if (it.id == person.id) person else it })
        else copy(people = people + person)

    fun remove(id: String) = copy(people = people.filter { it.id != id })

    /** Moves someone one place towards the front, which puts them higher on the screen. */
    fun raise(id: String): Home {
        val i = people.indexOfFirst { it.id == id }
        if (i <= 0) return this
        return copy(people = people.toMutableList().apply { add(i - 1, removeAt(i)) })
    }

    fun toJson(): JSONObject = JSONObject().put("people", people.toJsonArray {
        JSONObject().put("id", it.id).put("name", it.name).put("phone", it.phone).put("photo", it.photo)
    })

    companion object {
        fun fromJson(j: JSONObject) = Home(
            j.getJSONArray("people").mapObjects {
                Person(it.getString("id"), it.getString("name"), it.getString("phone"), it.optBoolean("photo"))
            },
        )
    }
}

typealias Update = ((Home) -> Home) -> Unit
