package com.scrambledbytes.canseicctv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.data.AppPreferences
import com.scrambledbytes.canseicctv.data.CameraChannel
import com.scrambledbytes.canseicctv.data.DvrBrand
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.StreamQuality
import com.scrambledbytes.canseicctv.data.TimeFormats
import com.scrambledbytes.canseicctv.net.DvrService
import com.scrambledbytes.canseicctv.net.StreamUrls
import com.scrambledbytes.canseicctv.player.PlayerSupport
import com.scrambledbytes.canseicctv.ui.components.BrandLockup
import com.scrambledbytes.canseicctv.ui.components.CanseiIconButton
import com.scrambledbytes.canseicctv.ui.components.DemoTag
import com.scrambledbytes.canseicctv.ui.components.Dot
import com.scrambledbytes.canseicctv.ui.components.LiveIndicator
import com.scrambledbytes.canseicctv.ui.components.Pill
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.theme.Amber
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.MonoBody
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.MonoTime
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface as CanseiSurface
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigh
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigher
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.LocalDateTime

@Composable
fun LiveWallScreen(
    profile: DvrProfile,
    preferences: AppPreferences,
    viewModel: MainViewModel,
    onCameraClick: (Int) -> Unit,
    onOpenPlayback: () -> Unit,
) {
    val channels = remember(profile.id, profile.channelCount, profile.channelNames) {
        profile.channelIndices.map { CameraChannel(it, profile.channelName(it)) }
    }
    var refreshTick by remember(profile.id) { mutableIntStateOf(0) }
    var manualRefreshTick by remember(profile.id) { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }
    LaunchedEffect(profile.id, preferences.autoRefreshWall) {
        if (!preferences.autoRefreshWall) return@LaunchedEffect
        while (isActive) {
            delay(10_000)
            refreshTick += 1
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLockup(markSize = 32.dp)
            Spacer(Modifier.weight(1f))
            CanseiIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh camera previews",
                onClick = {
                    refreshTick += 1
                    manualRefreshTick += 1
                },
                background = CanseiSurface,
                borderColor = OutlineSoft,
            )
        }

        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionEyebrow(if (profile.isDemo) "DEMO · CAMERA WALL" else "CAMERA WALL")
            Spacer(Modifier.weight(1f))
            Text(
                text = now.format(TimeFormats.HOUR_MINUTE_SECOND),
                style = MonoBody,
                color = Muted,
            )
        }
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Live overview",
                style = MaterialTheme.typography.headlineLarge,
                color = Paper,
                modifier = Modifier.weight(1f),
            )
            if (profile.isDemo) DemoTag()
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(color = Lime, size = 6.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                text = profile.name,
                style = MaterialTheme.typography.titleSmall,
                color = Paper.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "  ·  ${channels.size} ${if (channels.size == 1) "camera" else "cameras"}",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }

        Spacer(Modifier.height(20.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = when {
                channels.size <= 1 -> 1
                maxWidth >= 840.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                channels.chunked(columns).forEach { rowChannels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowChannels.forEach { channel ->
                            CameraTile(
                                profile = profile,
                                channel = channel,
                                refreshTick = refreshTick,
                                manualRefreshTick = manualRefreshTick,
                                now = now,
                                viewModel = viewModel,
                                onOpen = { onCameraClick(channel.index) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowChannels.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        if (profile.supportsRecordingSearch) {
            Surface(
                onClick = onOpenPlayback,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = CanseiSurface,
                border = BorderStroke(1.dp, OutlineSoft),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Lime.copy(alpha = 0.11f))
                            .border(1.dp, Lime.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = Lime,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Review recordings",
                            style = MaterialTheme.typography.titleMedium,
                            color = Paper,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Scrub the timeline for any camera",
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
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open playback",
                            tint = com.scrambledbytes.canseicctv.ui.theme.OnLime,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = CanseiSurface,
                border = BorderStroke(1.dp, OutlineSoft),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Amber.copy(alpha = 0.10f))
                            .border(1.dp, Amber.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live view only",
                            style = MaterialTheme.typography.titleMedium,
                            color = Paper,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "This RTSP connection doesn't include recording search",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MutedDim, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Tap any camera to open its live stream",
                style = MaterialTheme.typography.bodySmall,
                color = MutedDim,
            )
        }
        Spacer(Modifier.height(104.dp))
    }
}

@Composable
private fun CameraTile(
    profile: DvrProfile,
    channel: CameraChannel,
    refreshTick: Int,
    manualRefreshTick: Int,
    now: LocalDateTime,
    viewModel: MainViewModel,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cacheKey = "${profile.id}|${channel.index}"
    val supportsSnapshots = profile.isDemo || profile.brand == DvrBrand.HIKVISION || profile.brand == DvrBrand.DAHUA
    val useLiveSubFeed = !profile.isDemo && !supportsSnapshots
    var image by remember(cacheKey) {
        mutableStateOf(viewModel.cachedSnapshot(profile.id, channel.index)?.asImageBitmap())
    }
    var loading by remember(cacheKey) { mutableStateOf(image == null && supportsSnapshots) }
    var failed by remember(cacheKey) { mutableStateOf(false) }
    var liveStatus by remember(cacheKey) { mutableStateOf(LivePreviewStatus.CONNECTING) }

    LaunchedEffect(cacheKey, refreshTick) {
        if (!supportsSnapshots) {
            loading = false
            return@LaunchedEffect
        }
        if (refreshTick == 0 && image != null) return@LaunchedEffect
        if (image == null) loading = true
        val bitmap = viewModel.loadSnapshot(profile, channel.index, force = refreshTick > 0)
        if (bitmap != null) {
            image = bitmap.asImageBitmap()
            failed = false
        } else if (image == null) {
            failed = true
        }
        loading = false
    }

    val hasFeed = if (useLiveSubFeed) liveStatus == LivePreviewStatus.LIVE else image != null
    val loadingPreview = if (useLiveSubFeed) liveStatus == LivePreviewStatus.CONNECTING else loading

    Surface(
        onClick = onOpen,
        modifier = modifier.aspectRatio(1.36f),
        shape = RoundedCornerShape(20.dp),
        color = CanseiSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (useLiveSubFeed) {
                LiveSubFeedSurface(
                    profile = profile,
                    channelIndex = channel.index,
                    retryTick = manualRefreshTick,
                    onStatusChange = { liveStatus = it },
                    modifier = Modifier.fillMaxSize(),
                )
                if (liveStatus != LivePreviewStatus.LIVE) {
                    PreviewPlaceholder(
                        loading = liveStatus == LivePreviewStatus.CONNECTING,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                val currentImage = image
                if (currentImage != null) {
                    Image(
                        bitmap = currentImage,
                        contentDescription = "${channel.name} preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    PreviewPlaceholder(
                        loading = loading,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Scrims keep overlays legible over any frame.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasFeed) {
                    LiveIndicator(compact = true)
                } else {
                    Pill(
                        text = if (loadingPreview) "LOADING" else "NO PREVIEW",
                        background = Color(0xB80A0D0C),
                        contentColor = Paper.copy(alpha = 0.85f),
                        borderColor = Color.White.copy(alpha = 0.12f),
                        style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.1.sp),
                        leading = { Dot(color = if (loadingPreview) Lime else Amber, size = 5.dp) },
                    )
                }
                Spacer(Modifier.weight(1f))
                Pill(
                    text = channel.numberLabel,
                    background = Color(0xB80A0D0C),
                    contentColor = Paper.copy(alpha = 0.9f),
                    borderColor = Color.White.copy(alpha = 0.12f),
                    style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.0.sp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 10.dp, bottom = 10.dp),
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
                    if (hasFeed) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = now.format(TimeFormats.HOUR_MINUTE_SECOND),
                            style = MonoBody.copy(fontSize = 10.sp, lineHeight = 13.sp),
                            color = Paper.copy(alpha = 0.72f),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (hasFeed) Lime else SurfaceHigh)
                        .border(
                            1.dp,
                            if (hasFeed) Color.Transparent else Color.White.copy(alpha = 0.14f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Open ${channel.name} live",
                        tint = if (hasFeed) com.scrambledbytes.canseicctv.ui.theme.OnLime else Paper,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}


private const val PREVIEW_TIMEOUT_MS = 5_000L

private enum class LivePreviewStatus {
    CONNECTING,
    LIVE,
    FAILED,
}

/**
 * Plays the camera's low-bandwidth Sub RTSP stream in a Camera Wall tile. The
 * caller gets a short connecting timeout and an error state so a broken stream
 * falls back to the placeholder instead of spinning forever.
 */
@Composable
private fun LiveSubFeedSurface(
    profile: DvrProfile,
    channelIndex: Int,
    retryTick: Int,
    onStatusChange: (LivePreviewStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var attempt by remember(profile.id, channelIndex) { mutableIntStateOf(0) }
    var status by remember(profile.id, channelIndex) { mutableStateOf(LivePreviewStatus.CONNECTING) }
    val player = remember(profile.id, channelIndex, attempt) {
        PlayerSupport.createPlayer(context, muted = true)
    }
    val url = remember(profile, channelIndex) {
        StreamUrls.liveUrl(
            profile.copy(host = DvrService.normalizeHost(profile.host)),
            channelIndex,
            StreamQuality.SUB,
        )
    }

    LaunchedEffect(status) {
        onStatusChange(status)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    status = LivePreviewStatus.LIVE
                } else if (state == Player.STATE_ENDED) {
                    status = LivePreviewStatus.FAILED
                    runCatching { player.stop() }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                status = LivePreviewStatus.FAILED
                runCatching { player.stop() }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            runCatching { player.release() }
        }
    }

    LaunchedEffect(player) {
        status = LivePreviewStatus.CONNECTING
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.setMediaSource(PlayerSupport.rtspSource(url, timeoutMs = PREVIEW_TIMEOUT_MS))
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(player) {
        delay(PREVIEW_TIMEOUT_MS)
        if (status == LivePreviewStatus.CONNECTING) {
            status = LivePreviewStatus.FAILED
            runCatching { player.stop() }
        }
    }

    LaunchedEffect(retryTick) {
        // Tapping the wall refresh button retries failed tiles; healthy feeds
        // keep playing without being reconnected.
        if (retryTick > 0 && status == LivePreviewStatus.FAILED) {
            attempt += 1
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (status != LivePreviewStatus.FAILED) player.playWhenReady = true
                Lifecycle.Event.ON_STOP -> player.playWhenReady = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CanseiPlayerSurface(
        player = player,
        modifier = modifier,
    )
}

@Composable
private fun PreviewPlaceholder(
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(SurfaceHigher, SurfaceHigh, Ink),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Lime,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Loading preview",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    fontSize = 11.sp,
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = MutedDim,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Preview unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
