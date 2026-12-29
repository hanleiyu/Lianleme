package com.lianleme.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lianleme.app.R
import com.lianleme.app.ui.figure.FigureCanvas
import com.lianleme.app.ui.figure.PoseAnimation
import com.lianleme.app.ui.figure.PoseLibrary
import com.lianleme.app.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

const val FRAME_MILLIS = 900
private const val FADE_MILLIS = 260

/**
 * Reads `assets/exercises/<exercise_id>/frame_<n>.jpg`. Adding the folder is all an exercise needs;
 * until then it shows the drawn figure, or a plain card when there is no drawing either.
 */
object ExerciseFrames {
    private val framePattern = Regex("""frame_(\d+)\.(jpg|jpeg|png|webp)""", RegexOption.IGNORE_CASE)
    private val cache = object : LruCache<String, List<ImageBitmap>>(48 * 1024) {
        override fun sizeOf(key: String, value: List<ImageBitmap>) =
            value.sumOf { it.width * it.height * 4 / 1024 }.coerceAtLeast(1)
    }

    fun orderedFrameNames(files: List<String>): List<String> =
        files.mapNotNull { name -> framePattern.matchEntire(name)?.let { it.groupValues[1].toInt() to name } }
            .sortedBy { it.first }
            .map { it.second }

    fun cached(exerciseId: String, thumbnail: Boolean): List<ImageBitmap>? = cache[key(exerciseId, thumbnail)]

    suspend fun load(context: Context, exerciseId: String, thumbnail: Boolean): List<ImageBitmap> =
        cached(exerciseId, thumbnail) ?: withContext(Dispatchers.IO) {
            val folder = "exercises/$exerciseId"
            val names = orderedFrameNames(context.assets.list(folder).orEmpty().toList())
            // The second frame is the peak of the movement, which reads best as a still.
            val wanted = if (thumbnail) listOfNotNull(names.getOrNull(1) ?: names.firstOrNull()) else names
            wanted.mapNotNull { decode(context, "$folder/$it", if (thumbnail) 200 else 1080) }
                .also { cache.put(key(exerciseId, thumbnail), it) }
        }

    private fun key(exerciseId: String, thumbnail: Boolean) = "$exerciseId/$thumbnail"

    private fun decode(context: Context, path: String, targetWidth: Int): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
    }
}

@Composable
private fun rememberFrames(exerciseId: String, thumbnail: Boolean): List<ImageBitmap>? {
    val context = LocalContext.current
    val frames by produceState(ExerciseFrames.cached(exerciseId, thumbnail), exerciseId, thumbnail) {
        value = ExerciseFrames.cached(exerciseId, thumbnail)
            ?: ExerciseFrames.load(context, exerciseId, thumbnail)
    }
    return frames
}

/** Looping 3:4 demonstration: photo frames when installed, otherwise a placeholder. */
@Composable
fun ExerciseAnimation(exerciseId: String, modifier: Modifier = Modifier, playing: Boolean = true) = key(exerciseId) {
    val frames = rememberFrames(exerciseId, thumbnail = false)
    when {
        frames == null -> Box(modifier)
        frames.isEmpty() -> PoseLibrary[exerciseId]?.let { FigureAnimation(it, modifier, playing) } ?: PlaceholderCard(modifier)
        else -> FrameLoop(frames, modifier, playing)
    }
}

/** False while only the placeholder card can be shown. */
@Composable
fun hasDemonstration(exerciseId: String): Boolean =
    PoseLibrary[exerciseId] != null || !rememberFrames(exerciseId, thumbnail = false).isNullOrEmpty()

@Composable
private fun FrameLoop(frames: List<ImageBitmap>, modifier: Modifier, playing: Boolean) {
    var index by remember { mutableIntStateOf(0) }
    var previous by remember { mutableIntStateOf(0) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(playing) {
        fade.snapTo(1f)
        while (playing && frames.size > 1) {
            delay(FRAME_MILLIS.toLong() - FADE_MILLIS)
            fade.snapTo(0f)
            previous = index
            index = (index + 1) % frames.size
            fade.animateTo(1f, tween(FADE_MILLIS))
        }
    }
    // The old frame stays opaque underneath. Fading both would let the page show through.
    Box(modifier) {
        Image(frames[previous], null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Image(
            frames[index],
            null,
            Modifier.fillMaxSize().graphicsLayer { alpha = fade.value },
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun FigureAnimation(animation: PoseAnimation, modifier: Modifier, playing: Boolean) {
    if (!playing) {
        FigureCanvas(animation, modifier) { 1f }
        return
    }
    val progress = rememberInfiniteTransition("figure").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = InfiniteRepeatableSpec(tween(FRAME_MILLIS, 150, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pose",
    )
    FigureCanvas(animation, modifier) { progress.value }
}

@Composable
fun ExerciseThumbnail(exerciseId: String, modifier: Modifier = Modifier) = key(exerciseId) {
    val frame = rememberFrames(exerciseId, thumbnail = true)
    when {
        frame == null -> Box(modifier)
        frame.isEmpty() -> PoseLibrary[exerciseId]?.let { FigureCanvas(it, modifier) { 1f } } ?: PlaceholderCard(modifier, compact = true)
        else -> Image(frame.first(), null, modifier, contentScale = ContentScale.Crop)
    }
}

/** Stands in for photos that have not been added yet. Only band exercises lack a drawing. */
@Composable
private fun PlaceholderCard(modifier: Modifier, compact: Boolean = false) = Column(
    modifier.background(Palette.GreenTint),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
) {
    AppIcon(R.drawable.ic_band, Palette.Green, size = if (compact) 30.dp else 84.dp)
    if (!compact) Text("示范图准备中", style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
}
