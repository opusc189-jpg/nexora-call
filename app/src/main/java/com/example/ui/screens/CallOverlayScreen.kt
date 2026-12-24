package com.example.ui.screens

import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.findActivity
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCallDuration
import com.example.ui.theme.CoralError
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.webrtc.ActiveCallUiState
import org.webrtc.SurfaceViewRenderer

@Composable
fun CallOverlayScreen(
    callState: ActiveCallUiState,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onAttachLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    onDetachRenderers: () -> Unit,
) {
    val context = LocalContext.current
    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_scale",
    )

    DisposableEffect(callState.callId) {
        onDispose { onDetachRenderers() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF07111F), ObsidianBg, Color(0xFF061624))
                )
            ),
    ) {
        // Remote full-screen video track
        if (callState.isVideo && !callState.isIncoming) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).also { onAttachRemoteRenderer(it) }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f),
                            )
                        )
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Connection Quality + PiP trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SignalCellularAlt,
                            contentDescription = null,
                            tint = SignalEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (callState.isIncoming) {
                                if (callState.isVideo) "Incoming Video" else "Incoming Voice"
                            } else {
                                callState.connectionQuality.label
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && callState.isVideo && !callState.isIncoming) {
                    IconButton(
                        onClick = {
                            context.findActivity()?.let { act ->
                                runCatching {
                                    act.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(9, 16))
                                            .build()
                                    )
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Picture in picture",
                            tint = Color.White,
                        )
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            // Caller Identity (centered on voice calls or ringing)
            if (!callState.isVideo || callState.isIncoming || callState.status != "connected") {
                Box(contentAlignment = Alignment.Center) {
                    if (callState.status == "ringing" || callState.status == "connecting") {
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        )
                    }
                    UserAvatar(
                        name = callState.peerName,
                        photoUrl = callState.peerPhotoUrl,
                        size = 124.dp,
                    )
                }
                Spacer(Modifier.height(22.dp))
            }

            Text(
                text = callState.peerName,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
            )
            if (callState.peerUsername.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "@${callState.peerUsername}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    callState.errorMessage != null -> callState.errorMessage
                    callState.isIncoming -> if (callState.isVideo) "Incoming WebRTC video call…" else "Incoming WebRTC voice call…"
                    callState.status == "ringing" -> "Ringing…"
                    callState.status == "connecting" -> "Establishing peer connection…"
                    callState.status == "reconnecting" -> "Reconnecting…"
                    callState.status == "declined" -> "Call declined"
                    callState.status == "ended" -> "Call ended"
                    else -> formatCallDuration(callState.durationSec)
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (callState.status == "connected") SignalEmerald else Color.White.copy(alpha = 0.85f),
            )

            Spacer(Modifier.weight(1f))

            // Local Video Preview PiP thumbnail
            if (callState.isVideo && !callState.isIncoming && callState.cameraEnabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(bottom = 18.dp)
                        .size(width = 104.dp, height = 148.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).also { onAttachLocalRenderer(it) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Call Control Buttons
            if (callState.isIncoming) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    CallCircleAction(
                        icon = Icons.Rounded.CallEnd,
                        label = "Decline",
                        bgColor = CoralError,
                        iconTint = Color.White,
                        testTag = "call_decline_button",
                        onClick = onDecline,
                    )
                    CallCircleAction(
                        icon = if (callState.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        label = "Accept",
                        bgColor = SignalEmerald,
                        iconTint = Color.White,
                        testTag = "call_accept_button",
                        onClick = onAccept,
                    )
                }
            } else {
                Surface(
                    color = Color.White.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallCircleAction(
                            icon = if (callState.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (callState.micMuted) "Unmute" else "Mute",
                            bgColor = if (callState.micMuted) Color.White else Color.White.copy(alpha = 0.18f),
                            iconTint = if (callState.micMuted) ObsidianBg else Color.White,
                            testTag = "call_mute_button",
                            onClick = onToggleMic,
                        )
                        CallCircleAction(
                            icon = Icons.Rounded.VolumeUp,
                            label = "Speaker",
                            bgColor = if (callState.speakerOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                            iconTint = if (callState.speakerOn) ObsidianBg else Color.White,
                            testTag = "call_speaker_button",
                            onClick = onToggleSpeaker,
                        )
                        if (callState.isVideo) {
                            CallCircleAction(
                                icon = if (callState.cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                label = "Camera",
                                bgColor = if (!callState.cameraEnabled) Color.White else Color.White.copy(alpha = 0.18f),
                                iconTint = if (!callState.cameraEnabled) ObsidianBg else Color.White,
                                testTag = "call_camera_button",
                                onClick = onToggleCamera,
                            )
                            CallCircleAction(
                                icon = Icons.Rounded.Cameraswitch,
                                label = "Flip",
                                bgColor = Color.White.copy(alpha = 0.18f),
                                iconTint = Color.White,
                                testTag = "call_switch_camera_button",
                                onClick = onSwitchCamera,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Surface(
                    color = CoralError,
                    shape = CircleShape,
                    onClick = onEnd,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("call_end_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallCircleAction(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            color = bgColor,
            shape = CircleShape,
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .testTag(testTag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}
