package com.snitrix.snitify.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import coil.size.Scale
import com.snitrix.snitify.R

/**
 * Universal Spotify-style image loader with animated shimmer skeleton.
 * Displays a Spotify linear-gradient shimmer placeholder while the image is loading
 * or while the cover URL is being resolved, and seamlessly displays the image on success.
 */
@Composable
fun SpotifyAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = RoundedCornerShape(8.dp),
    fallbackIconRes: Int? = R.drawable.encore_icon_track_24,
    errorContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    val isUnresolved = when (model) {
        null -> true
        is String -> model.isBlank() || model == "null" || model == "defaultthumbnail"
        else -> false
    }
    val imageRequest = remember(model, context) {
        if (isUnresolved || model is ImageRequest) {
            model
        } else {
            ImageRequest.Builder(context)
                .data(model)
                .scale(Scale.FILL)
                .crossfade(150)
                .build()
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF222222))
    ) {
        if (isUnresolved) {
            // Unresolved or blank: show animated shimmer skeleton
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shimmerBackground(shape)
            )
        } else {
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = contentScale,
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmerBackground(shape)
                    )
                },
                error = {
                    if (errorContent != null) {
                        errorContent()
                    } else if (fallbackIconRes != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF282828)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = fallbackIconRes),
                                contentDescription = contentDescription,
                                tint = Color(0xFFA7A7A7),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF282828))
                        )
                    }
                },
                success = {
                    SubcomposeAsyncImageContent(
                        modifier = Modifier.fillMaxSize()
                    )
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
