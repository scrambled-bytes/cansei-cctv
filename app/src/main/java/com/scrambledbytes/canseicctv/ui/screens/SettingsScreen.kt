package com.scrambledbytes.canseicctv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.data.AppPreferences
import com.scrambledbytes.canseicctv.data.AppSettings
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.StreamQuality
import com.scrambledbytes.canseicctv.ui.components.CanseiIconButton
import com.scrambledbytes.canseicctv.ui.components.CanseiSecondaryButton
import com.scrambledbytes.canseicctv.ui.components.CardSurface
import com.scrambledbytes.canseicctv.ui.components.DemoTag
import com.scrambledbytes.canseicctv.ui.components.RoundIconTile
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.components.ThinDivider
import com.scrambledbytes.canseicctv.ui.components.canseiAmbient
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.InkRaised
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.LiveBright
import com.scrambledbytes.canseicctv.ui.theme.LiveWash
import com.scrambledbytes.canseicctv.ui.theme.MonoBody
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.OnLime
import com.scrambledbytes.canseicctv.ui.theme.Outline
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface as CanseiSurface
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigh
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: AppSettings,
    viewModel: MainViewModel,
    onAddDvr: () -> Unit,
    onEditDvr: (DvrProfile) -> Unit,
) {
    val activeProfile = settings.activeProfile ?: return
    val preferences = settings.preferences
    val scope = rememberCoroutineScope()

    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var deleteCandidate by remember { mutableStateOf<DvrProfile?>(null) }

    LaunchedEffect(activeProfile.id) {
        testing = false
        testResult = null
    }

    fun testActiveConnection() {
        if (testing) return
        testing = true
        testResult = null
        scope.launch {
            val result = viewModel.testConnection(activeProfile)
            testing = false
            result.onSuccess { info ->
                val title = info.deviceName.ifBlank { info.model }.ifBlank { activeProfile.name }
                testResult = true to "$title · ${info.channelCount} ${if (info.channelCount == 1) "channel" else "channels"} · ${info.resolvedBrand.shortLabel}"
            }.onFailure { error ->
                testResult = false to MainViewModel.errorMessage(error)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .canseiAmbient()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        SectionEyebrow("SYSTEM")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = Paper,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Manage your DVR connection and playback preferences.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )

        Spacer(Modifier.height(20.dp))

        // -----------------------------------------------------------------
        // Active DVR hero card
        // -----------------------------------------------------------------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF1B2716), CanseiSurface),
                    ),
                )
                .border(1.dp, Lime.copy(alpha = 0.26f), RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.Top) {
                    RoundIconTile(
                        icon = if (activeProfile.isDemo) Icons.Rounded.SmartDisplay else Icons.Rounded.Dns,
                        background = Lime.copy(alpha = 0.14f),
                        borderColor = Lime.copy(alpha = 0.24f),
                        size = 46.dp,
                        iconSize = 23.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeProfile.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Paper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (activeProfile.isDemo) {
                                "Bundled looping demo footage"
                            } else {
                                listOfNotNull(
                                    activeProfile.brandLabel,
                                    activeProfile.model.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Lime.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Lime.copy(alpha = 0.3f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(Lime))
                            Text(
                                text = "ACTIVE",
                                style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.0.sp),
                                color = Lime,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoCell(
                        label = "Brand",
                        value = activeProfile.brandLabel,
                        modifier = Modifier.weight(1f),
                    )
                    InfoCell(
                        label = "Channels",
                        value = activeProfile.channelCount.toString().padStart(2, '0'),
                        modifier = Modifier.weight(1f),
                    )
                    InfoCell(
                        label = if (activeProfile.isDemo) "Mode" else "RTSP port",
                        value = if (activeProfile.isDemo) "Local" else activeProfile.rtspPort.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (activeProfile.isDemo) Icons.Rounded.SmartDisplay else Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = MutedDim,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (activeProfile.isDemo) {
                            "No network connection needed"
                        } else {
                            "${activeProfile.host}  ·  HTTP ${activeProfile.httpPort}  ·  ${activeProfile.username}"
                        },
                        style = MonoBody.copy(fontSize = 11.5.sp),
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (activeProfile.isDemo) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Demo mode plays bundled sample footage so you can explore live view and playback. Add a real DVR below to connect to your cameras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                } else {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CanseiSecondaryButton(
                            text = if (testing) "Testing…" else "Test",
                            onClick = { testActiveConnection() },
                            enabled = !testing,
                            leadingIcon = if (testing) null else Icons.Rounded.Wifi,
                            modifier = Modifier.weight(1f),
                        )
                        CanseiSecondaryButton(
                            text = "Edit",
                            onClick = { onEditDvr(activeProfile) },
                            leadingIcon = Icons.Rounded.Edit,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (testing) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = Lime,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Checking ${activeProfile.host}…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    }
                    testResult?.let { (ok, message) ->
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (ok) Lime.copy(alpha = 0.08f) else LiveWash.copy(alpha = 0.75f))
                                .border(
                                    1.dp,
                                    if (ok) Lime.copy(alpha = 0.28f) else LiveBright.copy(alpha = 0.34f),
                                    RoundedCornerShape(14.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) Lime else LiveBright,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Paper,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        // -----------------------------------------------------------------
        // Saved DVRs
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionEyebrow("YOUR DVRS", color = Muted)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${settings.profiles.size} saved",
                style = MaterialTheme.typography.bodySmall,
                color = MutedDim,
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            settings.profiles.forEach { profile ->
                val isActive = profile.id == activeProfile.id
                SavedDvrRow(
                    profile = profile,
                    isActive = isActive,
                    onSelect = {
                        if (!isActive) viewModel.activateProfile(profile.id)
                    },
                    onDelete = { deleteCandidate = profile },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        CanseiSecondaryButton(
            text = "Add another DVR",
            onClick = onAddDvr,
            leadingIcon = Icons.Rounded.Add,
        )

        Spacer(Modifier.height(26.dp))

        // -----------------------------------------------------------------
        // Preferences
        // -----------------------------------------------------------------
        SectionEyebrow("PLAYBACK & STREAMING", color = Muted)
        Spacer(Modifier.height(10.dp))
        CardSurface(modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Default live quality",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Paper,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Main is sharper · Sub uses less data",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    PreferenceQualityToggle(
                        quality = preferences.defaultQuality,
                        onSelect = { quality ->
                            viewModel.updatePreferences(preferences.copy(defaultQuality = quality))
                        },
                    )
                }
                ThinDivider(modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-refresh camera wall",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Paper,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Refresh previews every 10 seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = preferences.autoRefreshWall,
                        onCheckedChange = { checked ->
                            viewModel.updatePreferences(preferences.copy(autoRefreshWall = checked))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnLime,
                            checkedTrackColor = Lime,
                            checkedBorderColor = Lime,
                            uncheckedThumbColor = Muted,
                            uncheckedTrackColor = SurfaceHigh,
                            uncheckedBorderColor = Outline,
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // -----------------------------------------------------------------
        // Privacy card
        // -----------------------------------------------------------------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(CanseiSurface.copy(alpha = 0.65f))
                .border(1.dp, OutlineSoft, RoundedCornerShape(22.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            RoundIconTile(
                icon = Icons.Rounded.Shield,
                tint = Lime,
                background = Lime.copy(alpha = 0.10f),
                size = 40.dp,
                iconSize = 20.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Credentials stay on this device",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Paper,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Passwords are encrypted with Android Keystore and only sent to your DVR when signing in. Cansei never routes video through a cloud service.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "CANSEI CCTV  ·  VERSION 1.0.0",
            style = MonoLabel.copy(fontSize = 9.5.sp),
            color = MutedDim,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Local network video companion for Hikvision, Dahua, XMeye/DVRIP and RTSP cameras.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedDim,
        )
        Spacer(Modifier.height(116.dp))
    }

    val candidate = deleteCandidate
    if (candidate != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = InkRaised,
            titleContentColor = Paper,
            textContentColor = Muted,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = LiveBright,
                    modifier = Modifier.size(26.dp),
                )
            },
            title = {
                Text(
                    text = "Remove ${candidate.name}?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Its connection details and saved password will be deleted from this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteCandidate = null
                        viewModel.deleteProfile(candidate.id)
                    },
                ) {
                    Text("Remove", color = LiveBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = Muted)
                }
            },
        )
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.copy(alpha = 0.46f))
            .border(1.dp, OutlineSoft, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MonoLabel.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp),
            color = MutedDim,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MonoBody.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = Paper,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SavedDvrRow(
    profile: DvrProfile,
    isActive: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) Lime.copy(alpha = 0.06f) else CanseiSurface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, if (isActive) Lime.copy(alpha = 0.42f) else OutlineSoft),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isActive) Lime else Color.Transparent)
                    .border(1.5.dp, if (isActive) Lime else Outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isActive) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnLime,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Paper,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (profile.isDemo) {
                        Spacer(Modifier.width(7.dp))
                        DemoTag()
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (profile.isDemo) {
                        "Local demo · ${profile.channelCount} channels"
                    } else {
                        "${profile.brandLabel} · ${profile.host} · ${profile.channelCount} ch"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            if (isActive) {
                Text(
                    text = "IN USE",
                    style = MonoLabel.copy(fontSize = 8.5.sp, letterSpacing = 1.0.sp),
                    color = Lime,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            CanseiIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove ${profile.name}",
                onClick = onDelete,
                background = Color.Transparent,
                borderColor = OutlineSoft,
                tint = Muted,
                iconSize = 18.dp,
                buttonSize = 36.dp,
            )
        }
    }
}

@Composable
private fun PreferenceQualityToggle(
    quality: StreamQuality,
    onSelect: (StreamQuality) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Ink.copy(alpha = 0.6f),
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
                        .clickable(enabled = !selected, role = androidx.compose.ui.semantics.Role.Tab) {
                            onSelect(option)
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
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
