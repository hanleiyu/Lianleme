package com.lianleme.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.lianleme.app.R
import com.lianleme.app.domain.Equipment
import com.lianleme.app.ui.theme.Palette

val ScreenPadding = 18.dp
private val CardShape = RoundedCornerShape(22.dp)

@Composable
fun AppIcon(@DrawableRes icon: Int, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp, label: String? = null) {
    Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = modifier.size(size))
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = Palette.Card,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(6.dp, CardShape, ambientColor = Color(0x14111827), spotColor = Color(0x1F111827))
            .clip(CardShape)
            .background(color)
            .padding(padding),
        content = content,
    )
}

@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun BackTitle(title: String, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircleButton(R.drawable.ic_arrow_back, "返回", onBack)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
fun CircleButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Palette.Card,
    tint: Color = Palette.Ink,
    line: Color = Palette.Line,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = background,
        border = BorderStroke(1.dp, line),
        modifier = modifier.size(44.dp).semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) { AppIcon(icon, tint) }
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = Palette.GreenTint,
    textColor: Color = Palette.GreenDeep,
    line: Color = Palette.GreenLine,
    leading: (@Composable () -> Unit)? = null,
    style: TextStyle = MaterialTheme.typography.labelMedium,
) {
    Surface(shape = CircleShape, color = background, border = BorderStroke(1.dp, line), modifier = modifier) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            leading?.invoke()
            Text(text, style = style, color = textColor, maxLines = 1)
        }
    }
}

enum class ButtonTone(val background: Color, val content: Color, val line: Color) {
    GREEN(Palette.Green, Color.White, Palette.Green),
    GREEN_TINT(Palette.GreenTint, Palette.GreenDeep, Palette.GreenLine),
    BLUE(Palette.Blue, Color.White, Palette.Blue),
    DARK(Palette.InkSoft, Color.White, Palette.InkSoft),
    OUTLINE(Palette.Card, Palette.Ink, Palette.InkSoft),
    GREEN_OUTLINE(Palette.Card, Palette.Green, Palette.Green),
}

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.GREEN,
    @DrawableRes icon: Int? = null,
    iconAtEnd: Boolean = false,
    height: Dp = 54.dp,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = tone.background,
        border = BorderStroke(if (tone == ButtonTone.OUTLINE) 1.5.dp else 1.dp, tone.line),
        modifier = modifier.heightIn(min = height).semantics { role = Role.Button },
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null && !iconAtEnd) AppIcon(icon, tone.content)
            Text(text, style = style, color = tone.content, maxLines = 1, textAlign = TextAlign.Center)
            if (icon != null && iconAtEnd) AppIcon(icon, tone.content)
        }
    }
}

/** Compact rounded action used at the end of list rows. */
@Composable
fun RowAction(
    text: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    @DrawableRes icon: Int? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (filled) Palette.GreenTint else Palette.Card,
        border = BorderStroke(1.5.dp, if (filled) Palette.GreenTint else Palette.Green),
        modifier = Modifier.heightIn(min = 38.dp).semantics { role = Role.Button },
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            leading?.invoke()
            if (icon != null) AppIcon(icon, Palette.Green, size = 15.dp)
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = if (filled) Palette.GreenDeep else Palette.Green,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ModalCard(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0.45f) }
        Column(
            Modifier.padding(horizontal = 22.dp).widthIn(max = 420.dp).fillMaxWidth()
                .background(Palette.Card, RoundedCornerShape(26.dp)).padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Palette.Green, height: Dp = 9.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "progress")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(Palette.Track)) {
        if (animated > 0f) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(animated).clip(CircleShape).background(color))
        }
    }
}

@get:DrawableRes
val Equipment.icon: Int
    get() = when (this) {
        Equipment.DUMBBELL -> R.drawable.ic_dumbbell
        Equipment.BAND -> R.drawable.ic_band
    }

/** Joined segments of equal width. [options] pairs a value with its label. */
@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: (T) -> Int? = { null },
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Palette.Neutral).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val content = if (isSelected) Color.White else Palette.Ink
            Row(
                Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) Palette.InkSoft else Color.Transparent)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(value) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            ) {
                icon(value)?.let { AppIcon(it, content, size = 20.dp) }
                Text(label, style = MaterialTheme.typography.titleMedium, color = content, maxLines = 1)
            }
        }
    }
}

/** A single-choice row of pills; [options] pairs a value with its label. */
@Composable
fun <T> FilterPills(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) -> ChoicePill(label, value == selected, { onSelect(value) }) }
    }
}

@Composable
fun ChoicePill(label: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) Palette.Green else Palette.Card,
        border = BorderStroke(1.dp, if (isSelected) Palette.Green else Color(0xFFD9D5CB)),
        modifier = modifier.heightIn(min = 38.dp).semantics { selected = isSelected },
    ) {
        Box(Modifier.padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) Color.White else Palette.Ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun IconTile(@DrawableRes icon: Int, background: Color, tint: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) { AppIcon(icon, tint, size = size * 0.58f) }
}

@Composable
fun RowDivider(startIndent: Dp = 0.dp) {
    Box(Modifier.padding(start = startIndent).fillMaxWidth().height(1.dp).background(Palette.Line))
}

@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, minusLabel: String, plusLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircleButton(R.drawable.ic_remove, minusLabel, onMinus)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(76.dp),
        )
        CircleButton(R.drawable.ic_add, plusLabel, onPlus)
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.height(height))

fun Modifier.rowClick(label: String, onClick: () -> Unit) =
    clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
