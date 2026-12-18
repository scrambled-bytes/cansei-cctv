package com.scrambledbytes.canseicctv.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import android.graphics.Bitmap
import android.view.PixelCopy
import java.io.File

object PlayerSupport {

    fun createPlayer(context: Context, muted: Boolean = true): ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build().apply {
            volume = if (muted) 0f else 1f
        }

    @OptIn(UnstableApi::class)
    fun rtspSource(url: String, timeoutMs: Long = 12_000): MediaSource {
        val item = MediaItem.fromUri(url)
        return RtspMediaSource.Factory()
            .setForceUseRtpTcp(true)
            .setTimeoutMs(timeoutMs)
            .createMediaSource(item)
    }

    @OptIn(UnstableApi::class)
    fun localSource(context: Context, uri: String): MediaSource {
        val dataSourceFactory = DefaultDataSource.Factory(context.applicationContext)
        return ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(uri))
    }

    @OptIn(UnstableApi::class)
    fun localFileSource(context: Context, file: File): MediaSource {
        val dataSourceFactory = DefaultDataSource.Factory(context.applicationContext)
        return ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(Uri.fromFile(file)))
    }

    fun friendlyError(error: PlaybackException): String {
        val chain = generateSequence<Throwable>(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        val code = error.errorCode
        return when {
            chain.contains("401") || chain.contains("unauthorized") || chain.contains("authorization") ||
                chain.contains("authentication") ->
                "Sign-in failed. Check the DVR username and password."
            code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                code == PlaybackException.ERROR_CODE_TIMEOUT ||
                chain.contains("timeout") || chain.contains("timed out") ->
                "The stream timed out. Check your network and that RTSP port is open."
            code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                chain.contains("failed to connect") || chain.contains("connection refused") ||
                chain.contains("unreachable") ->
                "Can't reach the stream. Check the DVR address and RTSP port."
            code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ->
                "This codec isn't supported. Try switching to the Sub stream."
            chain.contains("404") || chain.contains("not found") ->
                "Stream not found. Check the channel and RTSP port."
            chain.contains("403") || chain.contains("forbidden") ->
                "The DVR refused this stream. Check this account's permissions."
            chain.contains("rtsp") || chain.contains("rtp") || chain.contains("sdp") ->
                "The DVR closed the stream. Check the channel or try Sub."
            else ->
                "Couldn't play this stream. Check the DVR connection and RTSP port."
        }
    }

    /**
     * Grabs the currently displayed video frame from a PlayerView. Cansei uses a
     * TextureView for rendering, which can be snapshotted directly; SurfaceView is
     * supported through PixelCopy as a fallback.
     */
    fun captureFrame(playerView: PlayerView?, onResult: (Bitmap?) -> Unit) {
        val surface = playerView?.videoSurfaceView
        if (surface is TextureView) {
            val bitmap = runCatching {
                if (surface.width > 0 && surface.height > 0 && surface.isAvailable) surface.bitmap else null
            }.getOrNull()
            onResult(bitmap)
            return
        }
        val surfaceView = surface as? SurfaceView
        if (surfaceView == null) {
            onResult(null)
            return
        }
        val width = surfaceView.width
        val height = surfaceView.height
        if (width <= 0 || height <= 0) {
            onResult(null)
            return
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(
                surfaceView,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) onResult(bitmap) else onResult(null)
                },
                Handler(Looper.getMainLooper()),
            )
        } catch (_: Throwable) {
            onResult(null)
        }
    }
}
