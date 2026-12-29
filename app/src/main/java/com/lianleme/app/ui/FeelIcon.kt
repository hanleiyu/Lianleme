package com.lianleme.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.lianleme.app.R
import com.lianleme.app.domain.Feel
import com.lianleme.app.ui.theme.Palette

private class FeelArt(
    @param:DrawableRes val base: Int,
    val color: Color,
    @param:DrawableRes val accent: Int? = null,
    val accentOnGreen: Color = Color.Unspecified,
)

private val Feel.art: FeelArt
    get() = when (this) {
        Feel.EASY -> FeelArt(R.drawable.ic_feel_easy, Palette.Green, R.drawable.ic_feel_easy_spark)
        Feel.RIGHT -> FeelArt(R.drawable.ic_feel_right, Palette.Green)
        // The blue drop disappears on green, so a selected card lightens it.
        Feel.TIRED -> FeelArt(R.drawable.ic_feel_tired, Palette.Amber, R.drawable.ic_feel_tired_drop, Palette.BlueTint)
    }

/** The face or thumb is recolored by state; the small spark or drop on top keeps its own color. */
@Composable
fun FeelIcon(feel: Feel, size: Dp, onGreen: Boolean = false) {
    val art = feel.art
    Box {
        AppIcon(art.base, if (onGreen) Color.White else art.color, size = size)
        art.accent?.let { AppIcon(it, if (onGreen) art.accentOnGreen else Color.Unspecified, size = size) }
    }
}
