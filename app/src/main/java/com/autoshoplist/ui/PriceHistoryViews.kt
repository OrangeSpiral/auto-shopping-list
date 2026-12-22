package com.autoshoplist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.data.Deal
import com.autoshoplist.data.PackSize
import com.autoshoplist.data.PriceCheck
import com.autoshoplist.data.PricePeriod
import com.autoshoplist.data.PriceVerdict
import com.autoshoplist.data.PriceVerdict.Span
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.Line
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.OnInkMuted
import com.autoshoplist.ui.theme.OnQuietButton
import com.autoshoplist.ui.theme.Outline
import com.autoshoplist.ui.theme.QuietButton
import com.autoshoplist.ui.theme.Raspberry
import com.autoshoplist.ui.theme.storeColors
import java.time.LocalDate

/** The words used for price history on the cards and on a product's price page. */
object PriceTexts {
    /** The short line on a card; null when there is nothing worth pointing out. */
    fun note(verdict: PriceVerdict?): String? = when (verdict) {
        is PriceVerdict.Lowest -> when (verdict.span) {
            Span.THREE_MONTHS -> "Mažiausia per 3 mėn."
            Span.YEAR -> "Mažiausia per metus"
            Span.SO_FAR -> "Mažiausia iki šiol"
        }
        is PriceVerdict.CheaperBefore -> "Buvo pigiau: ${Format.price(verdict.period.price)}"
        PriceVerdict.Same, PriceVerdict.First, null -> null
    }

    fun full(verdict: PriceVerdict): String = when (verdict) {
        is PriceVerdict.Lowest -> when (verdict.span) {
            Span.THREE_MONTHS -> "Mažiausia kaina per 3 mėnesius"
            Span.YEAR -> "Mažiausia kaina per metus"
            Span.SO_FAR -> "Mažiausia kaina, kokią matėme"
        }
        is PriceVerdict.CheaperBefore -> "Buvo pigiau: ${Format.price(verdict.period.price)} (${Format.day(verdict.period.from)})"
        PriceVerdict.Same -> "Tokia pati kaina kaip anksčiau"
        PriceVerdict.First -> "Dar nėra su kuo palyginti"
    }

    /** Why a deal has no price history. */
    fun notFollowed(deal: Deal): String = when {
        deal.price == null -> "Parduotuvė nerodo šios prekės kainos, todėl jos istorijos nėra."
        deal.packSize == PackSize.Several -> "Ši kaina galioja kelių dydžių pakuotėms, todėl jos nelyginame."
        else -> "Parduotuvė nenurodo, kiek prekės yra pakuotėje, todėl kainos nelyginame."
    }

    private val storeUnitPrice = Regex("[,.]?\\s*(\\d+(?:[.,]\\d+)?)\\s*Eur/(\\p{L}+)", RegexOption.IGNORE_CASE)

    /** The price per litre, kilo or piece: the store's own number, or worked out from the size. */
    fun perUnit(deal: Deal): String? {
        deal.unitPrice?.let { return Format.unitPrice(it) }
        storeUnitPrice.find(deal.details)?.let { m ->
            val (amount, unit) = m.destructured
            return "$amount\u00A0€/${if (unit == "vnt" || unit == "pak") "$unit." else unit}"
        }
        val size = deal.packSize as? PackSize.Known
        val amount = size?.amount?.takeIf { it != 1.0 } ?: return null
        return "${Format.price((deal.price ?: return null) / amount)}/${size.unit}"
    }

    /** The store and size, without the price per unit, which is shown on its own. */
    fun details(deal: Deal): String {
        val rest = deal.details.replace(storeUnitPrice, "").replace("..", ".").trim().trimStart('.', ',', ' ')
        return listOf(deal.store.label, rest).filter { it.isNotEmpty() }.joinToString(", ")
    }
}

/** What the app knows about one product's price, opened by tapping the product. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceSheet(deal: Deal, check: PriceCheck?, onClose: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = Color.White,
        contentColor = Ink,
        scrimColor = Ink.copy(alpha = 0.65f),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(38.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(OnInkMuted))
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp)) {
            Product(deal)
            val accent = storeColors(deal.store)
            val lowest = check?.verdict is PriceVerdict.Lowest
            Row(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (lowest) accent.light else QuietButton)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val color = if (lowest) accent.dark else OnQuietButton
                if (lowest) {
                    Icon(painterResource(R.drawable.ic_arrow_down), contentDescription = null, tint = color, modifier = Modifier.padding(end = 7.dp).size(16.dp))
                }
                Text(
                    check?.let { PriceTexts.full(it.verdict) } ?: PriceTexts.notFollowed(deal),
                    color = color,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (check != null) History(deal, check, accent.dark)
        }
    }
}

@Composable
private fun Product(deal: Deal) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(92.dp).clip(RoundedCornerShape(18.dp)).background(storeColors(deal.store).light)) {
            DealPhoto(deal, emojiSize = 40)
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(deal.title, color = Ink, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            Text(PriceTexts.details(deal), color = Muted, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp, modifier = Modifier.padding(top = 2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val price = deal.price?.let(Format::price)
                val old = deal.oldPrice?.let(Format::oldPrice)
                if (price != null || old != null) {
                    Text(
                        buildAnnotatedString {
                            price?.let { append(it) }
                            if (old != null) {
                                if (price != null) append(" ")
                                withStyle(SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Muted, textDecoration = TextDecoration.LineThrough)) { append(old) }
                            }
                        },
                        color = Ink,
                        fontSize = 21.sp,
                        lineHeight = 28.sp,
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                (deal.effectiveDiscount?.let { "−$it%" } ?: deal.offerLabel)?.let { Badge(it, Raspberry, fontSize = 13) }
            }
            PriceTexts.perUnit(deal)?.let {
                Text(it, color = Muted, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun History(deal: Deal, check: PriceCheck, color: Color) {
    val first = check.verdict == PriceVerdict.First
    Text(
        if (first) "Kainas stebime nuo ${Format.day(check.since)}" else "Nuolaidos, kurias matėme",
        color = Ink,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
    )
    PriceChart(check.periods, regular = deal.oldPrice, color)
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Fact("Mažiausia", Format.price(check.lowest.price))
        if (check.periods.size > 1) Fact("Vidutinė su nuolaida", Format.price(check.average))
        Fact("Matyta", Format.plural(check.periods.size, "kartą", "kartus", "kartų"))
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, color = Muted, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp)
        Text(value, color = Ink, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = 0.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private const val BARS_VISIBLE = 5
private val PlotHeight = 120.dp
/** Room for the price above the tallest bar. */
private val PlotTop = 22.dp

/** One bar per offer, the lowest one dark, with the price without a discount as a dashed line. */
@Composable
private fun PriceChart(periods: List<PricePeriod>, regular: Double?, color: Color) {
    val lowest = periods.minOf { it.price }
    val top = maxOf(periods.maxOf { it.price }, regular ?: 0.0)
    fun heightOf(price: Double): Dp = PlotHeight * (price / top).toFloat()
    val spoken = periods.joinToString(prefix = "Nuolaidų kainos: ") { "${Format.day(it.from)} ${Format.price(it.price)}" }
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken + (regular?.let { ". Be nuolaidos ${Format.price(it)}" } ?: "") }) {
        if (regular != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(20.dp, 2.dp).drawBehind { regularLine(size.height / 2) })
                Text("Be nuolaidos ${Format.price(regular)}", color = Muted, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp, modifier = Modifier.padding(start = 7.dp))
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val slot = maxWidth / BARS_VISIBLE
            val plotWidth = maxWidth
            // Starts at the newest offer; older ones are to the left.
            Row(
                Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE)).widthIn(min = plotWidth).drawBehind {
                    val base = (PlotTop + PlotHeight).toPx()
                    drawLine(Line, Offset(0f, base), Offset(size.width, base), 1.5.dp.toPx())
                    if (regular != null) regularLine(base - heightOf(regular).toPx())
                },
                horizontalArrangement = Arrangement.End,
            ) {
                for (period in periods) {
                    val low = period.price == lowest
                    Column(Modifier.width(slot), horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.height(PlotTop + PlotHeight), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                            // White behind it, so the dashed line does not run through the number.
                            ChartText(Format.oldPrice(period.price), low, Modifier.background(Color.White).padding(horizontal = 3.dp), large = true)
                            Box(
                                Modifier
                                    .padding(top = 2.dp)
                                    .size(30.dp, heightOf(period.price))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (low) color else lerp(color, Color.White, 0.45f)),
                            )
                        }
                        ChartText(Format.shortDay(period.from), low, Modifier.padding(top = 5.dp))
                    }
                }
            }
        }
    }
}

private fun DrawScope.regularLine(y: Float) {
    val dash = 4.dp.toPx()
    drawLine(Outline, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
}

@Composable
private fun ChartText(text: String, strong: Boolean, modifier: Modifier = Modifier, large: Boolean = false) {
    Text(
        text,
        color = if (strong) Ink else Muted,
        fontSize = if (large) 13.sp else 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontWeight = if (strong) FontWeight.ExtraBold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = modifier,
    )
}
