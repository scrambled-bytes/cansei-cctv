package com.scrambledbytes.canseicctv

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import com.scrambledbytes.canseicctv.data.AppPreferences
import com.scrambledbytes.canseicctv.data.AppSettings
import com.scrambledbytes.canseicctv.data.DemoCatalog
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.ProfileStore
import com.scrambledbytes.canseicctv.data.RecordingClip
import com.scrambledbytes.canseicctv.net.ConnectionTestResult
import com.scrambledbytes.canseicctv.net.DvrErrorKind
import com.scrambledbytes.canseicctv.net.DvrException
import com.scrambledbytes.canseicctv.net.DvrService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ProfileStore(application)
    private val service = DvrService()

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val snapshotCache = object : LruCache<String, Bitmap>(SNAPSHOT_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    // ---------------------------------------------------------------------
    // Profiles & preferences
    // ---------------------------------------------------------------------

    fun addOrUpdateProfile(profile: DvrProfile, makeActive: Boolean = true) {
        val current = _settings.value
        val existing = current.profiles.firstOrNull { it.id == profile.id }
        val toSave = profile.copy(createdAt = profile.createdAt.takeIf { it > 0 } ?: existing?.createdAt ?: System.currentTimeMillis())
        val profiles = if (existing == null) {
            current.profiles + toSave
        } else {
            current.profiles.map { if (it.id == toSave.id) toSave else it }
        }
        val activeId = if (makeActive) toSave.id else current.activeProfileId ?: toSave.id
        updateSettings(current.copy(profiles = profiles, activeProfileId = activeId))
        snapshotCache.evictAll()
    }

    fun activateProfile(id: String) {
        val current = _settings.value
        if (current.profiles.none { it.id == id } || current.activeProfileId == id) return
        updateSettings(current.copy(activeProfileId = id))
    }

    fun deleteProfile(id: String) {
        val current = _settings.value
        val remaining = current.profiles.filterNot { it.id == id }
        val activeId = when {
            current.activeProfileId != id -> current.activeProfileId
            else -> remaining.firstOrNull()?.id
        }?.takeIf { candidate -> remaining.any { it.id == candidate } } ?: remaining.firstOrNull()?.id
        updateSettings(current.copy(profiles = remaining, activeProfileId = activeId))
        snapshotCache.evictAll()
    }

    fun addOrActivateDemoProfile() {
        val current = _settings.value
        val existing = current.profiles.firstOrNull { it.id == DvrProfile.DEMO_ID }
        if (existing != null) {
            activateProfile(existing.id)
        } else {
            addOrUpdateProfile(DemoCatalog.demoProfile(), makeActive = true)
        }
    }

    fun updatePreferences(preferences: AppPreferences) {
        val current = _settings.value
        if (current.preferences == preferences) return
        updateSettings(current.copy(preferences = preferences))
    }

    private fun updateSettings(settings: AppSettings) {
        _settings.value = settings
        store.saveSettings(settings)
    }

    // ---------------------------------------------------------------------
    // Network operations
    // ---------------------------------------------------------------------

    suspend fun testConnection(draft: DvrProfile): Result<ConnectionTestResult> =
        withContext(Dispatchers.IO) {
            runCatching { service.testConnection(draft) }
        }

    suspend fun loadRecordings(
        profile: DvrProfile,
        channelIndex: Int,
        date: LocalDate,
    ): Result<List<RecordingClip>> = withContext(Dispatchers.IO) {
        runCatching {
            if (profile.isDemo) {
                DemoCatalog.recordings(date, channelIndex)
            } else {
                service.recordings(profile.copy(host = DvrService.normalizeHost(profile.host)), channelIndex, date)
            }
        }
    }

    fun cachedSnapshot(profileId: String, channelIndex: Int): Bitmap? =
        snapshotCache.get("$profileId|$channelIndex")

    /**
     * Loads a camera preview, either from the local demo assets or from the DVR's
     * snapshot endpoint. Returns null if no preview can be retrieved.
     */
    suspend fun loadSnapshot(
        profile: DvrProfile,
        channelIndex: Int,
        force: Boolean = false,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${profile.id}|$channelIndex"
        if (!force) snapshotCache.get(key)?.let { return@withContext it }
        runCatching {
            val bitmap = if (profile.isDemo) {
                decodeResourceSample(DemoCatalog.stillRes(channelIndex), 640, 360)
            } else {
                val bytes = service.snapshot(
                    profile.copy(host = DvrService.normalizeHost(profile.host)),
                    channelIndex,
                    preferSubStream = true,
                )
                decodeBytesSample(bytes, 720, 405)
            }
            if (bitmap != null) snapshotCache.put(key, bitmap)
            bitmap
        }.getOrNull()
    }

    private fun decodeResourceSample(resId: Int, reqWidth: Int, reqHeight: Int): Bitmap? {
        val app = getApplication<Application>()
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(app.resources, resId, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqWidth, reqHeight)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888
        return BitmapFactory.decodeResource(app.resources, resId, opts)
    }

    private fun decodeBytesSample(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var sample = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / sample >= reqHeight && halfWidth / sample >= reqWidth) {
                sample *= 2
            }
        }
        return sample
    }

    companion object {
        private const val SNAPSHOT_CACHE_KB = 24 * 1024

        fun errorMessage(error: Throwable): String = when (error) {
            is DvrException -> error.message ?: "Something went wrong talking to the DVR."
            else -> error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong talking to the DVR."
        }

        fun isUnsupported(error: Throwable): Boolean =
            error is DvrException && error.kind == DvrErrorKind.NOT_SUPPORTED
    }
}
