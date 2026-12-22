package com.autoshoplist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.data.Deal
import com.autoshoplist.prefs.OwnItem
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.Line
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.QuietButton
import com.autoshoplist.ui.theme.Raspberry
import com.autoshoplist.ui.theme.RaspberryLight
import com.autoshoplist.ui.theme.storeColors

private val RowShape = RoundedCornerShape(16.dp)

/** Where the user types their own items. The keyboard stays open after adding, for the next one. */
@Composable
fun AddItemField(text: String, onText: (String) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus = remember { FocusRequester() }
    val submit: () -> Unit = { if (text.isBlank()) focus.requestFocus() else onAdd() }
    TextField(
        value = text,
        onValueChange = onText,
        placeholder = { Text("Pridėti prekę, pvz., duona", fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (text.isNotEmpty()) IconAction(R.drawable.ic_close, "Išvalyti", { onText("") }, tint = Muted)
                Box(
                    Modifier
                        .padding(end = 4.dp)
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Ink)
                        .clickable(role = Role.Button, onClick = submit),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_plus), contentDescription = "Pridėti į sąrašą", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        },
        singleLine = true,
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isBlank()) defaultKeyboardAction(ImeAction.Done) else onAdd() }),
        shape = RowShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = QuietButton,
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            cursorColor = Ink,
            focusedPlaceholderColor = Muted,
            unfocusedPlaceholderColor = Muted,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, if (focused) Ink else Color.Transparent, RowShape)
            .focusRequester(focus)
            .semantics { contentDescription = "Nauja prekė" },
    )
}

/** The user's own items as small rows: tick, name, liked deals, remove. */
@Composable
fun OwnItemRows(
    items: List<OwnItem>,
    /** How many liked deals match the item with this name. */
    dealCount: (String) -> Int,
    onToggle: (String) -> Unit,
    onShowDeals: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (item in items) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .alpha(if (item.checked) 0.55f else 1f)
                    .shadow(if (item.checked) 0.dp else 2.dp, RowShape, ambientColor = Ink.copy(alpha = 0.3f), spotColor = Ink.copy(alpha = 0.3f))
                    .clip(RowShape)
                    .background(Color.White)
                    .border(1.dp, Line, RowShape)
                    .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = { onToggle(item.name) })
                    .heightIn(min = 48.dp)
                    .padding(start = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Tick(item.checked)
                Text(
                    item.name,
                    color = Ink,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f).padding(start = 11.dp, top = 6.dp, bottom = 6.dp),
                )
                val deals = dealCount(item.name)
                if (deals > 0) {
                    Box(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClickLabel = "Rodyti sąraše", onClick = { onShowDeals(item.name) })
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            Format.deals(deals),
                            color = Raspberry,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            letterSpacing = 0.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(RaspberryLight).padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = { onRemove(item.name) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "Išimti „${item.name}“", tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** A deal that matches what is being typed; + puts it on the list. */
@Composable
fun SuggestionRow(deal: Deal, onList: Boolean, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = storeColors(deal.store)
    Row(
        modifier
            .fillMaxWidth()
            .shadow(2.dp, RowShape, ambientColor = Ink.copy(alpha = 0.3f), spotColor = Ink.copy(alpha = 0.3f))
            .clip(RowShape)
            .background(Color.White)
            .border(1.dp, Line, RowShape)
            .height(IntrinsicSize.Min)
            .heightIn(min = 76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(78.dp).fillMaxHeight().background(colors.light)) {
            // matchParentSize: a tall photo must not make the row taller than its texts.
            Box(Modifier.matchParentSize()) { DealPhoto(deal, emojiSize = 30) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text(deal.title, color = Ink, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detailsText(deal, withStore = true), color = Muted, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 1.dp)) {
                val price = deal.price?.let(Format::price)
                val old = deal.oldPrice?.let(Format::oldPrice)
                if (price != null || old != null) {
                    Text(
                        buildAnnotatedString {
                            price?.let { append(it) }
                            if (old != null) {
                                if (price != null) append(" ")
                                withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Muted, textDecoration = TextDecoration.LineThrough)) { append(old) }
                            }
                        },
                        color = Ink,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                (deal.effectiveDiscount?.let { "−$it%" } ?: deal.offerLabel)?.let { Badge(it, Raspberry, fontSize = 12) }
            }
        }
        Box(
            Modifier
                .padding(end = 9.dp)
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (onList) colors.dark else colors.light)
                .clickable(enabled = !onList, role = Role.Button, onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (onList) R.drawable.ic_check else R.drawable.ic_plus),
                contentDescription = if (onList) "Jau sąraše" else "Įdėti į sąrašą",
                tint = if (onList) Color.White else colors.dark,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
