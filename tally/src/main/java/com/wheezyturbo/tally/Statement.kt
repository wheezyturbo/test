package com.wheezyturbo.tally

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.open
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val Medium: DateTimeFormatter get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun day(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(Medium)

/** Draws an A4 statement, adding pages as needed, and opens the share sheet. */
fun shareStatement(context: Context, book: Book, person: Person) {
    val face = ResourcesCompat.getFont(context, R.font.face) ?: Typeface.DEFAULT
    fun paint(size: Float, color: Int, bold: Boolean = false, right: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            if (bold) fontVariationSettings = "'wght' 700"
            fontFeatureSettings = "tnum"
            textSize = size
            this.color = color
            textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
        }

    val forest = 0xFF0F3D2E.toInt()
    val grey = 0xFF66756D.toInt()
    val ink = 0xFF14201A.toInt()
    val rule = Paint().apply { color = 0xFFDDE5DF.toInt(); strokeWidth = 0.7f }
    val width = 595
    val height = 842
    val left = 44f
    val right = width - 44f
    val gave = 395f
    val got = 473f
    fun money(v: Long) = Money.format(v, book.symbol)

    val pdf = PdfDocument()
    var number = 0
    var page: PdfDocument.Page? = null
    var y = 0f

    fun finish() {
        page?.let {
            it.canvas.drawText("Page $number", right, height - 28f, paint(9f, grey, right = true))
            it.canvas.drawText("Made with Tally", left, height - 28f, paint(9f, grey))
            pdf.finishPage(it)
        }
    }

    fun start() {
        finish()
        number++
        val p = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, number).create())
        page = p
        if (number == 1) {
            p.canvas.drawRect(0f, 0f, width.toFloat(), 168f, Paint().apply { color = forest })
            val lime = 0xFFC8F169.toInt()
            p.canvas.drawText(book.business.ifBlank { "Account statement" }, left, 52f, paint(13f, lime, true))
            p.canvas.drawText(
                TextUtils.ellipsize(person.name, paint(28f, -1, true), 300f, TextUtils.TruncateAt.END).toString(),
                left, 96f, paint(28f, -1, true),
            )
            p.canvas.drawText(LocalDate.now().format(Medium), left, 120f, paint(11f, 0xFFB9CDC2.toInt()))
            val label = when {
                person.balance > 0 -> "Balance due"
                person.balance < 0 -> "In credit"
                else -> "Settled"
            }
            p.canvas.drawText(label, right, 70f, paint(11f, 0xFFB9CDC2.toInt(), right = true))
            p.canvas.drawText(money(kotlin.math.abs(person.balance)), right, 100f, paint(26f, lime, true, true))
            y = 204f
        } else {
            y = 56f
        }
        val head = paint(10f, grey, true)
        p.canvas.drawText("Date", left, y, head)
        p.canvas.drawText("Details", left + 88, y, head)
        val headRight = paint(10f, grey, true, true)
        p.canvas.drawText("Given", gave, y, headRight)
        p.canvas.drawText("Received", got, y, headRight)
        p.canvas.drawText("Balance", right, y, headRight)
        y += 10f
        p.canvas.drawLine(left, y, right, y, rule)
        y += 20f
    }

    start()
    person.running().forEach { (entry, balance) ->
        if (y > height - 70) start()
        val c = page!!.canvas
        val body = paint(11f, ink)
        val num = paint(11f, ink, right = true)
        c.drawText(day(entry.day), left, y, body)
        c.drawText(TextUtils.ellipsize(entry.note, body, 170f, TextUtils.TruncateAt.END).toString(), left + 88, y, body)
        c.drawText(money(kotlin.math.abs(entry.amount)), if (entry.amount > 0) gave else got, y, num)
        c.drawText(money(balance), right, y, paint(11f, ink, true, true))
        y += 9f
        c.drawLine(left, y, right, y, rule)
        y += 19f
    }
    finish()

    val folder = File(context.cacheDir, "shared").apply { mkdirs() }
    val safe = person.name.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifBlank { "customer" }
    val file = File(folder, "Statement-$safe.pdf")
    file.outputStream().use { pdf.writeTo(it) }
    pdf.close()

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    context.open(Intent.createChooser(send, "Share statement"))
}
