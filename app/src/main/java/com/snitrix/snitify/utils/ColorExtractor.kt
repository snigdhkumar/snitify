package com.snitrix.snitify.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ColorExtractor {

    private val DefaultColor = Color(0xFF2C241E)

    suspend fun extractDominantColor(context: Context, coverModel: Any?): Color {
        if (coverModel == null) return DefaultColor

        return try {
            val request = ImageRequest.Builder(context)
                .data(coverModel)
                .allowHardware(false)
                .build()

            val result = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
            val bitmap = (result as? BitmapDrawable)?.bitmap ?: return DefaultColor

            withContext(Dispatchers.Default) {
                val palette = Palette.from(bitmap)
                    .maximumColorCount(16)
                    .generate()

                val swatch = palette.dominantSwatch
                    ?: palette.vibrantSwatch
                    ?: palette.mutedSwatch
                    ?: palette.darkVibrantSwatch
                    ?: palette.darkMutedSwatch

                if (swatch != null) {
                    var rgb = swatch.rgb
                    val hsl = FloatArray(3)
                    ColorUtils.colorToHSL(rgb, hsl)

                    // Clamp lightness between 0.15 and 0.40 for ideal Spotify-style dark gradients
                    if (hsl[2] > 0.40f) {
                        hsl[2] = 0.35f
                        rgb = ColorUtils.HSLToColor(hsl)
                    } else if (hsl[2] < 0.12f) {
                        hsl[2] = 0.18f
                        rgb = ColorUtils.HSLToColor(hsl)
                    }

                    Color(rgb)
                } else {
                    DefaultColor
                }
            }
        } catch (e: Exception) {
            DefaultColor
        }
    }
}

@Composable
fun rememberDominantColor(coverModel: Any?): Color {
    val context = LocalContext.current
    var dominantColor by remember(coverModel) { mutableStateOf(Color(0xFF2C241E)) }

    LaunchedEffect(coverModel) {
        val color = ColorExtractor.extractDominantColor(context, coverModel)
        dominantColor = color
    }

    return dominantColor
}
