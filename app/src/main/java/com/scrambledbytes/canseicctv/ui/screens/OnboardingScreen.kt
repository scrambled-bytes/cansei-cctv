package com.scrambledbytes.canseicctv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrambledbytes.canseicctv.R
import com.scrambledbytes.canseicctv.ui.components.BrandLockup
import com.scrambledbytes.canseicctv.ui.components.CanseiPrimaryButton
import com.scrambledbytes.canseicctv.ui.components.CanseiSecondaryButton
import com.scrambledbytes.canseicctv.ui.components.LiveIndicator
import com.scrambledbytes.canseicctv.ui.components.Pill
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigh

@Composable
fun OnboardingScreen(
    onConnectDvr: () -> Unit,
    onExploreDemo: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            HeroPanel()
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .offset(y = (-6).dp),
            ) {
                SectionEyebrow("LOCAL-FIRST VIDEO SECURITY")
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "See every angle.\nFrom your phone.",
                    style = MaterialTheme.typography.displayMedium,
                    color = Paper,
                    lineHeight = 40.sp,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Connect your DVR over Wi-Fi to watch live cameras and scrub through recorded footage. No cloud, no subscriptions.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Muted,
                    lineHeight = 24.sp,
                )
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FeatureTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Videocam,
                        title = "Live view",
                        subtitle = "RTSP",
                    )
                    FeatureTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.History,
                        title = "Playback",
                        subtitle = "Date & time",
                    )
                    FeatureTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Lock,
                        title = "Private",
                        subtitle = "Stays local",
                    )
                }
                Spacer(Modifier.height(26.dp))
                CanseiPrimaryButton(
                    text = "Connect your DVR",
                    onClick = onConnectDvr,
                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                )
                Spacer(Modifier.height(12.dp))
                CanseiSecondaryButton(
                    text = "Explore demo",
                    onClick = onExploreDemo,
                    leadingIcon = Icons.Rounded.PlayArrow,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Hikvision · Dahua · XMeye/DVRIP  ·  Generic RTSP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun HeroPanel() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(336.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.demo_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Darken the top for the brand row and fade the bottom into the page.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Ink.copy(alpha = 0.62f),
                        0.34f to Color.Transparent,
                        0.58f to Ink.copy(alpha = 0.45f),
                        0.86f to Ink.copy(alpha = 0.94f),
                        1f to Ink,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Ink.copy(alpha = 0.55f),
                        0.55f to Color.Transparent,
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLockup(markSize = 32.dp)
            Spacer(Modifier.weight(1f))
            Pill(
                text = "ON-PREMISE",
                background = Color(0x990A0D0C),
                contentColor = Paper.copy(alpha = 0.9f),
                borderColor = Color.White.copy(alpha = 0.16f),
                style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
                leading = {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Lime,
                        modifier = Modifier.size(11.dp),
                    )
                },
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiveIndicator(label = "DEMO PREVIEW", pulsing = false)
            Text(
                text = "CAM 01 · FRONT GATE",
                style = MonoLabel.copy(fontSize = 10.sp, letterSpacing = 1.1.sp),
                color = Paper.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun FeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 96.dp)
            .background(Surface, RoundedCornerShape(18.dp))
            .border(1.dp, OutlineSoft, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(Lime.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Lime, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Paper,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedDim,
                maxLines = 1,
            )
        }
    }
}
