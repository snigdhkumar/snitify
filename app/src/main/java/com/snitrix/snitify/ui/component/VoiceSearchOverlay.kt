package com.snitrix.snitify.ui.component

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.snitrix.snitify.R
import com.snitrix.snitify.ui.theme.CircularSp
import com.snitrix.snitify.ui.theme.LocalAppThemeColors

@Composable
fun VoiceSearchOverlay(
    onResult: (query: String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val appColors = LocalAppThemeColors.current

    var isListening by remember { mutableStateOf(false) }
    var liveTranscript by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("Listening...") }
    var rmsLevel by remember { mutableFloatStateOf(0f) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val speechRecognizer = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    fun startListening() {
        if (speechRecognizer == null) {
            statusMessage = "Speech recognition unavailable on this device"
            isListening = false
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
        liveTranscript = ""
        statusMessage = "Listening..."
        isListening = true
        runCatching { speechRecognizer.startListening(intent) }
            .onFailure {
                isListening = false
                statusMessage = "Tap the mic to try again"
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            startListening()
        } else {
            statusMessage = "Microphone permission is required for voice search"
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusMessage = "Listening..."
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                rmsLevel = 0f
            }

            override fun onError(error: Int) {
                isListening = false
                rmsLevel = 0f
                val partial = liveTranscript.trim()
                if (partial.isNotEmpty() &&
                    (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)
                ) {
                    onResult(partial)
                    return
                }
                statusMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap mic to try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                    else -> "Tap the mic to try again"
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                rmsLevel = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalQuery = matches?.firstOrNull()?.trim().orEmpty().ifBlank { liveTranscript.trim() }
                if (finalQuery.isNotEmpty()) {
                    onResult(finalQuery)
                } else {
                    statusMessage = "Didn't catch that. Tap mic to try again."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    liveTranscript = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        onDispose {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasAudioPermission) {
            startListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val crimson = Color(0xFFE11233)
    val bgColor = if (appColors.isLight) appColors.background else Color(0xFF0F0F10)
    val headingColor = if (appColors.isLight) appColors.onBackground else Color(0xFFE8E8EA)
    val hintColor = if (appColors.isLight) appColors.onSurfaceVariant else Color.White.copy(alpha = 0.55f)
    val faceStrokeColor = if (appColors.isLight) appColors.onBackground.copy(alpha = 0.72f) else Color(0xFFA4A4AA)
    val waveColor = if (appColors.isLight) appColors.onBackground.copy(alpha = 0.55f) else Color(0xFFA6A6AC)

    val infiniteTransition = rememberInfiniteTransition(label = "voice_search_anim")
    val ripple1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple1"
    )
    val ripple2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, delayMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple2"
    )
    val ripple3 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, delayMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple3"
    )
    val micBreathe by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_breathe"
    )
    val headSwayAngle by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "head_sway"
    )
    val browLiftY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -2.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brow_lift"
    )
    val eyeScaleY by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 4600
                1f at 0
                1f at 4200
                0.12f at 4400
                1f at 4600
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_blink"
    )
    val mouthCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouth_cycle"
    )
    val arc1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc1"
    )
    val arc2Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, delayMillis = 380, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc2"
    )

    val rmsScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (rmsLevel * 0.14f) else 1f,
        animationSpec = tween(100),
        label = "mic_rms_scale"
    )
    val mouthOpenAmount = if (isListening) {
        (0.25f + (rmsLevel * 0.75f).coerceAtLeast(mouthCycle * 0.65f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        // Subtle crimson bottom ambient glow behind active mic
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            crimson.copy(alpha = if (isListening) 0.16f else 0.05f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper-left Listening / Live Transcript Stage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 36.dp, start = 4.dp, end = 4.dp)
            ) {
                Text(
                    text = liveTranscript.ifBlank { statusMessage },
                    color = headingColor,
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = CircularSp
                )
            }

            // Lower-center "Try saying" prompt suggestion
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Try saying",
                    color = hintColor,
                    fontSize = 15.5.sp,
                    fontStyle = FontStyle.Italic,
                    fontFamily = CircularSp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "\"Play workout music\"",
                    color = headingColor.copy(alpha = 0.78f),
                    fontSize = 17.5.sp,
                    fontStyle = FontStyle.Italic,
                    fontFamily = CircularSp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onResult("workout music") }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // Bottom Stage: Pulsing Crimson Mic + Animated Speaking Face (matching voie_search.html)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .padding(bottom = 14.dp)
            ) {
                // Center: Crimson-Red Microphone Button with 3 Ripple Rings
                Box(
                    modifier = Modifier.align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    if (isListening) {
                        listOf(ripple1, ripple2, ripple3).forEachIndexed { idx, progress ->
                            val maxAlpha = when (idx) {
                                0 -> 0.52f
                                1 -> 0.36f
                                else -> 0.22f
                            }
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .scale(0.95f + progress * 0.97f)
                                    .alpha((1f - progress) * maxAlpha)
                                    .clip(CircleShape)
                                    .background(crimson)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .scale(if (isListening) micBreathe * rmsScale else 1f)
                            .clip(CircleShape)
                            .background(crimson)
                            .clickable {
                                if (!hasAudioPermission) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (isListening) {
                                    runCatching { speechRecognizer?.stopListening() }
                                    isListening = false
                                } else {
                                    startListening()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_mic),
                            contentDescription = "Voice search mic",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                // Bottom-Right: Minimalist Line-Art Speaking Face Illustration (160x165 viewport)
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(width = 142.dp, height = 146.dp)
                ) {
                    val sx = size.width / 160f
                    val sy = size.height / 165f
                    fun px(x: Float) = x * sx
                    fun py(y: Float) = y * sy

                    // Voice Sound Arcs Radiating Toward the Mic When Speaking
                    if (isListening) {
                        val a1Alpha = (1f - arc1Progress) * 0.72f
                        val a1Shift = -8f * arc1Progress
                        val arc1 = Path().apply {
                            moveTo(px(22f + a1Shift), py(86f))
                            cubicTo(
                                px(15f + a1Shift), py(95f),
                                px(15f + a1Shift), py(108f),
                                px(22f + a1Shift), py(117f)
                            )
                        }
                        drawPath(
                            path = arc1,
                            color = waveColor.copy(alpha = a1Alpha),
                            style = Stroke(width = 2.6f * sx, cap = StrokeCap.Round)
                        )

                        val a2Alpha = (1f - arc2Progress) * 0.50f
                        val a2Shift = -8f * arc2Progress
                        val arc2 = Path().apply {
                            moveTo(px(11f + a2Shift), py(80f))
                            cubicTo(
                                px(2f + a2Shift), py(93f),
                                px(2f + a2Shift), py(110f),
                                px(11f + a2Shift), py(123f)
                            )
                        }
                        drawPath(
                            path = arc2,
                            color = waveColor.copy(alpha = a2Alpha),
                            style = Stroke(width = 2.6f * sx, cap = StrokeCap.Round)
                        )
                    }

                    // Main Face Group with Head Sway around (60%, 65%)
                    withTransform({
                        if (isListening) {
                            rotate(
                                degrees = headSwayAngle,
                                pivot = Offset(px(96f), py(107f))
                            )
                        }
                    }) {
                        // Left Cheek & Sweeping Chin Contour
                        val cheekPath = Path().apply {
                            moveTo(px(40f), py(50f))
                            cubicTo(px(41f), py(88f), px(46f), py(112f), px(62f), py(128f))
                            cubicTo(px(78f), py(144f), px(100f), py(148f), px(121f), py(146f))
                        }
                        drawPath(
                            path = cheekPath,
                            color = faceStrokeColor,
                            style = Stroke(
                                width = 4.4f * sx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Expressive Eyebrows (animated lift)
                        val browOffset = if (isListening) browLiftY else 0f
                        val leftBrow = Path().apply {
                            moveTo(px(51f), py(39f + browOffset))
                            cubicTo(
                                px(59f), py(31f + browOffset),
                                px(71f), py(30f + browOffset),
                                px(79f), py(34f + browOffset)
                            )
                        }
                        drawPath(
                            path = leftBrow,
                            color = faceStrokeColor,
                            style = Stroke(width = 4.2f * sx, cap = StrokeCap.Round)
                        )
                        val rightBrow = Path().apply {
                            moveTo(px(123f), py(30f + browOffset))
                            cubicTo(
                                px(131f), py(24f + browOffset),
                                px(143f), py(24f + browOffset),
                                px(150f), py(30f + browOffset)
                            )
                        }
                        drawPath(
                            path = rightBrow,
                            color = faceStrokeColor,
                            style = Stroke(width = 4.2f * sx, cap = StrokeCap.Round)
                        )

                        // Eyes with Periodic Blink
                        withTransform({
                            scale(scaleX = 1f, scaleY = eyeScaleY, pivot = Offset(px(62f), py(59f)))
                        }) {
                            drawCircle(
                                color = faceStrokeColor,
                                radius = 5f * sx,
                                center = Offset(px(62f), py(59f))
                            )
                        }
                        withTransform({
                            scale(scaleX = 1f, scaleY = eyeScaleY, pivot = Offset(px(139f), py(54f)))
                        }) {
                            drawCircle(
                                color = faceStrokeColor,
                                radius = 5f * sx,
                                center = Offset(px(139f), py(54f))
                            )
                        }

                        // Minimalist Curved L-Nose
                        val nosePath = Path().apply {
                            moveTo(px(97f), py(72f))
                            lineTo(px(91f), py(87f))
                            cubicTo(px(90f), py(90f), px(92f), py(92f), px(96f), py(92f))
                            lineTo(px(101f), py(92f))
                        }
                        drawPath(
                            path = nosePath,
                            color = faceStrokeColor,
                            style = Stroke(
                                width = 4.2f * sx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Animated Speaking Mouth (cavity + contour)
                        val bottomDip = 113f + (mouthOpenAmount * 11f)
                        val topDip = 109f - (mouthOpenAmount * 2f)
                        if (mouthOpenAmount > 0.1f) {
                            val cavity = Path().apply {
                                moveTo(px(90f), py(107f))
                                quadraticTo(px(103f), py(topDip), px(116f), py(105f))
                                quadraticTo(px(103f), py(bottomDip + 2f), px(90f), py(107f))
                                close()
                            }
                            drawPath(
                                path = cavity,
                                color = Color(0xFF232327).copy(alpha = mouthOpenAmount * 0.9f)
                            )
                        }
                        val mouthPath = Path().apply {
                            moveTo(px(90f), py(107f))
                            quadraticTo(px(103f), py(bottomDip), px(116f), py(106f))
                        }
                        drawPath(
                            path = mouthPath,
                            color = faceStrokeColor,
                            style = Stroke(
                                width = 4.3f * sx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }
        }
    }
}
