package com.wheezyturbo.evenly

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.frameTime
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.rise
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun shortDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEE d MMM"))

@Composable
fun WeekScreen(budget: Budget, update: Update, snack: Snack) {
    val today = LocalDate.now()
    val week = budget.week(today)
    var adding by remember { mutableStateOf<Kind?>(null) }
    var settings by remember { mutableStateOf(false) }
    fun money(v: Long) = Money.format(v, budget.symbol)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            T("This week", Modifier.weight(1f), size = 28, weight = 800)
            RoundIcon(Icons.Rounded.Tune, "Plan settings") { settings = true }
        }
        Tank(week, budget.symbol, Modifier.rise())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("I spent", Modifier.weight(1f), Icons.Rounded.Remove, palette.ink, palette.bg, height = 62) { adding = Kind.SPEND }
            Pill("I got paid", Modifier.weight(1f), Icons.Rounded.Add, palette.accent, palette.onAccent, height = 62) { adding = Kind.INCOME }
        }
        Column(Modifier.rise(2).fillMaxWidth().clip(CardShape).background(palette.surface).padding(22.dp)) {
            T("Where the number comes from", size = 18, weight = 700)
            Gap(10)
            Line("Money you have", money(week.inHand))
            Line("Bills before ${shortDate(week.until)}", money(-week.bills))
            if (budget.taxPercent > 0 || week.taxPot > 0) Line("Set aside for tax", money(-week.taxPot))
            if (week.cushion > 0) Line("Safety cushion", money(-week.cushion))
            Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(1.dp).background(palette.line))
            Line(if (week.short) "Short by" else "Free to use", money(abs(week.free)), strong = true, tone = if (week.short) palette.bad else palette.good)
            Gap(6)
            T(
                if (budget.nextPay != null && LocalDate.ofEpochDay(budget.nextPay) > today) {
                    "Shared evenly until your next pay on ${shortDate(week.until)}."
                } else {
                    "Shared evenly over the next 30 days, because no next payday is set."
                },
                size = 14, color = palette.muted,
            )
        }
        IncomeChart(budget, Modifier.rise(3))
    }

    adding?.let { kind -> MoveSheet(budget, kind, null, { adding = null }, {}) { m, pay -> save(update, m, pay) } }
    if (settings) Sheet({ settings = false }) { close -> Setup(budget, first = false, snack = snack, update = update, onDone = close) }
}

@Composable
private fun Line(label: String, value: String, strong: Boolean = false, tone: Color = palette.ink) {
    Row(Modifier.padding(vertical = 5.dp)) {
        T(label, Modifier.weight(1f), color = if (strong) palette.ink else palette.muted, weight = if (strong) 700 else 400)
        T(value, weight = if (strong) 700 else 600, color = tone, tabular = true)
    }
}

/** The week as a tank: full when nothing is spent, draining as money goes out. */
@Composable
private fun Tank(week: Week, symbol: String, modifier: Modifier) {
    val target = if (week.allowance <= 0) 0f else (week.left.toFloat() / week.allowance).coerceIn(0f, 1f)
    val level by animateFloatAsState(target, spring(0.5f, 40f), label = "level")
    val time = frameTime()
    val hero = palette.hero

    fun water(size: Size, density: Float, phase: Float, amp: Float, lift: Float) = Path().apply {
        val base = size.height * (0.97f - 0.80f * level) - lift * density
        moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width + 8f) {
            val a = x / size.width * 2f * PI.toFloat() * 1.15f + time.value * 1.1f + phase
            lineTo(x, base + sin(a) * amp * density)
            x += 8f
        }
        lineTo(size.width, size.height)
        close()
    }

    Box(modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(40.dp)).background(palette.surface)) {
        Canvas(Modifier.fillMaxSize()) {
            drawPath(water(size, density, 0f, 11f, 16f), hero.copy(alpha = 0.14f))
            drawPath(water(size, density, 2.1f, 9f, 7f), hero.copy(alpha = 0.26f))
            drawPath(water(size, density, 4.0f, 8f, 0f), hero)
        }
        TankText(week, symbol, null, Modifier)
        // The same words again in white, showing only below the waterline.
        TankText(
            week, symbol, palette.onHero,
            Modifier.clearAndSetSemantics {}.drawWithContent {
                clipPath(water(size, density, 4.0f, 8f, 0f)) { this@drawWithContent.drawContent() }
            },
        )
    }
}

/** [under] is the colour to use for everything when drawn below the waterline. */
@Composable
private fun TankText(week: Week, symbol: String, under: Color?, modifier: Modifier) {
    val over = week.left < 0
    val shown = Money.format(if (week.short) week.free else week.left, symbol)
    val main = under ?: if (over || week.short) palette.bad else palette.ink
    Column(modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 26.dp)) {
        T(
            if (week.short) "Not enough until ${shortDate(week.until)}" else if (over) "Over this week's share" else "Safe to spend",
            size = 17, weight = 600, color = main,
        )
        Rolling(shown, size = fit(shown, 66, 7), weight = 800, color = main)
        if (!over && !week.short) T("About ${Money.format(week.perDay / 100 * 100, symbol)} a day", size = 17, weight = 600, color = main)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Spent ${Money.format(week.spent, symbol)}", Modifier.weight(1f), weight = 600, color = under ?: palette.ink, tabular = true)
            T("of ${Money.format(week.allowance, symbol)}", weight = 600, color = under ?: palette.ink, tabular = true)
        }
    }
}

@Composable
private fun IncomeChart(budget: Budget, modifier: Modifier) {
    val data = budget.incomeByMonth(LocalDate.now())
    val max = data.maxOf { it.second }
    if (max == 0L) return
    val average = data.map { it.second }.dropWhile { it == 0L }.average().toLong()
    Column(modifier.fillMaxWidth().clip(CardShape).background(palette.surface).padding(22.dp)) {
        T("Income by month", size = 18, weight = 700)
        T("Average ${Money.format(average / 100 * 100, budget.symbol)}", size = 14, color = palette.muted)
        Gap(18)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            data.forEachIndexed { i, (month, sum) ->
                val h by animateFloatAsState(sum.toFloat() / max, spring(0.6f, 90f), label = "bar")
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(120.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().height((6 + 114 * h.coerceIn(0f, 1f)).dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (i == data.lastIndex) palette.hero else palette.hero.copy(alpha = 0.22f)),
                        )
                    }
                    Gap(8)
                    T(month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()), size = 13, color = palette.muted, maxLines = 1)
                }
            }
        }
    }
}
