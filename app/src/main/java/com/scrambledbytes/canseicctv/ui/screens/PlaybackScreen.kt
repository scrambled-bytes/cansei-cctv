package com.scrambledbytes.canseicctv.ui.screens

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.data.CameraChannel
import com.scrambledbytes.canseicctv.data.DemoCatalog
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.RecordingClip
import com.scrambledbytes.canseicctv.data.TimeFormats
import com.scrambledbytes.canseicctv.net.DvrService
import com.scrambledbytes.canseicctv.net.StreamUrls
import com.scrambledbytes.canseicctv.player.GallerySaver
import com.scrambledbytes.canseicctv.player.PlayerSupport
import com.scrambledbytes.canseicctv.player.XmeyeClipPreparer
import com.scrambledbytes.canseicctv.ui.components.CanseiIconButton
import com.scrambledbytes.canseicctv.ui.components.CanseiPrimaryButton
import com.scrambledbytes.canseicctv.ui.components.CardSurface
import com.scrambledbytes.canseicctv.ui.components.DemoTag
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.components.canseiAmbient
import com.scrambledbytes.canseicctv.ui.theme.Amber
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.InkRaised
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.io.File
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlaybackScreen(
    profile: DvrProfile,
    selectedChannel: Int,
    onSelectedChannelChange: (Int) -> Unit,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val channels = remember(profile.id, profile.channelCount, profile.channelNames) {
        profile.channelIndices.map { CameraChannel(it, profile.channelName(it)) }
    }
    val safeChannel = selectedChannel.coerceIn(0, (channels.size - 1).coerceAtLeast(0))
    val today = LocalDate.now()
    var selectedDateEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedDateEpoch)
    var showDatePicker by remember { mutableStateOf(false) }

    var clips by remember { mutableStateOf<List<RecordingClip>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var activeClip by remember { mutableStateOf<RecordingClip?>(null) }
    var requestedStart by remember { mutableStateOf<LocalDateTime?>(null) }
    var playNonce by remember { mutableIntStateOf(0) }
    var playIntent by remember { mutableStateOf(false) }
    var isReady by remember { mutableStateOf(false) }
    var isEnded by remember { mutableStateOf(false) }
    var pendingStartAnchor by remember { mutableStateOf(false) }
    var anchorClock by remember { mutableStateOf<LocalDateTime?>(null) }
    var anchorRealtime by remember { mutableStateOf(0L) }
    var clock by remember { mutableStateOf<LocalDateTime?>(null) }
    var playerError by remember { mutableStateOf<PlaybackException?>(null) }
    var dragMinutes by remember { mutableStateOf<Float?>(null) }
    var manualCursor by remember { mutableStateOf<Float?>(null) }
    var timelineMessage by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var lastMessage by remember { mutableStateOf("") }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var clipPreparing by remember { mutableStateOf(false) }
    var clipPrepareStage by remember { mutableStateOf("") }
    var clipDownloadProgress by remember { mutableStateOf<Int?>(null) }
    var prepareError by remember { mutableStateOf<String?>(null) }
    var prepareRetryNonce by remember { mutableIntStateOf(0) }
    var preparedClipId by remember { mutableStateOf<String?>(null) }
    var activeLocalFile by remember { mutableStateOf<File?>(null) }
    var windowStart by remember { mutableStateOf<LocalDateTime?>(null) }
    var windowEnd by remember { mutableStateOf<LocalDateTime?>(null) }
    var nextWindowFile by remember { mutableStateOf<File?>(null) }
    var nextWindowStart by remember { mutableStateOf<LocalDateTime?>(null) }
    var nextWindowEnd by remember { mutableStateOf<LocalDateTime?>(null) }
    var windowEnded by remember { mutableStateOf(false) }

    val player = remember(profile.id) { PlayerSupport.createPlayer(context, muted = true) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> {
                        val clip = activeClip
                        if (clip != null && pendingStartAnchor) {
                            val start = requestedStart ?: clip.start
                            anchorClock = start
                            anchorRealtime = SystemClock.elapsedRealtime()
                            clock = start
                            pendingStartAnchor = false
                        }
                        isReady = true
                        isEnded = false
                        windowEnded = false
                    }
                    Player.STATE_ENDED -> {
                        val clip = activeClip
                        if (clip != null) {
                            isReady = false
                            if (clip.isDvrIpClip) {
                                val wEnd = windowEnd
                                if (wEnd != null && wEnd.isBefore(clip.end)) {
                                    // End of the locally downloaded window, not the clip.
                                    clock = wEnd
                                    windowEnded = true
                                } else {
                                    isEnded = true
                                    playIntent = false
                                    windowEnded = false
                                    clock = clip.end
                                }
                            } else {
                                isEnded = true
                                playIntent = false
                                clock = clip.end
                            }
                        }
                    }
                    Player.STATE_IDLE -> {
                        if (playerError != null) isReady = false
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error
                playIntent = false
                isReady = false
                pendingStartAnchor = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Reset and fetch whenever the camera, date or retry token changes.
    LaunchedEffect(profile.id, safeChannel, selectedDateEpoch, reloadNonce) {
        activeClip = null
        requestedStart = null
        playIntent = false
        isReady = false
        isEnded = false
        pendingStartAnchor = false
        playerError = null
        clock = null
        anchorClock = null
        dragMinutes = null
        manualCursor = null
        timelineMessage = null
        clipPreparing = false
        clipPrepareStage = ""
        clipDownloadProgress = null
        prepareError = null
        preparedClipId = null
        activeLocalFile = null
        windowStart = null
        windowEnd = null
        nextWindowFile = null
        nextWindowStart = null
        nextWindowEnd = null
        windowEnded = false
        player.stop()
        player.clearMediaItems()

        loading = true
        loadError = null
        clips = emptyList()
        val result = viewModel.loadRecordings(profile, safeChannel, selectedDate)
        result.onSuccess { list ->
            clips = list
            loading = false
        }.onFailure { error ->
            loadError = MainViewModel.errorMessage(error)
            loading = false
        }
    }

    // Prepare the selected recording. Hikvision/Dahua get a fresh RTSP playback
    // session for the requested window; XMeye/DVRIP clips fetch a short local
    // time window (around the requested moment) that is remuxed and played
    // locally; demo mode loops the bundled clip.
    LaunchedEffect(activeClip?.id, requestedStart, playNonce, prepareRetryNonce) {
        val clip = activeClip
        if (clip == null) {
            player.stop()
            player.clearMediaItems()
            isReady = false
            isEnded = false
            pendingStartAnchor = false
            preparedClipId = null
            activeLocalFile = null
            windowStart = null
            windowEnd = null
            nextWindowFile = null
            nextWindowStart = null
            nextWindowEnd = null
            windowEnded = false
            clipPreparing = false
            clipDownloadProgress = null
            prepareError = null
            return@LaunchedEffect
        }
        val start = clampToClip(requestedStart ?: clip.start, clip)
        if (clip.isDvrIpClip) {
            val preparedFile = activeLocalFile
            val wStart = windowStart
            val wEnd = windowEnd
            if (preparedClipId == clip.id && preparedFile != null && preparedFile.isFile &&
                wStart != null && wEnd != null && !start.isBefore(wStart) && start.isBefore(wEnd)
            ) {
                // The local window already covers this moment: cheap local seek.
                val maxMs = Duration.between(wStart, wEnd).toMillis().coerceAtLeast(0L)
                val offsetMs = Duration.between(wStart, start).toMillis().coerceIn(0L, maxMs)
                playerError = null
                isEnded = false
                windowEnded = false
                pendingStartAnchor = false
                anchorClock = start
                anchorRealtime = SystemClock.elapsedRealtime()
                clock = start
                player.volume = 0f
                player.seekTo(offsetMs)
                player.playWhenReady = playIntent
                return@LaunchedEffect
            }

            val newWindowStart = start
            val maxEnd = start.plusSeconds(XmeyeClipPreparer.WINDOW_SECONDS)
            val newWindowEnd = if (maxEnd.isAfter(clip.end)) clip.end else maxEnd
            clipPreparing = true
            clipPrepareStage = "Downloading"
            clipDownloadProgress = 0
            prepareError = null
            playerError = null
            preparedClipId = null
            activeLocalFile = null
            windowStart = null
            windowEnd = null
            nextWindowFile = null
            nextWindowStart = null
            nextWindowEnd = null
            windowEnded = false
            isReady = false
            isEnded = false
            pendingStartAnchor = false
            clock = start
            player.stop()
            player.clearMediaItems()
            val job = currentCoroutineContext()[Job]
            try {
                val handler = Handler(Looper.getMainLooper())
                val preparedProfile = profile.copy(host = DvrService.normalizeHost(profile.host))
                val file = withContext(Dispatchers.IO) {
                    XmeyeClipPreparer.prepareWindow(
                        context = context.applicationContext,
                        profile = preparedProfile,
                        clip = clip,
                        windowStart = newWindowStart,
                        windowEnd = newWindowEnd,
                        onProgress = { pct ->
                            handler.post {
                                if (activeClip?.id == clip.id && requestedStart == start) clipDownloadProgress = pct
                            }
                        },
                        onStage = { stage ->
                            handler.post {
                                if (activeClip?.id == clip.id && requestedStart == start) clipPrepareStage = stage
                            }
                        },
                        isCancelled = { job?.isActive != true },
                    )
                }
                if (activeClip?.id != clip.id || requestedStart != start) {
                    return@LaunchedEffect
                }
                windowStart = newWindowStart
                windowEnd = newWindowEnd
                activeLocalFile = file
                preparedClipId = clip.id
                clipPreparing = false
                clipDownloadProgress = null
                prepareError = null
                playerError = null
                isEnded = false
                windowEnded = false
                isReady = false
                pendingStartAnchor = false
                anchorClock = start
                anchorRealtime = SystemClock.elapsedRealtime()
                clock = start
                player.volume = 0f
                player.repeatMode = Player.REPEAT_MODE_OFF
                player.setMediaSource(PlayerSupport.localFileSource(context, file))
                val maxMs = Duration.between(newWindowStart, newWindowEnd).toMillis().coerceAtLeast(0L)
                val offsetMs = Duration.between(newWindowStart, start).toMillis().coerceIn(0L, maxMs)
                player.seekTo(offsetMs)
                player.prepare()
                player.playWhenReady = playIntent
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (activeClip?.id == clip.id && requestedStart == start) {
                    clipPreparing = false
                    clipDownloadProgress = null
                    preparedClipId = null
                    activeLocalFile = null
                    windowStart = null
                    windowEnd = null
                    prepareError = MainViewModel.errorMessage(e)
                }
            }
            return@LaunchedEffect
        }
        preparedClipId = null
        activeLocalFile = null
        windowStart = null
        windowEnd = null
        nextWindowFile = null
        nextWindowStart = null
        nextWindowEnd = null
        windowEnded = false
        playerError = null
        isEnded = false
        isReady = false
        pendingStartAnchor = true
        clock = start
        player.volume = 0f
        if (profile.isDemo) {
            player.repeatMode = Player.REPEAT_MODE_ONE
            val uri = "android.resource://${context.packageName}/${DemoCatalog.clipRes(clip.channelIndex)}"
            player.setMediaSource(PlayerSupport.localSource(context, uri))
        } else {
            player.repeatMode = Player.REPEAT_MODE_OFF
            val url = StreamUrls.playbackUrl(
                profile = profile.copy(host = DvrService.normalizeHost(profile.host)),
                channelIndex = clip.channelIndex,
                start = start,
                end = clip.end,
                playbackPath = clip.playbackPath,
            ) ?: return@LaunchedEffect
            player.setMediaSource(PlayerSupport.rtspSource(url, timeoutMs = 14_000))
        }
        player.prepare()
        player.playWhenReady = playIntent
    }

    // Prefetch the next DVRIP window in the background while the current one
    // plays, so reaching a window boundary can continue without waiting.
    LaunchedEffect(activeClip?.id, preparedClipId, windowStart, windowEnd) {
        val clip = activeClip
        if (clip == null || !clip.isDvrIpClip || preparedClipId != clip.id) return@LaunchedEffect
        val currentStart = windowStart ?: return@LaunchedEffect
        val currentEnd = windowEnd ?: return@LaunchedEffect
        if (!currentEnd.isBefore(clip.end)) {
            nextWindowFile = null
            nextWindowStart = null
            nextWindowEnd = null
            return@LaunchedEffect
        }
        if (nextWindowFile != null && nextWindowStart == currentEnd) return@LaunchedEffect
        val nStart = currentEnd
        val maxEnd = nStart.plusSeconds(XmeyeClipPreparer.WINDOW_SECONDS)
        val nEnd = if (maxEnd.isAfter(clip.end)) clip.end else maxEnd
        val job = currentCoroutineContext()[Job]
        try {
            val preparedProfile = profile.copy(host = DvrService.normalizeHost(profile.host))
            val file = withContext(Dispatchers.IO) {
                XmeyeClipPreparer.prepareWindow(
                    context = context.applicationContext,
                    profile = preparedProfile,
                    clip = clip,
                    windowStart = nStart,
                    windowEnd = nEnd,
                    isCancelled = { job?.isActive != true },
                )
            }
            if (activeClip?.id == clip.id && windowStart == currentStart && windowEnd == currentEnd) {
                nextWindowFile = file
                nextWindowStart = nStart
                nextWindowEnd = nEnd
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Prefetch is best-effort; the boundary handler retries it synchronously.
        }
    }

    // When a local DVRIP window reaches its end, continue with the prefetched
    // next window (or reload a fresh window at this time if it isn't ready).
    LaunchedEffect(windowEnded, windowEnd, activeClip?.id, nextWindowFile, nextWindowStart) {
        val clip = activeClip
        if (!windowEnded || clip == null || !clip.isDvrIpClip) return@LaunchedEffect
        val currentEnd = windowEnd ?: return@LaunchedEffect
        if (!currentEnd.isBefore(clip.end)) {
            windowEnded = false
            isEnded = true
            playIntent = false
            clock = clip.end
            return@LaunchedEffect
        }
        val file = nextWindowFile
        val nStart = nextWindowStart
        val nEnd = nextWindowEnd
        if (file != null && file.isFile && nStart == currentEnd && nEnd != null) {
            nextWindowFile = null
            nextWindowStart = null
            nextWindowEnd = null
            windowStart = nStart
            windowEnd = nEnd
            activeLocalFile = file
            requestedStart = nStart
            windowEnded = false
            isReady = false
            isEnded = false
            playerError = null
            pendingStartAnchor = false
            anchorClock = nStart
            anchorRealtime = SystemClock.elapsedRealtime()
            clock = nStart
            player.volume = 0f
            player.setMediaSource(PlayerSupport.localFileSource(context, file))
            player.seekTo(0L)
            player.prepare()
            player.playWhenReady = playIntent
        } else {
            windowEnded = false
            requestedStart = currentEnd
        }
    }

    // Advance the on-screen playback clock once the stream is ready.
    LaunchedEffect(activeClip?.id, playNonce, playIntent, isReady) {
        val clip = activeClip ?: return@LaunchedEffect
        if (!playIntent || !isReady) return@LaunchedEffect
        while (isActive) {
            if (clip.isDvrIpClip) {
                val base = windowStart ?: clip.start
                val wEnd = windowEnd ?: clip.end
                val posMs = player.currentPosition.coerceAtLeast(0L)
                var next = base.plusNanos(posMs * 1_000_000L)
                if (next.isAfter(wEnd)) next = wEnd
                if (!next.isBefore(clip.end)) {
                    clock = clip.end
                    playIntent = false
                    isEnded = true
                    player.pause()
                    break
                }
                clock = next
                delay(200)
                continue
            }
            val base = anchorClock ?: requestedStart ?: clip.start
            val elapsed = ((SystemClock.elapsedRealtime() - anchorRealtime).coerceAtLeast(0L)) / 1000L
            val next = base.plusSeconds(elapsed)
            if (!next.isBefore(clip.end)) {
                clock = clip.end
                playIntent = false
                isEnded = true
                player.pause()
                break
            }
            clock = next
            delay(200)
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            lastMessage = message.orEmpty()
            delay(3200)
            message = null
        }
    }
    LaunchedEffect(timelineMessage) {
        if (timelineMessage != null) {
            delay(3600)
            timelineMessage = null
        }
    }

    fun startAt(clip: RecordingClip, target: LocalDateTime) {
        val clamped = clampToClip(target, clip)
        activeClip = clip
        requestedStart = clamped
        clock = clamped
        manualCursor = null
        dragMinutes = null
        timelineMessage = null
        playerError = null
        prepareError = null
        isEnded = false
        playIntent = true
        playNonce += 1
        // Keep the player surface composed while starting playback: this brings
        // the video stage back into view when a clip row further down is tapped.
        if (listState.firstVisibleItemIndex > 3) {
            scope.launch { listState.animateScrollToItem(3) }
        }
    }

    fun pausePlayback() {
        val clip = activeClip ?: return
        if (clip.isDvrIpClip) {
            val base = windowStart ?: clip.start
            val wEnd = windowEnd ?: clip.end
            val maxMs = Duration.between(base, wEnd).toMillis().coerceAtLeast(0L)
            val next = if (isReady) {
                base.plusNanos(player.currentPosition.coerceIn(0L, maxMs) * 1_000_000L)
            } else {
                requestedStart ?: base
            }
            clock = next.coerceAtMost(clip.end)
            playIntent = false
            player.pause()
            return
        }
        val anchored = playIntent && isReady && !pendingStartAnchor
        val base = if (anchored) {
            anchorClock ?: clock ?: clip.start
        } else {
            clock ?: requestedStart ?: clip.start
        }
        val elapsed = if (anchored) {
            ((SystemClock.elapsedRealtime() - anchorRealtime).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }
        clock = base.plusSeconds(elapsed).coerceAtMost(clip.end)
        playIntent = false
        player.pause()
    }

    fun resumePlayback() {
        val clip = activeClip ?: return
        if (isEnded) {
            startAt(clip, clip.start)
            return
        }
        val target = clampToClip(clock ?: clip.start, clip)
        requestedStart = target
        clock = target
        playIntent = true
        playNonce += 1
    }

    fun retryPlayback() {
        val clip = activeClip ?: return
        playerError = null
        isEnded = false
        val target = clampToClip(clock ?: clip.start, clip)
        requestedStart = target
        playIntent = true
        if (clip.isDvrIpClip) {
            val file = activeLocalFile
            val wStart = windowStart
            val wEnd = windowEnd
            if (file != null && file.isFile && preparedClipId == clip.id && wStart != null && wEnd != null &&
                !target.isBefore(wStart) && target.isBefore(wEnd)
            ) {
                playerError = null
                prepareError = null
                windowEnded = false
                isEnded = false
                clock = target
                val maxMs = Duration.between(wStart, wEnd).toMillis().coerceAtLeast(0L)
                val offsetMs = Duration.between(wStart, target).toMillis().coerceIn(0L, maxMs)
                player.setMediaSource(PlayerSupport.localFileSource(context, file))
                player.seekTo(offsetMs)
                player.prepare()
                player.playWhenReady = true
                return
            }
            if (prepareError != null) {
                prepareError = null
                prepareRetryNonce += 1
            } else if (preparedClipId == clip.id && activeLocalFile != null) {
                playNonce += 1
            } else {
                prepareRetryNonce += 1
            }
            return
        }
        playNonce += 1
    }

    fun jumpBy(seconds: Long) {
        val clip = activeClip ?: return
        val current = clock ?: clip.start
        startAt(clip, current.plusSeconds(seconds))
    }

    fun togglePlayback() {
        val clip = activeClip ?: return
        when {
            prepareError != null -> retryPlayback()
            playerError != null -> retryPlayback()
            clipPreparing -> {
                playIntent = !playIntent
            }
            isEnded -> startAt(clip, clip.start)
            playIntent -> pausePlayback()
            else -> resumePlayback()
        }
    }

    fun seekFromTimeline(minute: Float) {
        val target = TimeFormats.dateTime(selectedDate, minute)
        val clip = clips.firstOrNull { !target.isBefore(it.start) && target.isBefore(it.end) }
            ?: clips.firstOrNull { target == it.end }
        if (clip != null) {
            startAt(clip, target)
        } else {
            timelineMessage = "No recording at ${TimeFormats.minuteLabel(minute)} on this camera."
            if (activeClip == null) manualCursor = minute
        }
    }

    fun capturePlaybackFrame() {
        PlayerSupport.captureFrame(playerView) { bitmap: Bitmap? ->
            if (bitmap == null) {
                message = "Couldn't capture a frame yet"
                return@captureFrame
            }
            scope.launch {
                val slug = profile.name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                    .ifBlank { "dvr" }
                val stamp = (clock ?: LocalDateTime.now()).format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                val baseName = "cansei_${slug}_ch${safeChannel + 1}_$stamp"
                val result = withContext(Dispatchers.IO) {
                    GallerySaver.saveSnapshot(context, bitmap, baseName)
                }
                message = if (result.saved) "Snapshot saved to ${result.location}" else "Couldn't save snapshot"
            }
        }
    }

    val isPlaying = playIntent && !isEnded && playerError == null && prepareError == null && !clipPreparing
    val cursorMinutes: Float? = dragMinutes
        ?: clock?.let { TimeFormats.minuteOfDay(it) }
        ?: manualCursor
    val totalSeconds = remember(clips) { clips.sumOf { it.durationSeconds } }
    val activeChannel = channels.getOrElse(safeChannel) { CameraChannel(safeChannel, profile.channelName(safeChannel)) }

    Box(modifier = Modifier.fillMaxSize().canseiAmbient()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionEyebrow(if (profile.isDemo) "DEMO · PLAYBACK" else "PLAYBACK")
                        Spacer(Modifier.weight(1f))
                        if (profile.isDemo) DemoTag()
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Recorded footage",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Paper,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Pick a camera and date, then tap a block or clip.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }

            item(key = "channels") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(channels, key = { it.index }) { channel ->
                        val selected = channel.index == safeChannel
                        Surface(
                            onClick = { onSelectedChannelChange(channel.index) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) Lime else CanseiSurface,
                            border = BorderStroke(1.dp, if (selected) Lime else OutlineSoft),
                        ) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) OnLime else Paper,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            item(key = "dates") {
                DateStrip(
                    today = today,
                    selectedDate = selectedDate,
                    onSelect = { selectedDateEpoch = it.toEpochDay() },
                    onOpenCalendar = { showDatePicker = true },
                )
            }

            item(key = "player") {
                Column {
                    // Video stage
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.Black)
                            .border(1.dp, OutlineSoft, RoundedCornerShape(22.dp)),
                    ) {
                        CanseiPlayerSurface(
                            player = player,
                            onViewReady = { playerView = it },
                            modifier = Modifier.fillMaxSize(),
                        )

                        if (activeClip == null) {
                            PlaybackPlaceholder(
                                loading = loading,
                                error = loadError,
                                hasClips = clips.isNotEmpty(),
                                clipCount = clips.size,
                                totalSeconds = totalSeconds,
                                onRetry = { reloadNonce += 1 },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val clip = activeClip!!
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
                                        ),
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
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
                                    .padding(horizontal = 11.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xB80A0D0C),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Lime),
                                        )
                                        Text(
                                            text = "PLAYBACK",
                                            style = MonoLabel.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                                            color = Paper,
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xB80A0D0C),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                ) {
                                    Text(
                                        text = when {
                                            profile.isDemo -> "DEMO LOOP"
                                            clip.isDvrIpClip -> "DVRIP · CLIP"
                                            else -> "MAIN · RTSP"
                                        },
                                        style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.0.sp),
                                        color = Paper.copy(alpha = 0.88f),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
                                        text = activeChannel.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Paper,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (profile.isDemo) {
                                            "Demo footage · ${clip.start.format(TimeFormats.HOUR_MINUTE)}–${clip.end.format(TimeFormats.HOUR_MINUTE)}"
                                        } else {
                                            "${clip.start.format(TimeFormats.HOUR_MINUTE)} – ${clip.end.format(TimeFormats.HOUR_MINUTE)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = Paper.copy(alpha = 0.72f),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = (clock ?: clip.start).format(TimeFormats.HOUR_MINUTE_SECOND),
                                        style = MonoTime,
                                        color = Paper,
                                    )
                                    Text(
                                        text = when {
                                            prepareError != null -> "FAILED"
                                            clipPreparing -> "DOWNLOADING"
                                            isEnded -> "END OF CLIP"
                                            playIntent && !isReady -> "BUFFERING"
                                            playIntent -> "PLAYING"
                                            else -> "PAUSED"
                                        },
                                        style = MonoLabel.copy(fontSize = 8.5.sp, letterSpacing = 1.0.sp),
                                        color = if (isPlaying) Lime else Paper.copy(alpha = 0.6f),
                                    )
                                }
                            }

                            when {
                                prepareError != null -> PrepareErrorOverlay(
                                    message = prepareError!!,
                                    onRetry = { retryPlayback() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                clipPreparing -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = Lime,
                                        strokeWidth = 2.5.dp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (clipPrepareStage == "Preparing") "Preparing recording…" else "Downloading 30s window…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Paper.copy(alpha = 0.92f),
                                    )
                                    val progress = clipDownloadProgress
                                    if (clipPrepareStage != "Preparing" && progress != null) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "$progress%",
                                            style = MonoLabel.copy(fontSize = 10.sp, letterSpacing = 1.0.sp),
                                            color = Lime,
                                        )
                                    }
                                }
                                playerError != null -> PlaybackErrorOverlay(
                                    error = playerError!!,
                                    onRetry = { retryPlayback() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                playIntent && !isReady -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = Lime,
                                        strokeWidth = 2.5.dp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = if (profile.isDemo) "Starting playback…" else "Opening recording on DVR…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Paper.copy(alpha = 0.9f),
                                    )
                                }
                                isEnded -> Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "End of clip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Paper.copy(alpha = 0.85f),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    CircleActionButton(
                                        icon = Icons.Rounded.Replay,
                                        contentDescription = "Replay clip",
                                        onClick = { startAt(clip, clip.start) },
                                    )
                                }
                                !playIntent -> CircleActionButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    contentDescription = "Resume playback",
                                    onClick = { resumePlayback() },
                                    modifier = Modifier.align(Alignment.Center),
                                    buttonSize = 58.dp,
                                )
                            }
                        }
                    }

                    // Transport controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val transportEnabled = activeClip != null && playerError == null &&
                                prepareError == null && !clipPreparing && !isEnded
                            CanseiIconButton(
                                icon = Icons.Rounded.Replay30,
                                contentDescription = "Back 30 seconds",
                                onClick = { jumpBy(-30) },
                                enabled = transportEnabled,
                                iconSize = 22.dp,
                            )
                            CircleActionButton(
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                onClick = { togglePlayback() },
                                enabled = activeClip != null && playerError == null && prepareError == null && !clipPreparing,
                                buttonSize = 54.dp,
                                iconSize = 28.dp,
                            )
                            CanseiIconButton(
                                icon = Icons.Rounded.Forward30,
                                contentDescription = "Forward 30 seconds",
                                onClick = { jumpBy(30) },
                                enabled = transportEnabled,
                                iconSize = 22.dp,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        CanseiIconButton(
                            icon = Icons.Rounded.PhotoCamera,
                            contentDescription = "Save frame",
                            onClick = { capturePlaybackFrame() },
                            enabled = activeClip != null && playerError == null && prepareError == null && !clipPreparing,
                        )
                    }
                }
            }

            item(key = "timeline") {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                SectionEyebrow("TIMELINE", color = Muted)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = selectedDate.format(TimeFormats.FULL_DATE),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Paper,
                                )
                            }
                            if (!loading && loadError == null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${clips.size} ${if (clips.size == 1) "clip" else "clips"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Paper,
                                    )
                                    Text(
                                        text = if (clips.isEmpty()) "Nothing recorded" else "${TimeFormats.hms(totalSeconds)} recorded",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = MutedDim,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        RecordingTimeline(
                            date = selectedDate,
                            clips = clips,
                            selectedClipId = activeClip?.id,
                            cursorMinutes = cursorMinutes,
                            enabled = !loading && loadError == null,
                            onScrub = { dragMinutes = it },
                            onScrubFinished = { minute ->
                                dragMinutes = null
                                seekFromTimeline(minute)
                            },
                            onScrubCancel = { dragMinutes = null },
                        )
                        if (timelineMessage != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = Amber,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = timelineMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Amber,
                                )
                            }
                        }
                    }
                }
            }

            if (!loading && loadError == null && clips.isNotEmpty()) {
                item(key = "clipsHeader") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionEyebrow("RECORDED CLIPS", color = Muted)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "· ${activeChannel.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Tap to play",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedDim,
                        )
                    }
                }
                itemsIndexed(clips, key = { _, clip -> clip.id }) { _, clip ->
                    val isActive = activeClip?.id == clip.id
                    ClipRow(
                        clip = clip,
                        channelName = activeChannel.name,
                        isActive = isActive,
                        isPlaying = isActive && isPlaying,
                        isDemo = profile.isDemo,
                        onClick = { startAt(clip, clip.start) },
                    )
                }
            }

            if (loading) {
                items(3) { index ->
                    ClipSkeleton(index)
                }
            }
        }

        // Transient confirmation pill, sits above the bottom navigation dock.
        AnimatedVisibility(
            visible = message != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 106.dp),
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

    if (showDatePicker) {
        RecordingDatePickerDialog(
            initialDate = selectedDate,
            today = today,
            onDismiss = { showDatePicker = false },
            onSelect = { date ->
                selectedDateEpoch = date.toEpochDay()
                showDatePicker = false
            },
        )
    }
}

@Composable
private fun DateStrip(
    today: LocalDate,
    selectedDate: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val recentDays = remember(today) { (4 downTo 0).map { today.minusDays(it.toLong()) } }
    val days = remember(recentDays, selectedDate) {
        if (selectedDate in recentDays) recentDays else listOf(selectedDate) + recentDays.takeLast(4)
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(days, key = { it.toEpochDay() }) { day ->
            val selected = day == selectedDate
            val label = when (day) {
                today -> "Today"
                today.minusDays(1) -> "Yest."
                else -> day.format(TimeFormats.DAY_LABEL)
            }
            Surface(
                onClick = { onSelect(day) },
                shape = RoundedCornerShape(15.dp),
                color = if (selected) Lime else CanseiSurface,
                border = BorderStroke(1.dp, if (selected) Lime else OutlineSoft),
            ) {
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .height(64.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        style = MonoLabel.copy(fontSize = 8.5.sp, letterSpacing = 0.6.sp, lineHeight = 11.sp),
                        color = if (selected) OnLime.copy(alpha = 0.72f) else MutedDim,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) OnLime else Paper,
                    )
                }
            }
        }
        item(key = "calendar") {
            val customDateSelected = selectedDate !in recentDays
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 64.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(CanseiSurface)
                    .border(
                        1.dp,
                        if (customDateSelected) Lime.copy(alpha = 0.5f) else OutlineSoft,
                        RoundedCornerShape(15.dp),
                    )
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpenCalendar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = "Pick another date",
                    tint = if (customDateSelected) Lime else Muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaybackPlaceholder(
    loading: Boolean,
    error: String?,
    hasClips: Boolean,
    clipCount: Int,
    totalSeconds: Long,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(Color(0xFF17201C), Ink)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = Lime,
                    strokeWidth = 2.5.dp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Searching recordings…",
                    style = MaterialTheme.typography.bodySmall,
                    color = Paper.copy(alpha = 0.86f),
                )
            }

            error != null -> Column(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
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
                    text = "Couldn't load recordings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Paper,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                CanseiPrimaryButton(
                    text = "Try again",
                    onClick = onRetry,
                    leadingIcon = Icons.Rounded.Refresh,
                    modifier = Modifier.width(156.dp),
                )
            }

            else -> Column(
                modifier = Modifier.padding(horizontal = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Lime.copy(alpha = 0.12f))
                        .border(1.dp, Lime.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (hasClips) Icons.Rounded.PlayArrow else Icons.Rounded.History,
                        contentDescription = null,
                        tint = Lime,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(9.dp))
                Text(
                    text = if (hasClips) "Pick a moment to replay" else "No recordings on this date",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Paper,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hasClips) {
                        "$clipCount ${if (clipCount == 1) "clip" else "clips"} · ${TimeFormats.hms(totalSeconds)} recorded. Tap the timeline or a clip below."
                    } else {
                        "Try another date or camera. Recordings appear here when the DVR has footage saved."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlaybackErrorOverlay(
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
                text = "Playback failed",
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
private fun PrepareErrorOverlay(
    message: String,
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
                text = "Couldn't load this clip",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Paper,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            CanseiPrimaryButton(
                text = "Try again",
                onClick = onRetry,
                leadingIcon = Icons.Rounded.Refresh,
                modifier = Modifier.width(156.dp),
            )
        }
    }
}

@Composable
private fun CircleActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buttonSize: androidx.compose.ui.unit.Dp = 52.dp,
    iconSize: androidx.compose.ui.unit.Dp = 26.dp,
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (enabled) Lime else SurfaceHigh)
            .border(
                1.dp,
                if (enabled) Color.Transparent else Color.White.copy(alpha = 0.14f),
                CircleShape,
            )
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) OnLime else MutedDim,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun RecordingTimeline(
    date: LocalDate,
    clips: List<RecordingClip>,
    selectedClipId: String?,
    cursorMinutes: Float?,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onScrubCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnScrubFinished by rememberUpdatedState(onScrubFinished)
    val currentOnScrubCancel by rememberUpdatedState(onScrubCancel)
    var widthPx by remember { mutableIntStateOf(0) }
    val dayStart = remember(date) { date.atStartOfDay() }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(62.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { widthPx = it.width }
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            fun toMinute(x: Float): Float =
                                (x / width * 1440f).coerceIn(0f, 1439.75f)

                            val slop = viewConfiguration.touchSlop
                            var dragging = false
                            var finished = false
                            var lastMinute = toMinute(down.position.x)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        lastMinute = toMinute(change.position.x)
                                        if (dragging) currentOnScrub(lastMinute)
                                        currentOnScrubFinished(lastMinute)
                                        change.consume()
                                        finished = true
                                        break
                                    }
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    if (!dragging) {
                                        if (abs(dx) > slop && abs(dx) > abs(dy)) {
                                            dragging = true
                                            lastMinute = toMinute(change.position.x)
                                            currentOnScrub(lastMinute)
                                            change.consume()
                                        } else if (change.isConsumed) {
                                            break
                                        }
                                    } else {
                                        lastMinute = toMinute(change.position.x)
                                        currentOnScrub(lastMinute)
                                        change.consume()
                                    }
                                }
                            } finally {
                                if (!finished) currentOnScrubCancel()
                            }
                        }
                    },
            ) {
                val blockTop = 32.dp.toPx()
                val blockHeight = 18.dp.toPx()
                val radius = CornerRadius(blockHeight / 2f, blockHeight / 2f)
                drawRoundRect(
                    color = Color(0xFF1E2723),
                    topLeft = Offset(0f, blockTop),
                    size = Size(size.width, blockHeight),
                    cornerRadius = radius,
                )

                clips.forEach { clip ->
                    val startMin = Duration.between(dayStart, clip.start).seconds / 60f
                    val endMin = Duration.between(dayStart, clip.end).seconds / 60f
                    val startClamped = startMin.coerceIn(0f, 1440f)
                    val endClamped = endMin.coerceIn(0f, 1440f)
                    if (endClamped > startClamped) {
                        val x1 = startClamped / 1440f * size.width
                        val x2 = endClamped / 1440f * size.width
                        val selected = clip.id == selectedClipId
                        val minWidth = 4.dp.toPx()
                        val maxWidth = (size.width - x1).coerceAtLeast(1f)
                        val blockWidth = (x2 - x1).coerceAtLeast(minWidth).coerceAtMost(maxWidth)
                        drawRoundRect(
                            color = if (selected) Lime else Lime.copy(alpha = 0.36f),
                            topLeft = Offset(x1, blockTop),
                            size = Size(blockWidth, blockHeight),
                            cornerRadius = radius,
                        )
                        if (selected && blockWidth > 2f) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.3f),
                                topLeft = Offset(x1 + 2.dp.toPx(), blockTop + 2.dp.toPx()),
                                size = Size((blockWidth - 4.dp.toPx()).coerceAtLeast(1f), 2.dp.toPx()),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                            )
                        }
                    }
                }

                for (hour in 0..24) {
                    val x = hour / 24f * size.width
                    val major = hour % 6 == 0
                    drawLine(
                        color = if (major) MutedDim else Outline,
                        start = Offset(x, (if (major) 53.dp else 55.dp).toPx()),
                        end = Offset(x, 59.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                cursorMinutes?.let { minute ->
                    val x = (minute.coerceIn(0f, 1440f) / 1440f) * size.width
                    drawLine(
                        color = Paper,
                        start = Offset(x, 24.dp.toPx()),
                        end = Offset(x, 59.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = Paper,
                        radius = 2.5.dp.toPx(),
                        center = Offset(x, 59.dp.toPx()),
                    )
                }
            }

            cursorMinutes?.let { minute ->
                if (widthPx > 0) {
                    val widthDp = with(density) { widthPx.toDp() }
                    val bubbleWidth = 48.dp
                    val xDp = widthDp * (minute.coerceIn(0f, 1440f) / 1440f)
                    val left = (xDp - bubbleWidth / 2)
                        .coerceIn(0.dp, (widthDp - bubbleWidth).coerceAtLeast(0.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Lime,
                        modifier = Modifier.offset(x = left).height(22.dp),
                    ) {
                        Box(
                            modifier = Modifier.width(bubbleWidth),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = TimeFormats.minuteLabel(minute),
                                style = MonoLabel.copy(fontSize = 10.sp, letterSpacing = 0.4.sp),
                                fontWeight = FontWeight.Bold,
                                color = OnLime,
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { label ->
                Text(
                    text = label,
                    style = MonoBody.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                    color = MutedDim,
                )
            }
        }
    }
}

@Composable
private fun ClipRow(
    clip: RecordingClip,
    channelName: String,
    isActive: Boolean,
    isPlaying: Boolean,
    isDemo: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) Lime.copy(alpha = 0.085f) else CanseiSurface,
        border = BorderStroke(1.dp, if (isActive) Lime.copy(alpha = 0.62f) else OutlineSoft),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(54.dp)) {
                Text(
                    text = clip.start.format(TimeFormats.HOUR_MINUTE),
                    style = MonoTime.copy(fontSize = 14.sp, lineHeight = 18.sp),
                    color = if (isActive) Lime else Paper,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = clip.end.format(TimeFormats.HOUR_MINUTE),
                    style = MonoBody.copy(fontSize = 11.sp, lineHeight = 14.sp),
                    color = MutedDim,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(if (isActive) Lime.copy(alpha = 0.4f) else Outline),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channelName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Paper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(TimeFormats.hms(clip.durationSeconds))
                        append(" · ")
                        append(if (isDemo) "Demo clip" else "Main stream")
                        if (isActive) {
                            append(" · ")
                            append(if (isPlaying) "Playing" else "Selected")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) Lime.copy(alpha = 0.85f) else MutedDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isActive) Lime else SurfaceHigh)
                    .border(1.dp, if (isActive) Color.Transparent else OutlineSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isActive) OnLime else Lime,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ClipSkeleton(index: Int) {
    CardSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(54.dp)) {
                Box(Modifier.width(40.dp).height(13.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceHigh))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(32.dp).height(10.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceHigh.copy(alpha = 0.7f)))
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(Modifier.width(if (index % 2 == 0) 108.dp else 86.dp).height(12.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceHigh))
                Spacer(Modifier.height(7.dp))
                Box(Modifier.width(132.dp).height(9.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceHigh.copy(alpha = 0.7f)))
            }
            Box(Modifier.size(36.dp).clip(CircleShape).background(SurfaceHigh))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordingDatePickerDialog(
    initialDate: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val todayUtcMillis = remember(today) {
        today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() - 1
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMillis
            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        },
    )
    val pickerColors = DatePickerDefaults.colors(
        containerColor = InkRaised,
        titleContentColor = Muted,
        headlineContentColor = Paper,
        weekdayContentColor = Muted,
        subheadContentColor = Muted,
        navigationContentColor = Paper,
        selectedDayContainerColor = Lime,
        selectedDayContentColor = OnLime,
        selectedYearContainerColor = Lime,
        selectedYearContentColor = OnLime,
        todayDateBorderColor = Lime,
        todayContentColor = Lime,
        dayContentColor = Paper,
        yearContentColor = Paper,
        dividerColor = OutlineSoft,
    )
    val headlineDate = state.selectedDateMillis?.let { millis ->
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    } ?: initialDate

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onSelect(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    } ?: onDismiss()
                },
            ) {
                Text("Select", color = Lime, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Muted)
            }
        },
        colors = pickerColors,
    ) {
        DatePicker(
            state = state,
            title = {
                Text(
                    text = "Select recording date",
                    style = MaterialTheme.typography.labelLarge,
                    color = Muted,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp),
                )
            },
            headline = {
                Text(
                    text = headlineDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Paper,
                    modifier = Modifier.padding(start = 24.dp, bottom = 12.dp, end = 12.dp),
                )
            },
            showModeToggle = false,
            colors = pickerColors,
        )
    }
}

private fun clampToClip(target: LocalDateTime, clip: RecordingClip): LocalDateTime {
    val lastPlayable = clip.end.minusSeconds(1)
    val upper = if (lastPlayable.isBefore(clip.start)) clip.start else lastPlayable
    return when {
        target.isBefore(clip.start) -> clip.start
        target.isAfter(upper) -> upper
        else -> target
    }
}
