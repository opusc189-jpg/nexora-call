package com.example.webrtc

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.data.AppSettings
import com.example.data.CallSession
import com.example.data.NexoraRepository
import com.example.data.PublicProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.UUID

enum class ConnectionQuality(val label: String) {
    CONNECTING("Connecting…"),
    EXCELLENT("HD · Excellent"),
    GOOD("Good"),
    POOR("Weak Network"),
    RECONNECTING("Reconnecting…"),
}

data class ActiveCallUiState(
    val active: Boolean = false,
    val callId: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val peerUsername: String = "",
    val peerPhotoUrl: String = "",
    val isVideo: Boolean = false,
    val isIncoming: Boolean = false,
    val status: String = "idle", // idle, ringing, connecting, connected, reconnecting, ended, declined
    val micMuted: Boolean = false,
    val speakerOn: Boolean = false,
    val cameraEnabled: Boolean = false,
    val usingFrontCamera: Boolean = true,
    val durationSec: Int = 0,
    val connectionQuality: ConnectionQuality = ConnectionQuality.CONNECTING,
    val errorMessage: String? = null,
)

class WebRtcCallManager(
    private val context: Context,
    private val repository: NexoraRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(AudioManager::class.java)

    val eglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null

    private var sessionJob: Job? = null
    private var candidatesJob: Job? = null
    private var timerJob: Job? = null
    private val appliedCandidateIds = mutableSetOf<String>()
    private var currentParticipants: List<String> = emptyList()
    private var currentUserId: String = ""
    private var callStartRecorded = false

    private val _callState = MutableStateFlow(ActiveCallUiState())
    val callState: StateFlow<ActiveCallUiState> = _callState.asStateFlow()

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
    )

    private fun ensureFactory(): PeerConnectionFactory {
        peerConnectionFactory?.let { return it }
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        return PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
            .also { peerConnectionFactory = it }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (localRenderer === renderer) return
        localRenderer = renderer
        runCatching {
            renderer.init(eglBase.eglBaseContext, null)
            renderer.setMirror(_callState.value.usingFrontCamera)
            renderer.setEnableHardwareScaler(true)
            localVideoTrack?.addSink(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (remoteRenderer === renderer) return
        remoteRenderer = renderer
        runCatching {
            renderer.init(eglBase.eglBaseContext, null)
            renderer.setEnableHardwareScaler(true)
            remoteVideoTrack?.addSink(renderer)
        }
    }

    fun detachRenderers() {
        runCatching { localVideoTrack?.removeSink(localRenderer) }
        runCatching { remoteVideoTrack?.removeSink(remoteRenderer) }
        runCatching { localRenderer?.release() }
        runCatching { remoteRenderer?.release() }
        localRenderer = null
        remoteRenderer = null
    }

    fun startOutgoingCall(
        caller: PublicProfile,
        callee: PublicProfile,
        isVideo: Boolean,
        settings: AppSettings,
    ) {
        cleanupMediaAndSignaling()
        currentUserId = caller.userId
        callStartRecorded = false
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val participants = listOf(caller.userId, callee.userId).sorted()
        currentParticipants = participants
        val frontCamera = settings.defaultCamera != "back"

        _callState.value = ActiveCallUiState(
            active = true,
            callId = callId,
            peerUid = callee.userId,
            peerName = callee.displayName,
            peerUsername = callee.username,
            peerPhotoUrl = callee.photoUrl,
            isVideo = isVideo,
            isIncoming = false,
            status = "ringing",
            speakerOn = isVideo || settings.speakerDefault,
            cameraEnabled = isVideo,
            usingFrontCamera = frontCamera,
            connectionQuality = ConnectionQuality.CONNECTING,
        )

        configureAudioRouting(isVideo || settings.speakerDefault)
        val pc = createPeerConnection(callId, participants, isVideo, frontCamera, settings) ?: run {
            _callState.update { it.copy(status = "ended", errorMessage = "Unable to initialize WebRTC engine.") }
            return
        }

        val sdpConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
        }

        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) {
                pc.setLocalDescription(NoOpSdpObserver(), desc)
                scope.launch {
                    val res = repository.createCallSession(
                        callId = callId,
                        caller = caller,
                        callee = callee,
                        callType = if (isVideo) "video" else "voice",
                        offerSdp = desc.description,
                        offerType = desc.type.canonicalForm(),
                    )
                    if (res.isFailure) {
                        _callState.update { it.copy(errorMessage = res.exceptionOrNull()?.message) }
                    }
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String?) {
                Log.e(TAG, "createOffer failed: $error")
                _callState.update { it.copy(errorMessage = "Call setup failed: $error") }
            }
            override fun onSetFailure(error: String?) {}
        }, sdpConstraints)

        observeSignaling(callId, caller.userId, isCaller = true)
    }

    fun showIncomingCall(session: CallSession, myUid: String) {
        if (_callState.value.active && _callState.value.callId == session.id) return
        if (_callState.value.active) return // busy in another call
        currentUserId = myUid
        currentParticipants = session.participants
        _callState.value = ActiveCallUiState(
            active = true,
            callId = session.id,
            peerUid = session.callerId,
            peerName = session.callerName.ifBlank { "Nexora User" },
            peerUsername = session.callerUsername,
            peerPhotoUrl = session.callerPhotoUrl,
            isVideo = session.callType == "video",
            isIncoming = true,
            status = "ringing",
            speakerOn = session.callType == "video",
            cameraEnabled = session.callType == "video",
        )
        observeSignaling(session.id, myUid, isCaller = false)
    }

    fun acceptIncomingCall(session: CallSession, myUid: String, settings: AppSettings) {
        currentUserId = myUid
        currentParticipants = session.participants
        callStartRecorded = false
        val isVideo = session.callType == "video"
        val frontCamera = settings.defaultCamera != "back"

        _callState.update {
            it.copy(
                active = true,
                callId = session.id,
                peerUid = session.callerId,
                peerName = session.callerName.ifBlank { "Nexora User" },
                peerUsername = session.callerUsername,
                peerPhotoUrl = session.callerPhotoUrl,
                isVideo = isVideo,
                isIncoming = false,
                status = "connecting",
                speakerOn = isVideo || settings.speakerDefault,
                cameraEnabled = isVideo,
                usingFrontCamera = frontCamera,
                connectionQuality = ConnectionQuality.CONNECTING,
            )
        }

        configureAudioRouting(isVideo || settings.speakerDefault)
        val pc = createPeerConnection(session.id, session.participants, isVideo, frontCamera, settings) ?: return
        if (session.offerSdp.isBlank()) {
            _callState.update { it.copy(errorMessage = "Missing remote offer SDP.") }
            return
        }
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, session.offerSdp)
        pc.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {
                val answerConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                }
                pc.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(answerDesc: SessionDescription) {
                        pc.setLocalDescription(NoOpSdpObserver(), answerDesc)
                        scope.launch {
                            repository.answerCallSession(
                                callId = session.id,
                                answerSdp = answerDesc.description,
                                answerType = answerDesc.type.canonicalForm(),
                            )
                        }
                    }
                    override fun onSetSuccess() {}
                    override fun onCreateFailure(error: String?) {
                        _callState.update { it.copy(errorMessage = "Failed to answer call: $error") }
                    }
                    override fun onSetFailure(error: String?) {}
                }, answerConstraints)
            }
            override fun onCreateFailure(error: String?) {}
            override fun onSetFailure(error: String?) {
                _callState.update { it.copy(errorMessage = "Failed to set remote offer: $error") }
            }
        }, remoteOffer)

        observeSignaling(session.id, myUid, isCaller = false)
    }

    fun declineIncomingCall(callId: String) {
        val state = _callState.value
        scope.launch {
            repository.updateCallStatus(callId, "declined")
            repository.recordCallLog(
                peerUid = state.peerUid,
                peerName = state.peerName,
                peerUsername = state.peerUsername,
                peerPhotoUrl = state.peerPhotoUrl,
                callType = if (state.isVideo) "video" else "voice",
                direction = "incoming",
                status = "declined",
                durationSec = 0,
            )
            cleanupMediaAndSignaling()
            _callState.value = ActiveCallUiState()
        }
    }

    fun endCall() {
        val state = _callState.value
        if (!state.active) return
        val wasConnected = state.durationSec > 0 || state.status == "connected"
        val direction = if (state.isIncoming) "missed" else "outgoing"
        val finalStatus = if (wasConnected) "completed" else "missed"
        scope.launch {
            if (state.callId.isNotBlank()) {
                repository.updateCallStatus(state.callId, "ended")
            }
            if (state.peerUid.isNotBlank() && !callStartRecorded) {
                callStartRecorded = true
                repository.recordCallLog(
                    peerUid = state.peerUid,
                    peerName = state.peerName,
                    peerUsername = state.peerUsername,
                    peerPhotoUrl = state.peerPhotoUrl,
                    callType = if (state.isVideo) "video" else "voice",
                    direction = direction,
                    status = finalStatus,
                    durationSec = state.durationSec,
                )
            }
            cleanupMediaAndSignaling()
            _callState.value = ActiveCallUiState()
        }
    }

    fun toggleMicMute() {
        val next = !_callState.value.micMuted
        localAudioTrack?.setEnabled(!next)
        _callState.update { it.copy(micMuted = next) }
    }

    fun toggleSpeaker() {
        val next = !_callState.value.speakerOn
        configureAudioRouting(next)
        _callState.update { it.copy(speakerOn = next) }
    }

    fun toggleCamera() {
        val next = !_callState.value.cameraEnabled
        localVideoTrack?.setEnabled(next)
        _callState.update { it.copy(cameraEnabled = next) }
    }

    fun switchCamera() {
        val capturer = videoCapturer as? org.webrtc.CameraVideoCapturer ?: return
        capturer.switchCamera(object : org.webrtc.CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                localRenderer?.setMirror(isFrontCamera)
                _callState.update { it.copy(usingFrontCamera = isFrontCamera) }
            }
            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(TAG, "Camera switch error: $errorDescription")
            }
        })
    }

    private fun createPeerConnection(
        callId: String,
        participants: List<String>,
        isVideo: Boolean,
        frontCamera: Boolean,
        settings: AppSettings,
    ): PeerConnection? {
        val factory = ensureFactory()
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "ICE state: $state")
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _callState.update {
                            it.copy(
                                status = "connected",
                                connectionQuality = if (settings.lowBandwidthMode) ConnectionQuality.GOOD else ConnectionQuality.EXCELLENT,
                            )
                        }
                        startCallTimer()
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _callState.update {
                            it.copy(
                                status = "reconnecting",
                                connectionQuality = ConnectionQuality.RECONNECTING,
                            )
                        }
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _callState.update {
                            it.copy(
                                connectionQuality = ConnectionQuality.POOR,
                                errorMessage = "Poor connection. Attempting to reconnect…",
                            )
                        }
                        runCatching { peerConnection?.restartIce() }
                    }
                    else -> Unit
                }
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate) {
                scope.launch {
                    repository.sendIceCandidate(
                        callId = callId,
                        participants = participants,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        candidate = candidate.sdp,
                    )
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    remoteRenderer?.let { track.addSink(it) }
                }
            }
        }) ?: return null

        peerConnection = pc

        // Audio track with optional noise suppression / echo cancellation
        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", settings.noiseSuppression.toString()))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        audioSource = factory.createAudioSource(audioConstraints)
        localAudioTrack = factory.createAudioTrack("ARDAMSa0", audioSource)
        localAudioTrack?.let { pc.addTrack(it, listOf("ARDAMS")) }

        // Optional video track
        if (isVideo) {
            runCatching {
                val capturer = createCameraCapturer(frontCamera)
                if (capturer != null) {
                    videoCapturer = capturer
                    surfaceTextureHelper = SurfaceTextureHelper.create("NexoraCaptureThread", eglBase.eglBaseContext)
                    videoSource = factory.createVideoSource(capturer.isScreencast)
                    capturer.initialize(surfaceTextureHelper, context.applicationContext, videoSource!!.capturerObserver)
                    val (w, h, fps) = when {
                        settings.lowBandwidthMode -> Triple(480, 360, 15)
                        settings.defaultCallQuality == "hd" -> Triple(1280, 720, 30)
                        else -> Triple(640, 480, 24)
                    }
                    capturer.startCapture(w, h, fps)
                    localVideoTrack = factory.createVideoTrack("ARDAMSv0", videoSource)
                    localVideoTrack?.setEnabled(true)
                    localRenderer?.let { localVideoTrack?.addSink(it) }
                    localVideoTrack?.let { pc.addTrack(it, listOf("ARDAMS")) }
                }
            }.onFailure { err ->
                Log.w(TAG, "Camera initialization skipped: ${err.message}")
            }
        }
        return pc
    }

    private fun createCameraCapturer(preferFront: Boolean): VideoCapturer? {
        val enumerator = Camera2Enumerator(context.applicationContext)
        val devices = enumerator.deviceNames
        val preferred = devices.firstOrNull { if (preferFront) enumerator.isFrontFacing(it) else enumerator.isBackFacing(it) }
            ?: devices.firstOrNull()
            ?: return null
        return enumerator.createCapturer(preferred, null)
    }

    private fun observeSignaling(callId: String, myUid: String, isCaller: Boolean) {
        sessionJob?.cancel()
        sessionJob = scope.launch {
            runCatching {
                repository.observeCallSession(callId, myUid).collect { session ->
                    if (session == null) return@collect
                    if (isCaller && session.status == "accepted" && session.answerSdp.isNotBlank()) {
                        val pc = peerConnection
                        if (pc != null && pc.remoteDescription == null) {
                            pc.setRemoteDescription(
                                NoOpSdpObserver(),
                                SessionDescription(SessionDescription.Type.ANSWER, session.answerSdp),
                            )
                            _callState.update { it.copy(status = "connecting") }
                        }
                    }
                    if (session.status == "declined" || session.status == "ended" || session.status == "missed") {
                        _callState.update { it.copy(status = session.status) }
                        delay(600)
                        cleanupMediaAndSignaling()
                        _callState.value = ActiveCallUiState()
                    }
                }
            }.onFailure { Log.w(TAG, "Signaling listener ended: ${it.message}") }
        }

        candidatesJob?.cancel()
        candidatesJob = scope.launch {
            runCatching {
                repository.observeIceCandidates(callId, myUid).collect { list ->
                    val pc = peerConnection ?: return@collect
                    list.forEach { doc ->
                        if (doc.senderId != myUid && appliedCandidateIds.add(doc.id)) {
                            pc.addIceCandidate(IceCandidate(doc.sdpMid, doc.sdpMLineIndex.toInt(), doc.candidate))
                        }
                    }
                }
            }.onFailure { Log.w(TAG, "Candidate listener ended: ${it.message}") }
        }
    }

    private fun startCallTimer() {
        if (timerJob?.isActive == true) return
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                _callState.update { it.copy(durationSec = it.durationSec + 1) }
            }
        }
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        runCatching {
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = speakerOn
        }
    }

    fun cleanupMediaAndSignaling() {
        sessionJob?.cancel(); sessionJob = null
        candidatesJob?.cancel(); candidatesJob = null
        timerJob?.cancel(); timerJob = null
        appliedCandidateIds.clear()
        detachRenderers()
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        runCatching { videoSource?.dispose() }
        videoSource = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null
        remoteVideoTrack = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        runCatching { audioManager?.mode = AudioManager.MODE_NORMAL }
    }

    private open class NoOpSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
    }

    private companion object {
        const val TAG = "WebRtcCallManager"
    }
}
