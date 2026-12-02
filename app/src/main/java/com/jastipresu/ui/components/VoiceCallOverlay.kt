package com.jastipresu.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jastipresu.R
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LocalReducedMotionEnabled
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import com.jastipresu.viewmodel.VoiceCallUiState
import java.util.Locale

@Composable
fun VoiceCallOverlay(
    uiState: VoiceCallUiState,
    currentUserId: String,
    onAcceptCall: () -> Unit,
    onRejectCall: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val call = uiState.activeCall ?: return
    if (!uiState.isCallActive) return

    val callerFallback = stringResource(R.string.voice_call_caller_fallback)
    val calleeFallback = stringResource(R.string.voice_call_callee_fallback)
    val otherUserName = if (uiState.isIncoming) {
        call.callerName.ifBlank { callerFallback }
    } else {
        call.calleeName.ifBlank { calleeFallback }
    }
    val otherUserPhoto = if (uiState.isIncoming) call.callerPhotoUrl else call.calleePhotoUrl
    val isConnected = uiState.connectionStatusRes == R.string.voice_call_status_connected ||
        uiState.connectionStatusText == "Terhubung"
    val reducedMotion = LocalReducedMotionEnabled.current

    val pulseScale = if (reducedMotion) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        animated
    }

    Dialog(
        onDismissRequest = { /* Prevent accidental backdrop dismiss during active call */ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ProvideJastipKuLocale {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xF208101E),
                            Color(0xFA0E1B33),
                            Color(0xFF040914)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("voice_call_overlay"),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompactHeight = maxHeight < 620.dp
                val isCompactWidth = maxWidth < 360.dp
                val avatarSize = if (isCompactHeight || isCompactWidth) 96.dp else 118.dp
                val pulseBoxSize = if (isCompactHeight || isCompactWidth) 128.dp else 156.dp

                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (isCompactWidth) 18.dp else 24.dp,
                            vertical = if (isCompactHeight) 16.dp else 28.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top: Header indicator
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = if (isCompactHeight) 4.dp else 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.voice_call_brand_overline),
                            color = Color(0xFF38BDF8),
                            fontFamily = JastipKuFontFamilies.compact,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.8.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (uiState.isIncoming) {
                                stringResource(R.string.voice_call_incoming_title)
                            } else {
                                stringResource(R.string.voice_call_outgoing_title)
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Middle: Participant Avatar & Live Status
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = if (isCompactHeight) 12.dp else 20.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(pulseBoxSize)
                        ) {
                            if (uiState.isIncoming || !isConnected) {
                                Box(
                                    modifier = Modifier
                                        .size(pulseBoxSize - 8.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.isIncoming) Color(0x2410B981) else Color(0x2438BDF8)
                                        )
                                )
                            }

                            GlassAvatar(
                                name = otherUserName,
                                photoUrl = otherUserPhoto,
                                size = avatarSize
                            )
                        }

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))

                        Text(
                            text = otherUserName,
                            color = Color.White,
                            fontFamily = JastipKuFontFamilies.primary,
                            fontSize = if (isCompactWidth) 22.sp else 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = stringResource(R.string.voice_call_campus_subtitle),
                            color = Color.White.copy(alpha = 0.65f),
                            fontFamily = JastipKuFontFamilies.compact,
                            fontSize = 12.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Translucent Status & Duration Pill
                        Surface(
                            shape = RoundedCornerShape(JastipKuTokens.Radius.pill),
                            color = Color(0x24FFFFFF),
                            border = BorderStroke(1.dp, Color(0x38FFFFFF))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                if (isConnected) {
                                    val mins = uiState.callDurationSeconds / 60
                                    val secs = uiState.callDurationSeconds % 60
                                    val timeFormatted = String.format(Locale.US, "%02d:%02d", mins, secs)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981))
                                    )
                                    Text(
                                        text = stringResource(R.string.voice_call_status_connected),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = timeFormatted,
                                        color = Color.White,
                                        fontFamily = JastipKuFontFamilies.mono,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("call_duration_timer")
                                    )
                                } else {
                                    if (uiState.isConnecting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = Color(0xFF38BDF8),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    val statusLabel = uiState.connectionStatusRes?.let { stringResource(it) }
                                        ?: uiState.connectionStatusText.ifBlank {
                                            stringResource(R.string.voice_call_status_connecting)
                                        }
                                    Text(
                                        text = statusLabel,
                                        color = Color(0xFF38BDF8),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("call_status_text")
                                    )
                                }
                            }
                        }

                        uiState.feedbackMessage?.takeIf { it.isNotBlank() }?.let { feedback ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(JastipKuTokens.Radius.sm),
                                color = Color(0x33EF4444),
                                border = BorderStroke(1.dp, Color(0x66FCA5A5))
                            ) {
                                Text(
                                    text = feedback,
                                    color = Color(0xFFFEE2E2),
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Bottom: Action Controls
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (isCompactHeight) 8.dp else 16.dp)
                    ) {
                        if (uiState.isIncoming && !isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = onRejectCall,
                                        modifier = Modifier
                                            .requiredSize(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFDC2626))
                                            .semantics { role = Role.Button }
                                            .testTag("call_reject_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CallEnd,
                                            contentDescription = stringResource(R.string.voice_call_btn_reject_desc),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.voice_call_btn_reject),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = onAcceptCall,
                                        modifier = Modifier
                                            .requiredSize(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF16A34A))
                                            .semantics { role = Role.Button }
                                            .testTag("call_accept_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = stringResource(R.string.voice_call_btn_accept_desc),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.voice_call_btn_accept),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = onToggleMute,
                                        modifier = Modifier
                                            .requiredSize(56.dp)
                                            .clip(CircleShape)
                                            .background(if (uiState.isMuted) Color(0xFFEF4444) else Color(0x28FFFFFF))
                                            .border(
                                                BorderStroke(1.dp, if (uiState.isMuted) Color(0xFFFCA5A5) else Color(0x38FFFFFF)),
                                                CircleShape
                                            )
                                            .semantics { role = Role.Button }
                                            .testTag("call_mute_button")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                            contentDescription = stringResource(
                                                if (uiState.isMuted) R.string.voice_call_btn_mute_on_desc
                                                else R.string.voice_call_btn_mute_off_desc
                                            ),
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (uiState.isMuted) R.string.voice_call_btn_muted
                                            else R.string.voice_call_btn_mute
                                        ),
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = onEndCall,
                                        modifier = Modifier
                                            .requiredSize(68.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFDC2626))
                                            .semantics { role = Role.Button }
                                            .testTag("call_end_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CallEnd,
                                            contentDescription = stringResource(R.string.voice_call_btn_end_desc),
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.voice_call_btn_end),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = onToggleSpeaker,
                                        modifier = Modifier
                                            .requiredSize(56.dp)
                                            .clip(CircleShape)
                                            .background(if (uiState.isSpeakerOn) Color(0xFF0066FF) else Color(0x28FFFFFF))
                                            .border(
                                                BorderStroke(1.dp, if (uiState.isSpeakerOn) Color(0xFF38BDF8) else Color(0x38FFFFFF)),
                                                CircleShape
                                            )
                                            .semantics { role = Role.Button }
                                            .testTag("call_speaker_button")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
                                            contentDescription = stringResource(
                                                if (uiState.isSpeakerOn) R.string.voice_call_btn_speaker_off_desc
                                                else R.string.voice_call_btn_speaker_on_desc
                                            ),
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (uiState.isSpeakerOn) R.string.voice_call_btn_speaker
                                            else R.string.voice_call_btn_earpiece
                                        ),
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontFamily = JastipKuFontFamilies.compact,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
