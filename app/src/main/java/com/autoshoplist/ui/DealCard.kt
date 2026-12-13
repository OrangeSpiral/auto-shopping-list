package com.autoshoplist.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.autoshoplist.R
import com.autoshoplist.data.Deal
import com.autoshoplist.prefs.ScoredDeal
import com.autoshoplist.ui.theme.SaleRed
import com.autoshoplist.ui.theme.storeColors

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DealCard(
    scored: ScoredDeal,
    liked: Boolean,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    modifier: Modifier = Modifier,
    showReason: Boolean = true,
    checked: Boolean? = null,
    onCheck: (() -> Unit)? = null,
    /** Multi-select: null when not selecting, otherwise whether this card is selected. */
    selected: Boolean? = null,
    /** Long press (or a tap while selecting) adds or removes the card from the selection. */
    onSelect: (() -> Unit)? = null,
) {
    val deal = scored.deal
    val pressModifier = if (onSelect != null) {
        Modifier.combinedClickable(
            onClick = { if (selected != null) onSelect() },
            onLongClick = onSelect,
            onLongClickLabel = "Select",
        )
    } else {
        Modifier
    }
    Card(
        modifier = modifier.fillMaxWidth().alpha(if (checked == true) 0.55f else 1f).clip(CardDefaults.shape).then(pressModifier),
        colors = CardDefaults.cardColors(
            containerColor = if (selected == true) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            if (selected != null && onSelect != null) {
                Checkbox(checked = selected, onCheckedChange = { onSelect() }, modifier = Modifier.align(Alignment.CenterVertically))
            } else if (checked != null && onCheck != null) {
                Checkbox(checked = checked, onCheckedChange = { onCheck() }, modifier = Modifier.align(Alignment.CenterVertically))
            }
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (deal.imageUrl != null) {
                    AsyncImage(
                        model = deal.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(72.dp),
                    )
                } else {
                    Text(deal.category.emoji, style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StoreBadge(deal)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${deal.category.emoji} ${deal.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    deal.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (checked == true) TextDecoration.LineThrough else null,
                )
                if (deal.details.isNotBlank()) {
                    Text(
                        deal.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    deal.price?.let {
                        Text(Format.price(it), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    deal.oldPrice?.let {
                        Text(
                            Format.price(it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                        )
                    }
                    deal.effectiveDiscount?.let { Pill("−$it%", SaleRed, Color.White) }
                    deal.offerLabel?.let { Pill(it, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer) }
                }
                val footer = listOfNotNull(Format.validUntil(deal.validTo), deal.unitPrice).joinToString(" · ")
                if (footer.isNotEmpty()) {
                    Text(footer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showReason && scored.reason != null) {
                    Text(
                        scored.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (selected != null) {
                // While selecting, the bar at the bottom rates the whole selection.
            } else if (checked == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledTonalIconToggleButton(
                        checked = liked,
                        onCheckedChange = { onLike() },
                        modifier = Modifier.semantics { contentDescription = if (liked) "Remove from my list" else "Like" },
                    ) {
                        Icon(painterResource(R.drawable.ic_thumb_up), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    FilledTonalIconToggleButton(
                        checked = false,
                        onCheckedChange = { onDislike() },
                        modifier = Modifier.semantics { contentDescription = "Not interested" },
                    ) {
                        Icon(painterResource(R.drawable.ic_thumb_down), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                IconButton(onClick = onLike) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove from my list", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun StoreBadge(deal: Deal) {
    val (bg, fg) = storeColors(deal.store)
    Pill(deal.store.label, bg, fg)
}

@Composable
fun Pill(text: String, background: Color, foreground: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = foreground,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
