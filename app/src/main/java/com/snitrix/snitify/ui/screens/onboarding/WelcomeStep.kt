package com.snitrix.snitify.ui.screens.onboarding

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.snitrix.snitify.R
import com.snitrix.snitify.data.sync.CloudAuthState
import com.snitrix.snitify.data.sync.CloudSyncProvider
import com.snitrix.snitify.ui.theme.AppDimens
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

private val SnitifyCtaStart = Color(0xFF4DF290)
private val SnitifyCtaMid = Color(0xFF1DB954)
private val SnitifyCtaEnd = Color(0xFF0BA04A)
private val DarkInk = Color(0xFF1E1C14)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeStep(
    onGetStartedClick: () -> Unit,
    onGoogleSignedIn: () -> Unit = onGetStartedClick,
    onSkipClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloudClient = CloudSyncProvider.client
    val isCloudConfigured = cloudClient.isConfigured
    val authState by cloudClient.authState.collectAsState()
    var isSignInInFlight by remember { mutableStateOf(false) }
    val isSigningIn = isSignInInFlight || authState is CloudAuthState.SigningIn

    val appColors = LocalAppThemeColors.current
    val isLight = appColors.isLight

    val bgColor = if (isLight) Color(0xFFFFF9ED) else appColors.background
    val headlineColor = if (isLight) Color(0xFF1E1C14) else appColors.onBackground
    val subcopyColor = if (isLight) Color(0xFF3F4A3B) else appColors.onSurfaceVariant
    val kickerColor = if (isLight) Color(0xCC3F4A3B) else Color(0xFFE2B43B)
    val brandNoteColor = if (isLight) Color(0xFF1E1C14) else Color(0xFFF8C93E)

    val ctaInteraction = remember { MutableInteractionSource() }
    val ctaPressed by ctaInteraction.collectIsPressedAsState()
    val ctaScale by animateFloatAsState(
        targetValue = if (ctaPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "cta_squircle_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // Light mode feathered ambient corner & side gradients; dark mode stays clean & simple
        if (isLight) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Top-right warm glow
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xB3FBE08A),
                        0.55f to Color(0x52F9E7B2),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.85f, h * 0.10f),
                        radius = h * 0.48f
                    )
                )
                // Mid-right soft ambient circle
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0x85FBE397),
                        0.70f to Color(0x2EFBF0CC),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.93f, h * 0.47f),
                        radius = w * 0.25f
                    ),
                    radius = w * 0.25f,
                    center = Offset(w * 0.93f, h * 0.47f)
                )
                // Bottom-left warm corner glow
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xB8FBD665),
                        0.58f to Color(0x47FAE5A2),
                        1.0f to Color.Transparent,
                        center = Offset(0f, h),
                        radius = h * 0.45f
                    )
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val minRootHeight = maxHeight
            val isCompactWelcome = maxHeight < 680.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // ── Top-Left Snitify Split-Flag Musical Note Monogram ────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SnitifySplitNoteMonogram(
                        color = brandNoteColor,
                        modifier = Modifier.size(width = 24.dp, height = 26.dp)
                    )
                }

                // ── Hero Stage: Proportional Scaling across screen heights/widths ──
                val stageTargetHeight = if (isCompactWelcome) 220.dp else (minRootHeight * 0.40f).coerceIn(240.dp, 340.dp)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stageTargetHeight),
                    contentAlignment = Alignment.Center
                ) {
                    val stageRef = minOf(maxWidth, maxHeight)
                    val s = (stageRef / 310.dp).coerceIn(0.68f, 1.15f)
                    val jellySize = 152.dp * s
                    val vinylSize = 118.dp * s
                    val headphonesW = 118.dp * s
                    val headphonesH = 108.dp * s

                    // Wide, soft elliptical cast shadow under Vinyl Record
                    SoftGroundShadow(
                        isLight = isLight,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 18.dp * s + vinylSize * 0.93f, end = 18.dp * s)
                            .size(width = 108.dp * s, height = 26.dp * s)
                    )

                    // Glossy 3D Vinyl Record peeking behind top-right
                    GlossyVinylIllustration(
                        isLight = isLight,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 18.dp * s, end = 12.dp * s)
                            .size(vinylSize)
                    )

                    // Wide, soft elliptical cast shadow under Headphones
                    SoftGroundShadow(
                        isLight = isLight,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 12.dp * s, bottom = 18.dp * s)
                            .size(width = 116.dp * s, height = 26.dp * s)
                    )

                    // Glossy Cream & Golden-Yellow Over-Ear Headphones resting bottom-left
                    GlossyHeadphonesIllustration(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp * s, bottom = 32.dp * s)
                            .size(width = headphonesW, height = headphonesH)
                    )

                    // Wide, soft elliptical cast shadow under Snitify Jelly Logo
                    SoftGroundShadow(
                        isLight = isLight,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = jellySize * 0.89f)
                            .size(width = 132.dp * s, height = 28.dp * s)
                    )

                    // Center Hero: Interactive Stretchable & Expandable Snitify Jelly SVG
                    InteractiveJellyLogo(
                        modifier = Modifier.size(jellySize)
                    )
                }

            // ── Lower Editorial Copy & Benefit Chips ─────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "SNITIFY",
                    color = kickerColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Music for\neveryone.",
                    color = headlineColor,
                    fontSize = 35.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 37.sp,
                    letterSpacing = (-1.1).sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Stream millions of songs ad-free, and download to listen anywhere.",
                    color = subcopyColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    BenefitChip(
                        iconRes = R.drawable.spotify_icon_headphones,
                        label = "Millions of songs",
                        isLight = isLight
                    )
                    BenefitChip(
                        iconRes = R.drawable.ic_ad_free,
                        label = "Ad-Free",
                        isLight = isLight
                    )
                    BenefitChip(
                        iconRes = R.drawable.spotify_icon_download_circle,
                        label = "Offline play",
                        isLight = isLight
                    )
                }
            }

            // ── Bottom CTAs: Google Sign-In + Skip (if Supabase configured) or original arrow CTA ──
            if (isCloudConfigured) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            isSignInInFlight = true
                            scope.launch {
                                cloudClient.signInWithGoogle(context)
                                    .onSuccess {
                                        Toast.makeText(context, "Signed in & synced", Toast.LENGTH_SHORT).show()
                                        // Keep spinner active until onboarding transitions away
                                        onGoogleSignedIn()
                                    }
                                    .onFailure { err ->
                                        isSignInInFlight = false
                                        if (err !is GetCredentialCancellationException) {
                                            Toast.makeText(
                                                context,
                                                "Sign-in failed: ${err.message}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                            }
                        },
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(32.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLight) Color(0xFF1E1C14) else Color.White,
                            contentColor = if (isLight) Color.White else Color.Black,
                            disabledContainerColor = appColors.surface,
                            disabledContentColor = appColors.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppDimens.PrimaryCtaMinHeight)
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = if (isLight) Color.White else Color.Black
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Signing in...",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp
                            )
                        } else {
                            GoogleLogoMark(modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CircularSp
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onGetStartedClick,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(32.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isLight) Color(0xFFD5CCB8) else appColors.divider
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = headlineColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppDimens.PrimaryCtaMinHeight)
                    ) {
                        Text(
                            text = "Skip for now",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CircularSp
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ctaContainerColor = if (isLight) appColors.primaryAccent else Color.White
                    val ctaContentColor = if (isLight) Color.White else Color.Black

                    val ctaCore: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .scale(ctaScale)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = RoundedCornerShape(15.dp),
                                    ambientColor = if (isLight) appColors.primaryAccent.copy(alpha = 0.28f) else Color(0x33FFFFFF),
                                    spotColor = if (isLight) appColors.primaryAccent.copy(alpha = 0.28f) else Color(0x33FFFFFF)
                                )
                                .clip(RoundedCornerShape(15.dp))
                                .background(ctaContainerColor)
                                .clickable(
                                    interactionSource = ctaInteraction,
                                    indication = null,
                                    onClick = onGetStartedClick
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(20.dp)) {
                                val path = Path().apply {
                                    moveTo(size.width * 0.36f, size.height * 0.22f)
                                    lineTo(size.width * 0.64f, size.height * 0.50f)
                                    lineTo(size.width * 0.36f, size.height * 0.78f)
                                }
                                drawPath(
                                    path = path,
                                    color = ctaContentColor,
                                    style = Stroke(
                                        width = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }

                    if (isLight) {
                        // Light mode outer rectangular/squircle cover around CTA
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = RoundedCornerShape(20.dp),
                                    ambientColor = Color(0x141E1C14),
                                    spotColor = Color(0x141E1C14)
                                )
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xEBFFFFFF),
                                            Color(0xD9F4EDE1)
                                        )
                                    )
                                )
                                .border(1.5.dp, Color(0xF2E8E2D6), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            ctaCore()
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(66.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ctaCore()
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SoftGroundShadow(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val peakColor = if (isLight) Color(0x2E1E1C14) else Color(0x88000000)
    val midColor = if (isLight) Color(0x121E1C14) else Color(0x38000000)
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.width / 2f
        val yScale = (size.height / size.width).coerceIn(0.12f, 0.45f)
        scale(scaleX = 1f, scaleY = yScale, pivot = center) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to peakColor,
                    0.50f to midColor,
                    1.0f to Color.Transparent,
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }
    }
}

@Composable
private fun BenefitChip(
    iconRes: Int,
    label: String,
    isLight: Boolean
) {
    val bg = if (isLight) Color(0xFFF4EDE1) else Color(0xFF1E1E21)
    val border = if (isLight) Color(0xFFE8E2D6) else Color(0x17FFFFFF)
    val textColor = if (isLight) Color(0xFF1E1C14) else Color(0xFFF5F3EF)
    val iconTint = if (isLight) Color(0xFF1E1C14) else Color(0xFFF8C93E)

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SnitifySplitNoteMonogram(
    color: Color,
    modifier: Modifier = Modifier
) {
    val flagPath = remember {
        PathParser().parsePathString(
            "M96 52C96 42 101 34 110 30L152 13C161 9 170 16 170 26V33C170 41 165 49 157 52L114 69C107 72 101 77 97 83C96.3 84 96 83.4 96 82.2V52Z"
        ).toPath()
    }
    val stemPath = remember {
        PathParser().parsePathString(
            "M96 98C96 91 100 85 106 82L115 78C120 76 126 79 126 85V148C126 173 106 193 81 193C56 193 36 173 36 149C36 125 56 106 81 106C86.5 106 91.8 107 96 109V98Z"
        ).toPath()
    }
    Canvas(modifier = modifier) {
        scale(scaleX = size.width / 200f, scaleY = size.height / 205f, pivot = Offset.Zero) {
            drawPath(flagPath, color = color)
            drawPath(stemPath, color = color)
        }
    }
}

@Composable
private fun GlossyVinylIllustration(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 128f
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            val center = Offset(64f, 64f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to Color(0xFF484B54),
                    0.48f to Color(0xFF222328),
                    0.86f to Color(0xFF121316),
                    1.00f to Color(0xFF090A0C),
                    center = Offset(45f, 36f),
                    radius = 94f
                ),
                radius = 56f,
                center = center
            )
            drawCircle(Color.White.copy(alpha = 0.16f), radius = 55.2f, center = center, style = Stroke(1.2f))
            drawCircle(Color.White.copy(alpha = 0.09f), radius = 47f, center = center, style = Stroke(1f))
            drawCircle(Color.White.copy(alpha = 0.07f), radius = 40f, center = center, style = Stroke(1f))
            drawCircle(Color.White.copy(alpha = 0.08f), radius = 33f, center = center, style = Stroke(1f))

            val topSheen = Path().apply {
                moveTo(24f, 38f)
                cubicTo(34f, 20f, 55f, 12f, 76f, 15f)
            }
            drawPath(topSheen, color = Color.White.copy(alpha = 0.22f), style = Stroke(4.5f, cap = StrokeCap.Round))

            val bottomSheen = Path().apply {
                moveTo(98f, 98f)
                cubicTo(88f, 109f, 74f, 114f, 58f, 113f)
            }
            drawPath(bottomSheen, color = Color.White.copy(alpha = 0.12f), style = Stroke(3.5f, cap = StrokeCap.Round))

            // Golden center label
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to Color(0xFFFFE478),
                    0.65f to Color(0xFFF7C231),
                    1.00f to Color(0xFFD99B16),
                    center = Offset(58f, 56f),
                    radius = 28f
                ),
                radius = 20f,
                center = center
            )
            drawCircle(Color.White.copy(alpha = 0.35f), radius = 19.5f, center = center, style = Stroke(1f))
            drawCircle(if (isLight) Color(0xFF16181D) else Color(0xFF111112), radius = 5.5f, center = center)
        }
    }
}

@Composable
private fun GlossyHeadphonesIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        scale(scaleX = size.width / 132f, scaleY = size.height / 120f, pivot = Offset.Zero) {
            rotate(degrees = -13f, pivot = Offset(66f, 60f)) {
                val band = Path().apply {
                    moveTo(27f, 72f)
                    cubicTo(27f, 36f, 45f, 16f, 66f, 16f)
                    cubicTo(87f, 16f, 105f, 36f, 105f, 72f)
                }
                drawPath(
                    path = band,
                    brush = Brush.linearGradient(
                        0.00f to Color.White,
                        0.55f to Color(0xFFF1EDE2),
                        1.00f to Color(0xFFD8D2C5),
                        start = Offset(25f, 15f),
                        end = Offset(105f, 80f)
                    ),
                    style = Stroke(width = 12f, cap = StrokeCap.Round)
                )
                val bandSpec = Path().apply {
                    moveTo(36f, 44f)
                    cubicTo(44f, 27f, 55f, 21f, 67f, 21f)
                }
                drawPath(
                    path = bandSpec,
                    color = Color.White.copy(alpha = 0.90f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                val shellBrush = Brush.linearGradient(
                    0.00f to Color.White,
                    0.70f to Color(0xFFEFEBE0),
                    1.00f to Color(0xFFD4CEC0),
                    start = Offset.Zero,
                    end = Offset(120f, 120f)
                )
                val padBrush = Brush.linearGradient(
                    0.00f to Color(0xFFFFE068),
                    0.58f to Color(0xFFF6BE2A),
                    1.00f to Color(0xFFD69412),
                    start = Offset.Zero,
                    end = Offset(120f, 120f)
                )
                // Left ear cup
                drawRoundRect(shellBrush, topLeft = Offset(13f, 59f), size = Size(23f, 43f), cornerRadius = CornerRadius(11.5f, 11.5f))
                drawRoundRect(Color.White.copy(alpha = 0.72f), topLeft = Offset(17f, 64f), size = Size(6f, 22f), cornerRadius = CornerRadius(3f, 3f))
                drawRoundRect(padBrush, topLeft = Offset(29f, 61f), size = Size(15f, 39f), cornerRadius = CornerRadius(7.5f, 7.5f))
                // Right ear cup
                drawRoundRect(shellBrush, topLeft = Offset(96f, 59f), size = Size(22f, 42f), cornerRadius = CornerRadius(11f, 11f))
                drawRoundRect(padBrush, topLeft = Offset(87f, 61f), size = Size(15f, 38f), cornerRadius = CornerRadius(7.5f, 7.5f))
                drawRoundRect(Color(0x8CFFF2B2), topLeft = Offset(91f, 66f), size = Size(4.5f, 20f), cornerRadius = CornerRadius(2.2f, 2.2f))
            }
        }
    }
}

@Composable
internal fun GoogleLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 24f
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            drawPath(
                path = PathParser().parsePathString(
                    "M21.8,12.23c0,-0.68 -0.06,-1.36 -0.18,-2.02H12v3.83h5.51a4.72,4.72 0,0 1,-2.04 3.1v2.57h3.3c1.93,-1.78 3.03,-4.4 3.03,-7.48z"
                ).toPath(),
                color = Color(0xFF4285F4)
            )
            drawPath(
                path = PathParser().parsePathString(
                    "M12,22c2.76,0 5.08,-0.91 6.77,-2.47l-3.3,-2.57c-0.91,0.62 -2.09,0.98 -3.47,0.98 -2.67,0 -4.93,-1.8 -5.74,-4.22H2.85v2.65A10,10 0,0 0,12 22z"
                ).toPath(),
                color = Color(0xFF34A853)
            )
            drawPath(
                path = PathParser().parsePathString(
                    "M6.26,13.72a6,6 0,0 1,0 -3.44V7.63H2.85a10,10 0,0 0,0 8.74l3.41,-2.65z"
                ).toPath(),
                color = Color(0xFFFBBC05)
            )
            drawPath(
                path = PathParser().parsePathString(
                    "M12,6.06c1.5,0 2.85,0.52 3.91,1.53l2.93,-2.93C17.07,2.99 14.76,2 12,2a10,10 0,0 0,-9.15 5.63l3.41,2.65C7.07,7.86 9.33,6.06 12,6.06z"
                ).toPath(),
                color = Color(0xFFEA4335)
            )
        }
    }
}

/**
 * Interactive viscoelastic Snitify Jelly vector logo:
 * - Uses pointerInput/awaitEachGesture and consumes all pointer events so parent
 *   verticalScroll cannot steal vertical drags or cancel the bounce.
 * - Drag/pull in any direction to stretch with volume-preserving perpendicular squash.
 * - Hold still to plumply expand.
 * - Release to smoothly wobble back with secondary inertia on the inner musical note.
 */
@Composable
private fun InteractiveJellyLogo(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val maxPullPx = with(density) { 58.dp.toPx() }
    val dampScalePx = with(density) { 88.dp.toPx() }

    var dragging by remember { mutableStateOf(false) }
    var startX by remember { mutableFloatStateOf(0f) }
    var startY by remember { mutableFloatStateOf(0f) }
    var holdStartMs by remember { mutableLongStateOf(0L) }

    var targetPx by remember { mutableFloatStateOf(0f) }
    var targetPy by remember { mutableFloatStateOf(0f) }
    var targetEx by remember { mutableFloatStateOf(0f) }

    var px by remember { mutableFloatStateOf(0f) }
    var py by remember { mutableFloatStateOf(0f) }
    var ex by remember { mutableFloatStateOf(0f) }
    var nx by remember { mutableFloatStateOf(0f) }
    var ny by remember { mutableFloatStateOf(0f) }
    var floatY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var vx = 0f
        var vy = 0f
        var vex = 0f
        var nvx = 0f
        var nvy = 0f
        var prevNanos = 0L
        var phase = 0f

        while (true) {
            withFrameNanos { nanos ->
                if (prevNanos == 0L) prevNanos = nanos
                val dt = ((nanos - prevNanos) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                prevNanos = nanos
                phase += dt * 1.5f

                val k = if (dragging) 200f else 48f
                val d = if (dragging) 22f else 4.8f

                vx += (k * (targetPx - px) - d * vx) * dt
                vy += (k * (targetPy - py) - d * vy) * dt
                px += vx * dt
                py += vy * dt

                if (dragging && hypot(targetPx, targetPy) < 4f) {
                    val heldSec = (System.currentTimeMillis() - holdStartMs) / 1000f
                    targetEx = (0.14f + heldSec * 0.22f).coerceAtMost(0.32f)
                }

                val kEx = if (dragging) 120f else 44f
                val dEx = if (dragging) 16f else 4.6f
                vex += (kEx * (targetEx - ex) - dEx * vex) * dt
                ex += vex * dt

                val nk = 64f
                val nd = 6.2f
                nvx += (nk * (px * 0.18f - nx) - nd * nvx) * dt
                nvy += (nk * (py * 0.18f - ny) - nd * nvy) * dt
                nx += nvx * dt
                ny += nvy * dt

                floatY = if (dragging) 0f else sin(phase) * with(density) { 4.dp.toPx() }
            }
        }
    }

    val jellyBodyPath = remember {
        PathParser().parsePathString(
            "M100 12C155 12 186 43 186 98C186 153 155 184 100 184C45 184 14 153 14 98C14 43 45 12 100 12Z"
        ).toPath()
    }
    val jellyRimPath = remember {
        PathParser().parsePathString(
            "M100 13.5C154 13.5 184.5 44 184.5 98C184.5 152 154 182.5 100 182.5C46 182.5 15.5 152 15.5 98C15.5 44 46 13.5 100 13.5Z"
        ).toPath()
    }
    val noteFlagPath = remember {
        PathParser().parsePathString(
            "M96 63.5C96 57.5 99.6 52.2 105.2 50L132.5 39.2C138.4 36.8 144.8 41.2 144.8 47.6V52.4C144.8 57.8 141.5 62.6 136.5 64.5L108.2 75.5C103.4 77.4 99.2 80.5 96.6 84.3C96.2 84.9 96 84.5 96 83.8V63.5Z"
        ).toPath()
    }
    val noteStemPath = remember {
        PathParser().parsePathString(
            "M96 93.5C96 89.2 98.5 85.3 102.4 83.6L108.5 80.9C111.7 79.5 115.2 81.8 115.2 85.3V126.5C115.2 142.8 102.2 156 86 156C70.2 156 57.5 143.4 57.5 127.8C57.5 112.2 70.2 99.6 86 99.6C89.6 99.6 93 100.3 96 101.5V93.5Z"
        ).toPath()
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                dragging = true
                startX = down.position.x
                startY = down.position.y
                holdStartMs = System.currentTimeMillis()
                targetEx = 0.16f

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) {
                        dragging = false
                        targetPx = 0f
                        targetPy = 0f
                        targetEx = 0f
                        break
                    }
                    change.consume()
                    val dx = change.position.x - startX
                    val dy = change.position.y - startY
                    val dist = hypot(dx, dy)
                    if (dist > 0.5f) {
                        val damped = maxPullPx * tanh(dist / dampScalePx)
                        targetPx = (dx / dist) * damped
                        targetPy = (dy / dist) * damped
                    } else {
                        targetPx = 0f
                        targetPy = 0f
                    }
                    val heldSec = (System.currentTimeMillis() - holdStartMs) / 1000f
                    targetEx = (0.12f + heldSec * 0.16f).coerceAtMost(0.30f)
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(136.dp)) {
            val s = size.minDimension / 200f
            val pullMag = hypot(px, py)
            val baseScale = 1f + ex
            val center = Offset(size.width / 2f, size.height / 2f)

            translate(left = px, top = py + floatY) {
                if (pullMag > 0.25f) {
                    val deg = (atan2(py, px) * 180.0 / PI).toFloat()
                    val stretch = 1f + (pullMag / maxPullPx) * 0.34f
                    val squash = 1f / stretch.pow(0.68f)
                    rotate(degrees = deg, pivot = center) {
                        scale(scaleX = stretch * baseScale, scaleY = squash * baseScale, pivot = center) {
                            rotate(degrees = -deg, pivot = center) {
                                drawJellyVector(
                                    s = s,
                                    jellyBodyPath = jellyBodyPath,
                                    jellyRimPath = jellyRimPath,
                                    noteFlagPath = noteFlagPath,
                                    noteStemPath = noteStemPath,
                                    noteOffsetX = nx / s,
                                    noteOffsetY = ny / s,
                                    noteExtraScale = 1f + ex * 0.18f
                                )
                            }
                        }
                    }
                } else {
                    scale(scaleX = baseScale, scaleY = baseScale, pivot = center) {
                        drawJellyVector(
                            s = s,
                            jellyBodyPath = jellyBodyPath,
                            jellyRimPath = jellyRimPath,
                            noteFlagPath = noteFlagPath,
                            noteStemPath = noteStemPath,
                            noteOffsetX = nx / s,
                            noteOffsetY = ny / s,
                            noteExtraScale = 1f + ex * 0.18f
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawJellyVector(
    s: Float,
    jellyBodyPath: Path,
    jellyRimPath: Path,
    noteFlagPath: Path,
    noteStemPath: Path,
    noteOffsetX: Float,
    noteOffsetY: Float,
    noteExtraScale: Float
) {
    scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
        drawPath(
            path = jellyBodyPath,
            brush = Brush.radialGradient(
                0.00f to Color(0xFF8EFFB5),
                0.22f to Color(0xFF4DF290),
                0.56f to Color(0xFF1BD66A),
                0.86f to Color(0xFF0BA04A),
                1.00f to Color(0xFF077A38),
                center = Offset(64f, 48f),
                radius = 150f
            )
        )

        drawPath(
            path = jellyBodyPath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0x9487FFB0), Color.Transparent),
                center = Offset(52f, 168f),
                radius = 96f
            )
        )

        drawPath(
            path = jellyRimPath,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = 2f)
        )

        val topSpec = Path().apply {
            moveTo(36f, 62f)
            cubicTo(42f, 40f, 60f, 27f, 83f, 24f)
        }
        drawPath(
            path = topSpec,
            color = Color.White.copy(alpha = 0.88f),
            style = Stroke(width = 7.5f, cap = StrokeCap.Round)
        )
        rotate(degrees = -8f, pivot = Offset(97f, 24f)) {
            drawOval(
                color = Color.White.copy(alpha = 0.86f),
                topLeft = Offset(90.5f, 20.8f),
                size = Size(13f, 6.4f)
            )
        }

        val bottomSpec = Path().apply {
            moveTo(126f, 170f)
            cubicTo(147f, 164f, 162f, 149f, 169f, 130f)
        }
        drawPath(
            path = bottomSpec,
            color = Color.White.copy(alpha = 0.42f),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )

        drawCircle(Color.White.copy(alpha = 0.22f), radius = 5f, center = Offset(43f, 76f))
        drawCircle(Color.White.copy(alpha = 0.50f), radius = 5f, center = Offset(43f, 76f), style = Stroke(1.1f))
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.4f, center = Offset(41.5f, 74.5f))
        drawCircle(Color.White.copy(alpha = 0.24f), radius = 2.8f, center = Offset(53f, 87f))
        drawCircle(Color.White.copy(alpha = 0.20f), radius = 3.4f, center = Offset(158f, 89f))
        drawCircle(Color.White.copy(alpha = 0.80f), radius = 1f, center = Offset(157f, 88f))
        drawCircle(Color.White.copy(alpha = 0.20f), radius = 5.5f, center = Offset(152f, 138f))
        drawCircle(Color.White.copy(alpha = 0.52f), radius = 5.5f, center = Offset(152f, 138f), style = Stroke(1.1f))
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.6f, center = Offset(150.3f, 136.3f))
        drawCircle(Color.White.copy(alpha = 0.24f), radius = 3.1f, center = Offset(141f, 151f))
        drawCircle(Color.White.copy(alpha = 0.55f), radius = 2.2f, center = Offset(167f, 133f))

        translate(left = noteOffsetX, top = noteOffsetY) {
            scale(scaleX = noteExtraScale, scaleY = noteExtraScale, pivot = Offset(100f, 98f)) {
                val noteBrush = Brush.linearGradient(
                    0.00f to Color.White,
                    0.68f to Color(0xFFF2FFF7),
                    1.00f to Color(0xFFDCFCE9),
                    start = Offset(65f, 44f),
                    end = Offset(128f, 152f)
                )
                translate(left = 2f, top = 6f) {
                    drawPath(noteFlagPath, color = Color(0x45045927))
                    drawPath(noteStemPath, color = Color(0x45045927))
                }
                drawPath(noteFlagPath, brush = noteBrush)
                drawPath(noteStemPath, brush = noteBrush)
                val noteGlint = Path().apply {
                    moveTo(68f, 122f)
                    cubicTo(69.5f, 114.5f, 75.5f, 109.5f, 83f, 108.5f)
                }
                drawPath(
                    path = noteGlint,
                    color = Color.White.copy(alpha = 0.90f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }
        }
    }
}
