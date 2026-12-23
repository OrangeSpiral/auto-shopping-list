package com.autoshoplist.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.autoshoplist.R
import com.autoshoplist.data.Deal
import com.autoshoplist.data.PriceCheck
import com.autoshoplist.data.PriceVerdict
import com.autoshoplist.prefs.Reason
import com.autoshoplist.prefs.ScoredDeal
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.Line
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.OnQuietButton
import com.autoshoplist.ui.theme.Outline
import com.autoshoplist.ui.theme.QuietButton
import com.autoshoplist.ui.theme.Raspberry
import com.autoshoplist.ui.theme.StoreColors
import com.autoshoplist.ui.theme.storeColors

private val CardShape = RoundedCornerShape(22.dp)

/** Space between the card's edge and its texts. */
val CardTextPadding = 12.dp

private class CardStyles(base: TextStyle) {
    val title = base.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp, color = Ink)
    val details = base.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp, color = Muted)
    val price = base.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.sp, color = Ink)
    val footer = base.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp, color = Muted)
}

@Composable
private fun cardStyles(): CardStyles {
    val base = LocalTextStyle.current
    return remember(base) { CardStyles(base) }
}

private const val MAX_TITLE_LINES = 3
private const val MAX_DETAIL_LINES = 2

fun detailsText(deal: Deal, withStore: Boolean): String =
    listOfNotNull(deal.store.label.takeIf { withStore }, deal.details.trim().takeIf { it.isNotEmpty() }).joinToString(", ")

private fun footerLines(scored: ScoredDeal, showReason: Boolean): List<String> = listOfNotNull(
    Format.validUntil(scored.deal.validTo),
    scored.deal.unitPrice?.let(Format::unitPrice),
    if (showReason) reasonText(scored.reason) else null,
)

/** Only reasons that say more than the category heading above the card and the coloured thumb on it. */
private fun reasonText(reason: Reason?): String? = when (reason) {
    is Reason.Keyword -> "Pagal žodį „${reason.word}“"
    Reason.SimilarToLiked -> "Panašu į patikusias"
    Reason.LikedCategory, Reason.OftenLikedCategory, Reason.OnList, null -> null
}

/** How many text lines a card reserves, so that the two cards next to each other are equally tall. */
data class CardLines(val title: Int, val details: Int, val price: Boolean, val footer: Int, val pigintuvas: Boolean, val priceNote: Boolean)

@Composable
fun rememberCardLines(
    pair: List<ScoredDeal>,
    measurer: TextMeasurer,
    textWidthPx: Int,
    showReason: Boolean,
    withStore: Boolean,
    /** Whether one of the two cards has a [priceNote]. */
    priceNote: Boolean,
): CardLines {
    val styles = cardStyles()
    return remember(pair, measurer, textWidthPx, showReason, withStore, priceNote, styles) {
        fun lines(text: String, style: TextStyle, max: Int): Int =
            if (text.isEmpty()) 0
            else measurer.measure(text, style, maxLines = max, constraints = Constraints(maxWidth = textWidthPx)).lineCount
        CardLines(
            title = pair.maxOf { lines(it.deal.title, styles.title, MAX_TITLE_LINES) }.coerceAtLeast(1),
            details = pair.maxOf { lines(detailsText(it.deal, withStore), styles.details, MAX_DETAIL_LINES) },
            price = pair.any { it.deal.price != null || it.deal.oldPrice != null },
            footer = pair.maxOf { footerLines(it, showReason).size },
            pigintuvas = pair.any { it.deal.pigintuvas != null },
            priceNote = priceNote,
        )
    }
}

/**
 * The line about earlier prices. On the shopping list ([always]) a tap on the card ticks it, so there this line is the
 * way to the price page and is shown for every followed deal.
 */
fun priceNote(check: PriceCheck?, always: Boolean): String? =
    check?.let { PriceTexts.note(it) ?: if (always) PriceTexts.pageName(it.followed) else null }

@Composable
fun DealCard(
    scored: ScoredDeal,
    lines: CardLines,
    liked: Boolean,
    disliked: Boolean,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    modifier: Modifier = Modifier,
    showReason: Boolean = true,
    withStore: Boolean = true,
    /** Shopping list: null elsewhere, otherwise whether the product is ticked off. */
    checked: Boolean? = null,
    onCheck: () -> Unit = {},
    /** Multi-select: null when not selecting, otherwise whether this card is selected. */
    selected: Boolean? = null,
    /** Drawn with a dark frame, to point the user to it. */
    highlighted: Boolean = false,
    /** Long press (or a tap while selecting) adds or removes the card from the selection. */
    onSelect: (() -> Unit)? = null,
    priceCheck: PriceCheck? = null,
    /** Opens the page about the product's price. */
    onOpen: () -> Unit = {},
) {
    val deal = scored.deal
    val colors = storeColors(deal.store)
    val styles = cardStyles()
    val tick = selected ?: checked
    val press = when {
        checked != null -> Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onCheck() })
        onSelect != null && selected != null ->
            Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onSelect() })
        onSelect != null -> Modifier.combinedClickable(
            onClick = onOpen,
            onClickLabel = PriceTexts.pageName(deal.followed),
            onLongClick = onSelect,
            onLongClickLabel = "Pažymėti",
        )
        else -> Modifier.clickable(onClickLabel = PriceTexts.pageName(deal.followed), onClick = onOpen)
    }
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (checked == true) 0.55f else 1f)
            .shadow(if (selected == true || checked == true) 0.dp else 3.dp, CardShape, ambientColor = Ink.copy(alpha = 0.3f), spotColor = Ink.copy(alpha = 0.3f))
            .clip(CardShape)
            .background(if (selected == true) colors.light else Color.White)
            .border(if (selected == true || highlighted) 3.dp else 1.dp, if (selected == true || highlighted) Ink else Line, CardShape)
            .then(press),
    ) {
        Picture(deal, colors, tick)
        Column(Modifier.padding(horizontal = CardTextPadding, vertical = 9.dp)) {
            Text(
                deal.title,
                style = styles.title,
                minLines = lines.title,
                maxLines = lines.title,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (checked == true) TextDecoration.LineThrough else null,
            )
            if (lines.details > 0) {
                Text(
                    detailsText(deal, withStore),
                    style = styles.details,
                    minLines = lines.details,
                    maxLines = lines.details,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (lines.price) Price(deal, styles)
            if (lines.footer > 0) {
                Text(
                    footerLines(scored, showReason).joinToString("\n"),
                    style = styles.footer,
                    minLines = lines.footer,
                    maxLines = lines.footer,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (lines.pigintuvas) PigintuvasLabel(PriceTexts.pigintuvas(deal), colors)
            if (lines.priceNote) PriceNote(priceCheck, colors, onOpen = onOpen.takeIf { checked != null })
        }
        if (selected == null) {
            Row(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (checked == null) {
                    CardButton(
                        R.drawable.ic_thumb_up,
                        label = if (liked) "Išimti iš sąrašo" else "Patinka",
                        background = if (liked) colors.dark else colors.light,
                        foreground = if (liked) Color.White else colors.dark,
                        onClick = onLike,
                        modifier = Modifier.weight(1f),
                    )
                    CardButton(
                        R.drawable.ic_thumb_down,
                        label = if (disliked) "Vėl siūlyti" else "Nepatinka",
                        background = if (disliked) colors.dark else colors.light,
                        foreground = if (disliked) Color.White else colors.dark,
                        onClick = onDislike,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    CardButton(
                        R.drawable.ic_close,
                        label = "Išimti iš sąrašo",
                        background = QuietButton,
                        foreground = OnQuietButton,
                        onClick = onLike,
                        modifier = Modifier.weight(1f),
                        text = "Išimti",
                    )
                }
            }
        }
    }
}

/** The price with IKI's Pigintuvas; without an [offer] only its space, so the two cards next to each other stay equal. */
@Composable
private fun PigintuvasLabel(offer: String?, colors: StoreColors) {
    val line = with(LocalDensity.current) { 16.sp.toDp() }
    val space = Modifier.padding(top = 6.dp).fillMaxWidth().height(line + 10.dp)
    if (offer == null) {
        Spacer(space)
        return
    }
    Box(space.clip(RoundedCornerShape(9.dp)).background(colors.dark).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text(
            buildAnnotatedString {
                append("Su Pigintuvu ")
                withStyle(SpanStyle(fontSize = 1.12.em, fontWeight = FontWeight.ExtraBold)) { append(offer) }
            },
            color = Color.White,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** [onOpen] is null where a tap anywhere on the card opens the price page. */
@Composable
private fun PriceNote(check: PriceCheck?, colors: StoreColors, onOpen: (() -> Unit)?) {
    val text = priceNote(check, always = onOpen != null)
    // As tall with a text as without one, so the two cards next to each other stay equal.
    val line = with(LocalDensity.current) { 18.sp.toDp() }
    val height = Modifier.fillMaxWidth().height(if (onOpen != null) maxOf(line, 36.dp) else line)
    if (text == null) {
        Spacer(height)
        return
    }
    val best = check?.verdict is PriceVerdict.Best
    val color = if (best) colors.dark else OnQuietButton
    Row(
        if (onOpen == null) height
        else height.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClickLabel = text, onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (best) BestArrow(check!!.followed, color, Modifier.padding(end = 3.dp).size(12.dp))
        Text(
            text,
            color = color,
            // Shrinks a little rather than being cut off in the narrow card.
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (onOpen != null) TextDecoration.Underline else null,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The product photo on the store's colour, with the discount and (when used) the tick on top. */
@Composable
private fun Picture(deal: Deal, colors: StoreColors, tick: Boolean?) {
    Box(Modifier.fillMaxWidth().height(104.dp).background(colors.light)) {
        DealPhoto(deal, emojiSize = 44)
        val discount = deal.effectiveDiscount?.let { "−$it%" }
        val topBadge = discount ?: deal.offerLabel
        if (topBadge != null) {
            Badge(topBadge, Raspberry, Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 8.dp, end = if (tick != null) 42.dp else 8.dp))
        }
        if (discount != null && deal.offerLabel != null) {
            Badge(deal.offerLabel, Ink, Modifier.align(Alignment.BottomStart).padding(8.dp), fontSize = 12)
        }
        if (tick != null) Tick(tick, Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}

/** The photo without its white background, or the category's emoji; fills the box it is in. */
@Composable
fun BoxScope.DealPhoto(deal: Deal, emojiSize: Int) {
    if (deal.imageUrl != null) {
        val context = LocalContext.current
        val photo = remember(context, deal.imageUrl) {
            ImageRequest.Builder(context).data(deal.imageUrl).transformations(WhiteBackgroundRemover).build()
        }
        AsyncImage(
            model = photo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(6.dp),
        )
    } else {
        Text(deal.category.emoji, fontSize = emojiSize.sp, lineHeight = (emojiSize + 8).sp, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Price(deal: Deal, styles: CardStyles) {
    val price = deal.price?.let(Format::price)
    val old = deal.oldPrice?.let(Format::oldPrice)
    val spoken = listOfNotNull(price?.let { "Kaina $it" }, old?.let { "buvo $it €" }).joinToString(", ")
    Text(
        buildAnnotatedString {
            price?.let { append(it) }
            if (old != null) {
                if (price != null) append(" ")
                withStyle(
                    SpanStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Muted, textDecoration = TextDecoration.LineThrough),
                ) { append(old) }
            }
        },
        style = styles.price,
        maxLines = 1,
        softWrap = false,
        modifier = if (spoken.isEmpty()) Modifier else Modifier.semantics { contentDescription = spoken },
    )
}

@Composable
private fun CardButton(
    @DrawableRes icon: Int,
    label: String,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = foreground, modifier = Modifier.size(20.dp))
        if (text != null) {
            Spacer(Modifier.width(6.dp))
            Text(text, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun Badge(text: String, background: Color, modifier: Modifier = Modifier, fontSize: Int = 14) {
    Text(
        text,
        color = Color.White,
        fontSize = fontSize.sp,
        lineHeight = (fontSize + 4).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(background).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Shows whether the card is ticked; the card itself takes the tap. */
@Composable
fun Tick(on: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (on) Ink else Color.White)
            .border(2.dp, if (on) Ink else Outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
    }
}
