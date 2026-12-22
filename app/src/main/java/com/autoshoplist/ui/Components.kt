package com.autoshoplist.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.OnInkMuted

/** The dark header on top of every screen; [content] goes under the title. */
@Composable
fun AppHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Ink)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(top = 12.dp, bottom = 14.dp),
    ) {
        Row(Modifier.padding(start = if (onBack == null) 20.dp else 8.dp, end = 12.dp), verticalAlignment = Alignment.Top) {
            if (onBack != null) IconAction(R.drawable.ic_back, "Atgal", onBack)
            Column(Modifier.weight(1f).padding(start = if (onBack == null) 0.dp else 4.dp)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) Text(subtitle, color = OnInkMuted, fontSize = 14.sp, lineHeight = 20.sp)
            }
            actions()
        }
        content()
    }
}

/** A plain 44 dp icon button. */
@Composable
fun IconAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Box(
        modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    }
}

class SwitchOption<T>(
    val value: T,
    val label: String,
    val weight: Float = 1f,
    /** Colours while this option is chosen. */
    val background: Color = Color.White,
    val foreground: Color = Ink,
)

/** A row of options in one rounded track, of which one is chosen. */
@Composable
fun <T> SwitchRow(
    options: List<SwitchOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    track: Color,
    idleText: Color,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    fontSize: Int = 15,
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(track).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (option in options) {
            val on = option.value == selected
            Box(
                Modifier
                    .weight(option.weight)
                    .heightIn(min = height)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) option.background else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(option.value) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option.label,
                    color = if (on) option.foreground else idleText,
                    fontSize = fontSize.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The main button at the end of a page or an empty screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, background: Color = Ink, foreground: Color = Color.White) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = foreground, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
