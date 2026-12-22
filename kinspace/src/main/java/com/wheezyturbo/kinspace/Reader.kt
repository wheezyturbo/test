package com.wheezyturbo.kinspace

import java.time.LocalDate
import java.time.YearMonth

/** What the app could work out from the words on a page. The person confirms it before saving. */
data class Guess(val title: String, val kind: Kind, val due: LocalDate?, val memberId: String?)

private val Clues = listOf(
    Kind.TRAVEL to listOf("boarding", "itinerary", "visa", "flight", "booking reference"),
    Kind.IDENTITY to listOf("passport", "driving licence", "driver license", "driver's license", "identity card", "national id", "birth certificate", "aadhaar", "nationality"),
    Kind.INSURANCE to listOf("insurance", "policy number", "policy no", "insured", "premium", "coverage", "copay"),
    Kind.MEDICAL to listOf("prescription", "rx", "patient", "doctor", "dosage", "tablet", "capsule", "vaccin", "clinic", "hospital", "pharmacy", "diagnosis", "mg"),
    Kind.SCHOOL to listOf("school", "student", "teacher", "grade", "report card", "university", "transcript"),
    Kind.LEGAL to listOf("agreement", "contract", "hereby", "witness", "notary", "testament", "attorney", "affidavit"),
    Kind.HOME to listOf("warranty", "lease", "tenant", "landlord", "mortgage", "appliance", "electricity", "water bill"),
    Kind.MONEY to listOf("invoice", "receipt", "tax", "statement", "account number", "payment", "bank", "salary"),
)

private val Months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
private val DueWords = Regex("exp(?:iry|ires?|iration)?\\b|valid (?:until|till|thru|through|to)|renew(?:al)?|refill|due\\b|next (?:visit|appointment|dose)")

private val Iso = Regex("\\b(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})\\b")
private val Numeric = Regex("\\b(\\d{1,2})[-/. ](\\d{1,2})[-/. ](\\d{4})\\b")
private val DayMonth = Regex("\\b(\\d{1,2})(?:st|nd|rd|th)?[ -]([a-z]{3,9})\\.?,?[ -](\\d{4})\\b")
private val MonthDay = Regex("\\b([a-z]{3,9})\\.? (\\d{1,2})(?:st|nd|rd|th)?,? (\\d{4})\\b")
private val MonthYear = Regex("(?<![\\d/.-])(\\d{1,2})/(\\d{4})\\b")

/** Every date on the page with its position. [dayFirst] settles dates such as 03/04/2027. */
fun findDates(text: String, dayFirst: Boolean): List<Pair<Int, LocalDate>> {
    val t = text.lowercase()
    fun date(y: String, m: Int, d: Int) = runCatching { LocalDate.of(y.toInt(), m, d) }.getOrNull()
    fun month(name: String) = Months.indexOf(name.take(3)) + 1
    val found = mutableListOf<Pair<Int, LocalDate?>>()
    Iso.findAll(t).forEach { val (y, m, d) = it.destructured; found += it.range.first to date(y, m.toInt(), d.toInt()) }
    Numeric.findAll(t).forEach {
        val (a, b, y) = it.destructured
        val first = a.toInt()
        val second = b.toInt()
        val dayIsFirst = if (first > 12) true else if (second > 12) false else dayFirst
        found += it.range.first to if (dayIsFirst) date(y, second, first) else date(y, first, second)
    }
    DayMonth.findAll(t).forEach { val (d, m, y) = it.destructured; found += it.range.first to date(y, month(m), d.toInt()) }
    MonthDay.findAll(t).forEach { val (m, d, y) = it.destructured; found += it.range.first to date(y, month(m), d.toInt()) }
    MonthYear.findAll(t).forEach {
        val (m, y) = it.destructured
        found += it.range.first to runCatching { YearMonth.of(y.toInt(), m.toInt()).atEndOfMonth() }.getOrNull()
    }
    return found.mapNotNull { (at, d) -> d?.let { at to it } }.sortedBy { it.first }
}

fun guess(text: String, people: List<Member>, today: LocalDate, dayFirst: Boolean): Guess {
    val lower = text.lowercase()
    val dates = findDates(text, dayFirst)
    // The first date that closely follows a word such as "expires".
    val due = DueWords.findAll(lower)
        .mapNotNull { m -> dates.firstOrNull { (at, d) -> at > m.range.first && at - m.range.last < 40 && d > today.minusYears(1) }?.second }
        .firstOrNull()
    val kind = Clues.map { (k, words) -> k to words.count { Regex("\\b" + Regex.escape(it)).containsMatchIn(lower) } }
        .filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: Kind.OTHER
    // The first line that reads like a heading: mostly letters, not a sentence.
    val title = text.lines().map { it.trim() }.firstOrNull { line ->
        line.length in 4..42 && line.count { it.isLetter() || it == ' ' } > line.length * 0.8 && !line.endsWith(".")
    }?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
    val who = people.firstOrNull { p -> Regex("\\b" + Regex.escape(p.name.lowercase()) + "\\b").containsMatchIn(lower) }
        ?: people.firstOrNull { p ->
            val first = p.name.substringBefore(' ').lowercase()
            first.length > 2 && Regex("\\b" + Regex.escape(first) + "\\b").containsMatchIn(lower)
        }
    return Guess(title, kind, due, who?.id)
}
