package com.scrambledbytes.canseicctv.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.R
import com.scrambledbytes.canseicctv.data.CameraChannel
import com.scrambledbytes.canseicctv.data.DemoCatalog
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.StreamQuality
import com.scrambledbytes.canseicctv.data.TimeFormats
import com.scrambledbytes.canseicctv.net.DvrService
import com.scrambledbytes.canseicctv.net.StreamUrls
import com.scrambledbytes.canseicctv.player.GallerySaver
import com.scrambledbytes.canseicctv.player.PlayerSupport
import com.scrambledbytes.canseicctv.ui.components.CanseiIconButton
import com.scrambledbytes.canseicctv.ui.components.CanseiPrimaryButton
import com.scrambledbytes.canseicctv.ui.components.CardSurface
import com.scrambledbytes.canseicctv.ui.components.DemoTag
import com.scrambledbytes.canseicctv.ui.components.Dot
import com.scrambledbytes.canseicctv.ui.components.LiveIndicator
import com.scrambledbytes.canseicctv.ui.components.Pill
import com.scrambledbytes.canseicctv.ui.components.RoundIconTile
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.components.canseiAmbient
import com.scrambledbytes.canseicctv.ui.theme.Amber
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.LiveBright
import com.scrambledbytes.canseicctv.ui.theme.LiveWash
import com.scrambledbytes.canseicctv.ui.theme.MonoBody
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.MonoTime
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.OnLime
import com.scrambledbytes.canseicctv.ui.theme.Outline
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface as CanseiSurface
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigh
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun LivePlayerScreen(
    profile: DvrProfile,
    initialChannel: Int,
    defaultQuality: StreamQuality,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenPlayback: (Int) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val channels = remember(profile.id, profile.channelCount, profile.channelNames) {
        profile.channelIndices.map { CameraChannel(it, profile.channelName(it)) }
    }
    var channelIndex by rememberSaveable {
        mutableIntStateOf(initialChannel.coerceIn(0, (channels.size - 1).coerceAtLeast(0)))
    }
    var qualityName by rememberSaveable { mutableStateOf(defaultQuality.name) }
    val quality = StreamQuality.valueOf(qualityName)
    var muted by rememberSaveable { mutableStateOf(true) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var fullscreenGrid by remember { mutableStateOf(false) }
    val gridActive = isFullscreen && fullscreenGrid
    var chromeVisible by remember { mutableStateOf(true) }
    var chromeTick by remember { mutableIntStateOf(0) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_BUFFERING) }
    var playerError by remember { mutableStateOf<PlaybackException?>(null) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var message by remember { mutableStateOf<String?>(null) }
    var lastMessage by remember { mutableStateOf("") }

    val player = remember(profile.id) { PlayerSupport.createPlayer(context, muted = true) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error
                playbackState = Player.STATE_IDLE
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player, gridActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!gridActive) player.playWhenReady = true
                Lifecycle.Event.ON_STOP -> player.playWhenReady = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(profile.id, channelIndex, qualityName, retryNonce, gridActive) {
        playerError = null
        if (gridActive) {
            // The fullscreen multi-camera grid owns all RTSP sessions while active;
            // release the single-camera stream so the DVR isn't asked for a 5th one.
            playbackState = Player.STATE_IDLE
            player.stop()
            return@LaunchedEffect
        }
        playbackState = Player.STATE_BUFFERING
        player.volume = if (muted) 0f else 1f
        if (profile.isDemo) {
            player.repeatMode = Player.REPEAT_MODE_ONE
            val uri = "android.resource://${context.packageName}/${DemoCatalog.clipRes(channelIndex)}"
            player.setMediaSource(PlayerSupport.localSource(context, uri))
        } else {
            player.repeatMode = Player.REPEAT_MODE_OFF
            val url = StreamUrls.liveUrl(
                profile.copy(host = DvrService.normalizeHost(profile.host)),
                channelIndex,
                quality,
            )
            player.setMediaSource(PlayerSupport.rtspSource(url))
        }
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(muted) {
        player.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            lastMessage = message.orEmpty()
            delay(3200)
            message = null
        }
    }

    LaunchedEffect(isFullscreen, chromeVisible, chromeTick, playbackState, playerError, channelIndex, fullscreenGrid) {
        val ready = fullscreenGrid || (playerError == null && playbackState == Player.STATE_READY)
        if (isFullscreen && chromeVisible && ready) {
            delay(4200)
            chromeVisible = false
        }
    }

    DisposableEffect(isFullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            runCatching { controller?.show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
            fullscreenGrid = false
            chromeVisible = true
        } else {
            onBack()
        }
    }

    fun saveBitmap(bitmap: Bitmap) {
        scope.launch {
            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            val slug = profile.name.lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "dvr" }
            val baseName = "cansei_${slug}_ch${channelIndex + 1}_$timestamp"
            val result = withContext(Dispatchers.IO) {
                GallerySaver.saveSnapshot(context, bitmap, baseName)
            }
            message = if (result.saved) {
                "Snapshot saved to ${result.location}"
            } else {
                "Couldn't save snapshot"
            }
        }
    }

    fun captureSnapshot() {
        chromeTick += 1
        PlayerSupport.captureFrame(playerView) { bitmap ->
            if (bitmap != null) {
                saveBitmap(bitmap)
            } else {
                scope.launch {
                    val fallback = viewModel.loadSnapshot(profile, channelIndex, force = true)
                    if (fallback != null) {
                        saveBitmap(fallback)
                    } else {
                        message = "Couldn't capture a frame yet"
                    }
                }
            }
        }
    }

    fun selectChannel(index: Int) {
        if (index == channelIndex) return
        channelIndex = index
        chromeTick += 1
    }

    fun enterFullscreen() {
        fullscreenGrid = false
        chromeVisible = true
        chromeTick += 1
        isFullscreen = true
    }

    fun exitFullscreen() {
        isFullscreen = false
        fullscreenGrid = false
        chromeVisible = true
    }

    fun toggleFullscreenGrid() {
        fullscreenGrid = !fullscreenGrid
        chromeVisible = true
        chromeTick += 1
    }

    fun toggleChrome() {
        if (chromeVisible) {
            chromeVisible = false
        } else {
            chromeVisible = true
            chromeTick += 1
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Ink)) {
        if (isFullscreen) {
            FullscreenLiveContent(
                profile = profile,
                channels = channels,
                channelIndex = channelIndex,
                quality = quality,
                muted = muted,
                now = now,
                playbackState = playbackState,
                playerError = playerError,
                player = player,
                chromeVisible = chromeVisible || (!fullscreenGrid && playerError != null),
                gridMode = fullscreenGrid,
                onExit = { exitFullscreen() },
                onToggleChrome = { toggleChrome() },
                onToggleMute = { muted = !muted; chromeTick += 1 },
                onQualityChange = { qualityName = it.name; chromeTick += 1 },
                onSnapshot = { captureSnapshot() },
                onRetry = { retryNonce += 1; chromeTick += 1 },
                onSelectChannel = { selectChannel(it) },
                onGridSelectChannel = { index ->
                    fullscreenGrid = false
                    selectChannel(index)
                    chromeVisible = true
                    chromeTick += 1
                },
                onToggleGrid = { toggleFullscreenGrid() },
                onPlayerViewReady = { playerView = it },
            )
        } else {
            PortraitLiveContent(
                profile = profile,
                channels = channels,
                channelIndex = channelIndex,
                quality = quality,
                muted = muted,
                now = now,
                playbackState = playbackState,
                playerError = playerError,
                player = player,
                onBack = onBack,
                onToggleMute = { muted = !muted },
                onQualityChange = { qualityName = it.name },
                onSnapshot = { captureSnapshot() },
                onFullscreen = { enterFullscreen() },
                onRetry = { retryNonce += 1 },
                onSelectChannel = { selectChannel(it) },
                onOpenPlayback = onOpenPlayback,
                onPlayerViewReady = { playerView = it },
            )
        }

        AnimatedVisibility(
            visible = message != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SurfaceHigher,
                border = BorderStroke(1.dp, Outline),
                shadowElevation = 10.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Lime, modifier = Modifier.size(16.dp))
                    Text(
                        text = lastMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Paper,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun PortraitLiveContent(
    profile: DvrProfile,
    channels: List<CameraChannel>,
    channelIndex: Int,
    quality: StreamQuality,
    muted: Boolean,
    now: LocalDateTime,
    playbackState: Int,
    playerError: PlaybackException?,
    player: ExoPlayer,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onQualityChange: (StreamQuality) -> Unit,
    onSnapshot: () -> Unit,
    onFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onSelectChannel: (Int) -> Unit,
    onOpenPlayback: (Int) -> Unit,
    onPlayerViewReady: (PlayerView) -> Unit,
) {
    val channel = channels.getOrElse(channelIndex) { CameraChannel(channelIndex, profile.channelName(channelIndex)) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .canseiAmbient()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CanseiIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                background = Color.Transparent,
                borderColor = OutlineSoft,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = Paper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${channel.numberLabel}  ·  ${profile.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (profile.isDemo) DemoTag()
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // Video stage
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .border(1.dp, OutlineSoft, RoundedCornerShape(22.dp)),
            ) {
                CanseiPlayerSurface(
                    player = player,
                    onViewReady = onPlayerViewReady,
                    modifier = Modifier.fillMaxSize(),
                )

                val isReady = playbackState == Player.STATE_READY
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent))),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)))),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (playerError == null && isReady) {
                        LiveIndicator()
                    } else if (playerError == null) {
                        Pill(
                            text = "CONNECTING",
                            background = Color(0xB80A0D0C),
                            contentColor = Paper.copy(alpha = 0.9f),
                            borderColor = Color.White.copy(alpha = 0.12f),
                            style = MonoLabel.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                            leading = { Dot(color = Amber, size = 6.dp) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (playerError == null) {
                        Pill(
                            text = if (profile.isDemo) "DEMO LOOP" else "${quality.label.uppercase()} STREAM",
                            background = Color(0xB80A0D0C),
                            contentColor = Paper.copy(alpha = 0.88f),
                            borderColor = Color.White.copy(alpha = 0.12f),
                            style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.0.sp),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(start = 14.dp, end = 14.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Paper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (profile.isDemo) "Demo footage" else "${profile.brandLabel} · ${quality.label} stream",
                            style = MaterialTheme.typography.bodySmall,
                            color = Paper.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = now.format(TimeFormats.HOUR_MINUTE_SECOND),
                        style = MonoTime,
                        color = Paper,
                    )
                }

                if (playerError == null && playbackState != Player.STATE_READY) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = Lime,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Connecting to stream…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Paper.copy(alpha = 0.88f),
                        )
                    }
                }

                if (playerError != null) {
                    LiveErrorOverlay(
                        error = playerError,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CanseiIconButton(
                    icon = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (muted) "Unmute" else "Mute",
                    onClick = onToggleMute,
                )
                StreamQualityToggle(quality = quality, onQualityChange = onQualityChange)
                CanseiIconButton(
                    icon = Icons.Rounded.PhotoCamera,
                    contentDescription = "Save snapshot",
                    onClick = onSnapshot,
                )
                Spacer(Modifier.weight(1f))
                CanseiIconButton(
                    icon = Icons.Rounded.Fullscreen,
                    contentDescription = "Fullscreen",
                    onClick = onFullscreen,
                    tint = Lime,
                )
            }

            // Camera strip
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionEyebrow("CAMERAS", color = Muted)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (profile.isDemo) "Demo footage · looping" else "${profile.channelCount} channels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedDim,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Show every camera at once in a two-column grid (2×2 for a 4-channel DVR).
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    channels.chunked(2).forEach { rowChannels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowChannels.forEach { channelItem ->
                                ChannelSelectorCard(
                                    channel = channelItem,
                                    selected = channelItem.index == channelIndex,
                                    onClick = { onSelectChannel(channelItem.index) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowChannels.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                if (profile.supportsRecordingSearch) {
                    Surface(
                        onClick = { onOpenPlayback(channelIndex) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CanseiSurface,
                        border = BorderStroke(1.dp, OutlineSoft),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RoundIconTile(icon = Icons.Rounded.History, tint = Lime)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Review recordings",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Paper,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "See what this camera recorded",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Lime),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open playback",
                                    tint = OnLime,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                } else {
                    CardSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            RoundIconTile(
                                icon = Icons.Rounded.Info,
                                tint = Amber,
                                background = Amber.copy(alpha = 0.12f),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live view only",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Paper,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "This connection doesn't expose recording search. Recorded playback works with Hikvision (ISAPI), Dahua (CGI) and XMeye/DVRIP DVRs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            CardSurface(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StreamInfoCell(
                        label = "Stream",
                        value = quality.label,
                        modifier = Modifier.weight(0.8f),
                    )
                    StreamInfoCell(
                        label = "Transport",
                        value = if (profile.isDemo) "Local loop" else "RTSP / TCP",
                        modifier = Modifier.weight(1.1f),
                    )
                    StreamInfoCell(
                        label = "Source",
                        value = if (profile.isDemo) "Demo DVR" else profile.host,
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun StreamInfoCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MonoLabel.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp),
            color = MutedDim,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MonoBody.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = Paper,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FullscreenLiveContent(
    profile: DvrProfile,
    channels: List<CameraChannel>,
    channelIndex: Int,
    quality: StreamQuality,
    muted: Boolean,
    now: LocalDateTime,
    playbackState: Int,
    playerError: PlaybackException?,
    player: ExoPlayer,
    chromeVisible: Boolean,
    gridMode: Boolean,
    onExit: () -> Unit,
    onToggleChrome: () -> Unit,
    onToggleMute: () -> Unit,
    onQualityChange: (StreamQuality) -> Unit,
    onSnapshot: () -> Unit,
    onRetry: () -> Unit,
    onSelectChannel: (Int) -> Unit,
    onGridSelectChannel: (Int) -> Unit,
    onToggleGrid: () -> Unit,
    onPlayerViewReady: (PlayerView) -> Unit,
) {
    val channel = channels.getOrElse(channelIndex) { CameraChannel(channelIndex, profile.channelName(channelIndex)) }
    val interactionSource = remember { MutableInteractionSource() }
    val isReady = playbackState == Player.STATE_READY
    val gridTotal = channels.size.coerceAtMost(4)
    var gridReadyCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(gridMode) {
        if (!gridMode) gridReadyCount = 0
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (gridMode) {
            FullscreenCameraGrid(
                profile = profile,
                channels = channels,
                quality = quality,
                muted = muted,
                selectedChannel = channelIndex,
                onSelectChannel = onGridSelectChannel,
                onToggleChrome = onToggleChrome,
                onReadyCountChanged = { gridReadyCount = it },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CanseiPlayerSurface(
                player = player,
                onViewReady = onPlayerViewReady,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onToggleChrome,
                    ),
            )

            if (playerError == null && !isReady) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).size(34.dp),
                    color = Lime,
                    strokeWidth = 2.5.dp,
                )
            }

            if (playerError != null) {
                LiveErrorOverlay(
                    error = playerError,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CanseiIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Exit fullscreen",
                        onClick = onExit,
                        background = Color(0x660A0D0C),
                        borderColor = Color.White.copy(alpha = 0.16f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (gridMode) "All cameras" else channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Paper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (gridMode) {
                                "$gridTotal cameras  ·  ${now.format(TimeFormats.HOUR_MINUTE_SECOND)}"
                            } else {
                                "${channel.numberLabel}  ·  ${now.format(TimeFormats.HOUR_MINUTE_SECOND)}"
                            },
                            style = MonoBody,
                            color = Paper.copy(alpha = 0.72f),
                        )
                    }
                    if (gridMode) {
                        when {
                            gridTotal > 0 && gridReadyCount >= gridTotal -> LiveIndicator()
                            gridReadyCount > 0 -> Pill(
                                text = "$gridReadyCount / $gridTotal LIVE",
                                background = Color(0xB80A0D0C),
                                contentColor = Paper.copy(alpha = 0.9f),
                                borderColor = Color.White.copy(alpha = 0.12f),
                                style = MonoLabel.copy(fontSize = 10.sp),
                                leading = { Dot(color = Lime, size = 6.dp) },
                            )
                            else -> Pill(
                                text = "CONNECTING",
                                background = Color(0xB80A0D0C),
                                contentColor = Paper.copy(alpha = 0.9f),
                                borderColor = Color.White.copy(alpha = 0.12f),
                                style = MonoLabel.copy(fontSize = 10.sp),
                                leading = { Dot(color = Amber, size = 6.dp) },
                            )
                        }
                    } else if (playerError == null && isReady) {
                        LiveIndicator()
                    } else if (playerError == null) {
                        Pill(
                            text = "CONNECTING",
                            background = Color(0xB80A0D0C),
                            contentColor = Paper.copy(alpha = 0.9f),
                            borderColor = Color.White.copy(alpha = 0.12f),
                            style = MonoLabel.copy(fontSize = 10.sp),
                            leading = { Dot(color = Amber, size = 6.dp) },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CanseiIconButton(
                        icon = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (muted) "Unmute" else "Mute",
                        onClick = onToggleMute,
                        background = Color(0x660A0D0C),
                        borderColor = Color.White.copy(alpha = 0.16f),
                    )
                    StreamQualityToggle(quality = quality, onQualityChange = onQualityChange)
                    CanseiIconButton(
                        icon = Icons.Rounded.GridView,
                        contentDescription = if (gridMode) "Show single camera" else "Show all cameras",
                        onClick = onToggleGrid,
                        tint = if (gridMode) Lime else Paper,
                        background = Color(0x660A0D0C),
                        borderColor = if (gridMode) Lime.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                    )
                    if (!gridMode) {
                        CanseiIconButton(
                            icon = Icons.Rounded.PhotoCamera,
                            contentDescription = "Save snapshot",
                            onClick = onSnapshot,
                            background = Color(0x660A0D0C),
                            borderColor = Color.White.copy(alpha = 0.16f),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (!gridMode && channels.size > 1) {
                        CanseiIconButton(
                            icon = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous camera",
                            onClick = { onSelectChannel((channelIndex - 1 + channels.size) % channels.size) },
                            background = Color(0x660A0D0C),
                            borderColor = Color.White.copy(alpha = 0.16f),
                        )
                        Text(
                            text = "${channelIndex + 1} / ${channels.size}",
                            style = MonoBody,
                            color = Paper.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        CanseiIconButton(
                            icon = Icons.Rounded.ChevronRight,
                            contentDescription = "Next camera",
                            onClick = { onSelectChannel((channelIndex + 1) % channels.size) },
                            background = Color(0x660A0D0C),
                            borderColor = Color.White.copy(alpha = 0.16f),
                        )
                    }
                    CanseiIconButton(
                        icon = Icons.Rounded.FullscreenExit,
                        contentDescription = "Exit fullscreen",
                        onClick = onExit,
                        tint = Lime,
                        background = Color(0x660A0D0C),
                        borderColor = Color.White.copy(alpha = 0.16f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenCameraGrid(
    profile: DvrProfile,
    channels: List<CameraChannel>,
    quality: StreamQuality,
    muted: Boolean,
    selectedChannel: Int,
    onSelectChannel: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    onReadyCountChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val gridChannels = remember(channels) { channels.take(4) }
    val players = remember(profile, quality, gridChannels) {
        gridChannels.associate { channel ->
            channel.index to PlayerSupport.createPlayer(context, muted = true)
        }
    }
    DisposableEffect(players) {
        onDispose {
            players.values.forEach { gridPlayer -> runCatching { gridPlayer.release() } }
        }
    }
    LaunchedEffect(players) {
        val preparedProfile = profile.copy(host = DvrService.normalizeHost(profile.host))
        players.forEach { (index, gridPlayer) ->
            gridPlayer.volume = 0f
            if (profile.isDemo) {
                gridPlayer.repeatMode = Player.REPEAT_MODE_ONE
                val uri = "android.resource://${context.packageName}/${DemoCatalog.clipRes(index)}"
                gridPlayer.setMediaSource(PlayerSupport.localSource(context, uri))
            } else {
                gridPlayer.repeatMode = Player.REPEAT_MODE_OFF
                val url = StreamUrls.liveUrl(preparedProfile, index, quality)
                gridPlayer.setMediaSource(PlayerSupport.rtspSource(url))
            }
            gridPlayer.prepare()
            gridPlayer.playWhenReady = true
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, players) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> players.values.forEach { it.playWhenReady = true }
                Lifecycle.Event.ON_STOP -> players.values.forEach { it.playWhenReady = false }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(muted, selectedChannel, players) {
        players.forEach { (index, gridPlayer) ->
            gridPlayer.volume = if (!muted && index == selectedChannel) 1f else 0f
        }
    }
    var readyCount by remember(players) { mutableIntStateOf(0) }
    DisposableEffect(players) {
        val ready = mutableMapOf<Int, Boolean>()
        val listeners = players.map { (index, gridPlayer) ->
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    ready[index] = state == Player.STATE_READY
                    readyCount = ready.values.count { it }
                }
            }
            gridPlayer.addListener(listener)
            index to listener
        }
        onDispose {
            listeners.forEach { (index, listener) -> players[index]?.removeListener(listener) }
        }
    }
    LaunchedEffect(readyCount, gridChannels.size) {
        onReadyCountChanged(readyCount)
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onToggleChrome,
                ),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            gridChannels.chunked(2).forEach { rowChannels ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rowChannels.forEach { channel ->
                        GridCameraTile(
                            player = players[channel.index],
                            channel = channel,
                            selected = channel.index == selectedChannel,
                            onClick = { onSelectChannel(channel.index) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    if (rowChannels.size == 1) {
                        Spacer(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCameraTile(
    player: ExoPlayer?,
    channel: CameraChannel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var state by remember(player) { mutableIntStateOf(Player.STATE_BUFFERING) }
    var error by remember(player) { mutableStateOf<PlaybackException?>(null) }
    DisposableEffect(player) {
        if (player == null) {
            onDispose {}
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(newState: Int) {
                    state = newState
                }

                override fun onPlayerError(playerError: PlaybackException) {
                    error = playerError
                    state = Player.STATE_IDLE
                }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
            .border(
                1.dp,
                if (selected) Lime.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.10f),
                RoundedCornerShape(8.dp),
            )
            .clickable(
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick,
            ),
    ) {
        if (player != null) {
            CanseiPlayerSurface(
                player = player,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (error != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = LiveBright,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = Paper.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                )
            }
        } else if (state != Player.STATE_READY) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(22.dp),
                color = Lime,
                strokeWidth = 2.dp,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                    ),
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (error == null) Lime else LiveBright),
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Paper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StreamQualityToggle(
    quality: StreamQuality,
    onQualityChange: (StreamQuality) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = CanvasToggleBackground,
        border = BorderStroke(1.dp, Outline),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StreamQuality.entries.forEach { option ->
                val selected = option == quality
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Lime else Color.Transparent)
                        .clickable(
                            enabled = !selected,
                            role = androidx.compose.ui.semantics.Role.Tab,
                            onClick = { onQualityChange(option) },
                        )
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) OnLime else Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveErrorOverlay(
    error: PlaybackException,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(Color(0xFF0E1311))
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(LiveWash)
                    .border(1.dp, LiveBright.copy(alpha = 0.3f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = LiveBright,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Stream unavailable",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Paper,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = PlayerSupport.friendlyError(error),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            CanseiPrimaryButton(
                text = "Retry",
                onClick = onRetry,
                leadingIcon = Icons.Rounded.Refresh,
                modifier = Modifier.width(150.dp),
            )
        }
    }
}

@Composable
private fun ChannelSelectorCard(
    channel: CameraChannel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Lime.copy(alpha = 0.10f) else CanseiSurface,
        border = BorderStroke(1.dp, if (selected) Lime.copy(alpha = 0.72f) else OutlineSoft),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Lime else SurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (channel.index + 1).toString().padStart(2, '0'),
                    style = MonoLabel.copy(fontSize = 11.sp, letterSpacing = 0.4.sp),
                    color = if (selected) OnLime else Muted,
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Lime else Paper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (selected) "Watching" else "Camera",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) Paper.copy(alpha = 0.7f) else MutedDim,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CanseiPlayerSurface(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
    onViewReady: (PlayerView) -> Unit = {},
) {
    AndroidView(
        factory = { context ->
            val view = LayoutInflater.from(context).inflate(R.layout.view_player, null) as PlayerView
            view.player = player
            view.setShutterBackgroundColor(android.graphics.Color.BLACK)
            onViewReady(view)
            view
        },
        update = { view -> view.player = player },
        onRelease = { view -> view.player = null },
        modifier = modifier,
    )
}

private val CanvasToggleBackground = Color(0xB3141A17)

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
