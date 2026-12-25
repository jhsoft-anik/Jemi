package com.jhsoft.avataragent.ui

import android.view.TextureView
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhsoft.avataragent.agent.AvatarCharacter
import kotlinx.coroutines.delay

@Composable
fun HomeAvatarScreen(
    selectedCharacter: AvatarCharacter,
    agentState: String,
    bgMode: String,
    isLiveAudioMode: Boolean,
    isVideoCallActive: Boolean,
    useFrontCamera: Boolean,
    onToggleVideoCall: () -> Unit,
    onFlipCamera: () -> Unit,
    onMicClick: () -> Unit,
    onTextureViewReady: (TextureView) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onModelLoaded: (String) -> Unit,
    onModelError: (String) -> Unit,
    onCameraError: (String) -> Unit = {}
) {
    var callSeconds by remember(isVideoCallActive) { mutableIntStateOf(0) }
    LaunchedEffect(isVideoCallActive) {
        if (isVideoCallActive) {
            while (true) {
                delay(1000)
                callSeconds++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050811))
    ) {
        // AR background camera (only when bgMode == "ar" and not in PiP video call)
        if (bgMode == "ar" && !isVideoCallActive) {
            ArCameraPreview(
                modifier = Modifier.fillMaxSize(),
                useFrontCamera = false,
                onTextureViewReady = onTextureViewReady,
                onCameraError = onCameraError
            )
        }

        // Fullscreen 3D Character Stage
        AvatarWebView(
            modifier = Modifier.fillMaxSize(),
            initialModelPath = selectedCharacter.assetPath,
            initialModelName = selectedCharacter.displayName,
            onWebViewReady = onWebViewReady,
            onModelLoaded = onModelLoaded,
            onModelError = onModelError
        )

        if (!isVideoCallActive) {
            // Normal Clean Home Screen: Top-right Video Call icon + Bottom Mic
            IconButton(
                onClick = onToggleVideoCall,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC0F172A))
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = "Start Video Call",
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(22.dp)
                )
            }

            val dotColor = when (agentState) {
                "listening" -> Color(0xFF22C55E)
                "thinking", "connecting" -> Color(0xFFF59E0B)
                "speaking" -> Color(0xFF38BDF8)
                else -> Color.Transparent
            }
            if (dotColor != Color.Transparent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(20.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                FloatingActionButton(
                    onClick = onMicClick,
                    shape = CircleShape,
                    containerColor = if (agentState == "listening" || (agentState == "speaking" && isLiveAudioMode))
                        Color(0xFFEF4444) else Color(0xFF22C55E),
                    contentColor = Color.White,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = if (agentState == "listening") Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Live Voice",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else {
            // Video Call Mode UI: PiP Camera Preview + Call Timer + Video Call Control Bar
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .width(108.dp)
                    .height(152.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                ArCameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    useFrontCamera = useFrontCamera,
                    onTextureViewReady = onTextureViewReady,
                    onCameraError = onCameraError
                )
            }

            val mins = (callSeconds / 60).toString().padStart(2, '0')
            val secs = (callSeconds % 60).toString().padStart(2, '0')
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC0F172A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                    )
                    Text(
                        text = "${selectedCharacter.displayName} • $mins:$secs",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Bottom Video Call Action Bar
            Surface(
                shape = RoundedCornerShape(40.dp),
                color = Color(0xD90F172A),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onMicClick,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (agentState == "listening") Color(0xFF22C55E) else Color(0xFF334155))
                    ) {
                        Icon(
                            imageVector = if (agentState == "listening") Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Mic",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = onFlipCamera,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF334155))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Flip Camera",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = onToggleVideoCall,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "End Video Call",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
