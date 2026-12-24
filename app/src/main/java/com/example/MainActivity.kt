package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppSettings
import com.example.data.UiState
import com.example.ui.NexoraViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.NexoraCallTheme

private data class ActiveChatNav(
    val chatId: String,
    val peerUid: String,
    val peerName: String,
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NexoraApplication).container

        setContent {
            val globalSettings by container.settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())

            // Apply FLAG_SECURE when Screen Privacy is enabled
            LaunchedEffect(globalSettings.screenPrivacyEnabled) {
                if (globalSettings.screenPrivacyEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NexoraCallTheme(
                themeMode = globalSettings.themeMode,
                accentPreset = globalSettings.accentPreset,
                fontScale = globalSettings.fontScale,
            ) {
                val currentUser by container.authRepository.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = container.authRepository.currentUser)

                // Optional Biometric / Device Authentication App Lock
                var unlocked by rememberSaveable { mutableStateOf(false) }
                val needsLock = currentUser != null && globalSettings.appLockEnabled && !unlocked

                val triggerBiometric: () -> Unit = {
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
                    if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                        val prompt = BiometricPrompt(
                            this,
                            ContextCompat.getMainExecutor(this),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    unlocked = true
                                }
                            },
                        )
                        val promptInfo = BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Unlock Nexora Call")
                            .setSubtitle("Verify your identity to access messages & calls")
                            .setAllowedAuthenticators(authenticators)
                            .build()
                        prompt.authenticate(promptInfo)
                    } else {
                        unlocked = true
                    }
                }

                when {
                    currentUser == null -> {
                        unlocked = false
                        AuthScreen(
                            authRepository = container.authRepository,
                            onAuthSuccess = { unlocked = true },
                        )
                    }
                    needsLock -> {
                        LaunchedEffect(Unit) { triggerBiometric() }
                        AppLockScreen(onUnlock = triggerBiometric)
                    }
                    else -> {
                        val uid = currentUser!!.uid
                        key(uid) {
                            AuthenticatedNexoraApp(
                                uid = uid,
                                container = container,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedNexoraApp(
    uid: String,
    container: AppContainer,
) {
    val context = LocalContext.current
    val viewModel: NexoraViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                NexoraViewModel(
                    currentUserId = uid,
                    repository = container.repository,
                    authRepository = container.authRepository,
                    settingsStore = container.settingsStore,
                    webRtcCallManager = container.webRtcCallManager,
                    notificationManager = container.notificationManager,
                )
            }
        },
    )

    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val allChats = (chatsState as? UiState.Success)?.data.orEmpty()

    var activeChat by remember { mutableStateOf<ActiveChatNav?>(null) }
    var pendingCallArgs by remember { mutableStateOf<PendingCallRequest?>(null) }

    // Runtime notification permission request on Android 13+
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Runtime camera & microphone permission launcher for WebRTC calls
    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val req = pendingCallArgs
        pendingCallArgs = null
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true
        if (req != null && audioOk) {
            if (req.isAccept) {
                viewModel.acceptIncomingCall()
            } else {
                viewModel.startCallByUid(req.peerUid, req.name, req.username, req.photo, req.isVideo)
            }
        }
    }

    fun launchWithPermissions(req: PendingCallRequest) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (req.isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            if (req.isAccept) viewModel.acceptIncomingCall()
            else viewModel.startCallByUid(req.peerUid, req.name, req.username, req.photo, req.isVideo)
        } else {
            pendingCallArgs = req
            callPermLauncher.launch(needed.toTypedArray())
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val currentChat = activeChat
        if (currentChat != null) {
            ChatDetailScreen(
                chatId = currentChat.chatId,
                peerUid = currentChat.peerUid,
                peerFallbackName = currentChat.peerName,
                viewModel = viewModel,
                settings = settings,
                allChats = allChats,
                onBack = { activeChat = null },
                onStartVoiceCall = { peerUid, name, username, photo ->
                    launchWithPermissions(PendingCallRequest(peerUid, name, username, photo, isVideo = false, isAccept = false))
                },
                onStartVideoCall = { peerUid, name, username, photo ->
                    launchWithPermissions(PendingCallRequest(peerUid, name, username, photo, isVideo = true, isAccept = false))
                },
            )
        } else {
            HomeScreen(
                viewModel = viewModel,
                onOpenChat = { chatId, peerUid, peerName ->
                    activeChat = ActiveChatNav(chatId, peerUid, peerName)
                },
                onStartVoiceCall = { peerUid, name, username, photo ->
                    launchWithPermissions(PendingCallRequest(peerUid, name, username, photo, isVideo = false, isAccept = false))
                },
                onStartVideoCall = { peerUid, name, username, photo ->
                    launchWithPermissions(PendingCallRequest(peerUid, name, username, photo, isVideo = true, isAccept = false))
                },
            )
        }

        if (callState.active) {
            CallOverlayScreen(
                callState = callState,
                onAccept = {
                    launchWithPermissions(
                        PendingCallRequest(
                            peerUid = callState.peerUid,
                            name = callState.peerName,
                            username = callState.peerUsername,
                            photo = callState.peerPhotoUrl,
                            isVideo = callState.isVideo,
                            isAccept = true,
                        )
                    )
                },
                onDecline = viewModel::declineIncomingCall,
                onEnd = viewModel::endCall,
                onToggleMic = viewModel::toggleMic,
                onToggleSpeaker = viewModel::toggleSpeaker,
                onToggleCamera = viewModel::toggleCamera,
                onSwitchCamera = viewModel::switchCamera,
                onAttachLocalRenderer = viewModel::attachLocalRenderer,
                onAttachRemoteRenderer = viewModel::attachRemoteRenderer,
                onDetachRenderers = viewModel::detachRenderers,
            )
        }
    }
}

private data class PendingCallRequest(
    val peerUid: String,
    val name: String,
    val username: String,
    val photo: String,
    val isVideo: Boolean,
    val isAccept: Boolean,
)

@Composable
private fun AppLockScreen(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text("Nexora Call Locked", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Use your biometric or device screen lock to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onUnlock,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("unlock_app_button"),
            ) {
                Text("Unlock")
            }
        }
    }
}
