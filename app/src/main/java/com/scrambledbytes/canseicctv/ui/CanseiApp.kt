package com.scrambledbytes.canseicctv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.ui.screens.AddDvrScreen
import com.scrambledbytes.canseicctv.ui.screens.LivePlayerScreen
import com.scrambledbytes.canseicctv.ui.screens.LiveWallScreen
import com.scrambledbytes.canseicctv.ui.screens.OnboardingScreen
import com.scrambledbytes.canseicctv.ui.screens.PlaybackScreen
import com.scrambledbytes.canseicctv.ui.screens.SettingsScreen
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.OnLime
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface as CanseiSurface

private const val TAB_LIVE = 0
private const val TAB_PLAYBACK = 1
private const val TAB_SETTINGS = 2

@Composable
fun CanseiApp(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile = settings.activeProfile

    var showAddDvr by rememberSaveable { mutableStateOf(false) }
    var editingProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var liveChannel by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_LIVE) }
    var playbackChannel by rememberSaveable { mutableIntStateOf(0) }

    val editingProfile = remember(editingProfileId, settings.profiles) {
        editingProfileId?.let { id -> settings.profiles.firstOrNull { it.id == id } }
    }

    fun resetToTab(tab: Int) {
        selectedTab = tab
        liveChannel = null
        showAddDvr = false
        editingProfileId = null
    }

    when {
        showAddDvr -> {
            BackHandler {
                showAddDvr = false
                editingProfileId = null
            }
            AddDvrScreen(
                existing = editingProfile,
                onBack = {
                    showAddDvr = false
                    editingProfileId = null
                },
                onSave = { profile ->
                    val wasEditing = editingProfileId != null
                    viewModel.addOrUpdateProfile(profile, makeActive = true)
                    showAddDvr = false
                    editingProfileId = null
                    if (wasEditing) {
                        selectedTab = TAB_SETTINGS
                    } else {
                        resetToTab(TAB_LIVE)
                        playbackChannel = 0
                    }
                },
                testConnection = { draft -> viewModel.testConnection(draft) },
            )
        }

        activeProfile == null -> {
            OnboardingScreen(
                onConnectDvr = {
                    editingProfileId = null
                    showAddDvr = true
                },
                onExploreDemo = {
                    viewModel.addOrActivateDemoProfile()
                    selectedTab = TAB_LIVE
                    liveChannel = null
                    playbackChannel = 0
                },
            )
        }

        liveChannel != null -> {
            key(activeProfile.id) {
                LivePlayerScreen(
                    profile = activeProfile,
                    initialChannel = liveChannel ?: 0,
                    defaultQuality = settings.preferences.defaultQuality,
                    viewModel = viewModel,
                    onBack = { liveChannel = null },
                    onOpenPlayback = { channel ->
                        playbackChannel = channel
                        liveChannel = null
                        selectedTab = TAB_PLAYBACK
                    },
                )
            }
        }

        else -> {
            BackHandler(enabled = selectedTab != TAB_LIVE) {
                selectedTab = TAB_LIVE
            }
            Box(modifier = Modifier.fillMaxSize().background(Ink)) {
                when (selectedTab) {
                    TAB_LIVE -> key("wall-${activeProfile.id}") {
                        LiveWallScreen(
                            profile = activeProfile,
                            preferences = settings.preferences,
                            viewModel = viewModel,
                            onCameraClick = { channel -> liveChannel = channel },
                            onOpenPlayback = {
                                playbackChannel = 0
                                selectedTab = TAB_PLAYBACK
                            },
                        )
                    }

                    TAB_PLAYBACK -> key("playback-${activeProfile.id}") {
                        PlaybackScreen(
                            profile = activeProfile,
                            selectedChannel = playbackChannel.coerceIn(0, (activeProfile.channelCount - 1).coerceAtLeast(0)),
                            onSelectedChannelChange = { playbackChannel = it },
                            viewModel = viewModel,
                        )
                    }

                    else -> key("settings-${activeProfile.id}") {
                        SettingsScreen(
                            settings = settings,
                            viewModel = viewModel,
                            onAddDvr = {
                                editingProfileId = null
                                showAddDvr = true
                            },
                            onEditDvr = { profile ->
                                editingProfileId = profile.id
                                showAddDvr = true
                            },
                        )
                    }
                }

                BottomDock(
                    selectedTab = selectedTab,
                    onSelect = { tab -> selectedTab = tab },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun BottomDock(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = Color(0xF4141A17),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        shadowElevation = 18.dp,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockItem(
                icon = Icons.Rounded.Videocam,
                label = "Live",
                selected = selectedTab == TAB_LIVE,
                onClick = { onSelect(TAB_LIVE) },
                modifier = Modifier.weight(1f),
            )
            DockItem(
                icon = Icons.Rounded.History,
                label = "Playback",
                selected = selectedTab == TAB_PLAYBACK,
                onClick = { onSelect(TAB_PLAYBACK) },
                modifier = Modifier.weight(1f),
            )
            DockItem(
                icon = Icons.Rounded.Settings,
                label = "Settings",
                selected = selectedTab == TAB_SETTINGS,
                onClick = { onSelect(TAB_SETTINGS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DockItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Lime else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OnLime else Muted,
            modifier = Modifier.size(if (selected) 19.dp else 20.dp),
        )
        Spacer(Modifier.width(if (selected) 7.dp else 8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) OnLime else Muted,
            fontSize = 13.5.sp,
            maxLines = 1,
        )
    }
}
