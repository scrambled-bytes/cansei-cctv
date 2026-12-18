package com.scrambledbytes.canseicctv.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import com.scrambledbytes.canseicctv.R
import com.scrambledbytes.canseicctv.ui.theme.Ink
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.Live
import com.scrambledbytes.canseicctv.ui.theme.Mono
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
import com.scrambledbytes.canseicctv.ui.theme.Teal
import com.scrambledbytes.canseicctv.ui.theme.LiveBright

/** Deep ink background with a very soft ambient glow, used across the app. */
fun Modifier.canseiAmbient(): Modifier = this
    .background(Ink)
    .drawBehind {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Lime.copy(alpha = 0.075f), Color.Transparent),
                center = Offset(size.width * 1.02f, -size.height * 0.02f),
                radius = size.width * 1.05f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Teal.copy(alpha = 0.035f), Color.Transparent),
                center = Offset(-size.width * 0.1f, size.height * 0.92f),
                radius = size.width * 0.9f,
            ),
        )
    }

@Composable
fun AmbientScreen(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().canseiAmbient(), content = content)
}

@Composable
fun BrandMark(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = R.drawable.ic_brand_mark),
        contentDescription = "Cansei CCTV",
        modifier = modifier.size(size),
    )
}

@Composable
fun BrandLockup(
    modifier: Modifier = Modifier,
    markSize: Dp = 30.dp,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BrandMark(size = markSize)
        Spacer(Modifier.width(9.dp))
        Text(
            text = "cansei",
            color = Paper,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp,
            fontFamily = com.scrambledbytes.canseicctv.ui.theme.Manrope,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Lime.copy(alpha = 0.14f))
                .border(1.dp, Lime.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = "CCTV",
                color = Lime,
                style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.3.sp),
            )
        }
    }
}

@Composable
fun CanseiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    containerColor: Color = Lime,
    contentColor: Color = OnLime,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = SurfaceHigh,
            disabledContentColor = MutedDim,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(10.dp))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (trailingIcon != null && !loading) {
            Spacer(Modifier.width(8.dp))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun CanseiSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    contentColor: Color = Paper,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (enabled) Outline else OutlineSoft),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CanseiSurface.copy(alpha = 0.85f),
            contentColor = contentColor,
            disabledContentColor = MutedDim,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(text = text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun CanseiIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Paper,
    background: Color = CanseiSurface,
    borderColor: Color = Outline,
    iconSize: Dp = 20.dp,
    buttonSize: Dp = 44.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (enabled) background else SurfaceHigh)
            .border(1.dp, if (enabled) borderColor else OutlineSoft, CircleShape)
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else MutedDim,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    background: Color = CanseiSurface,
    contentColor: Color = Paper,
    borderColor: Color? = Outline,
    style: androidx.compose.ui.text.TextStyle = MonoLabel,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier,
        color = background,
        contentColor = contentColor,
        shape = RoundedCornerShape(50),
        border = borderColor?.let { BorderStroke(1.dp, it) },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leading != null) leading()
            Text(text = text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun LiveIndicator(
    modifier: Modifier = Modifier,
    label: String = "LIVE",
    compact: Boolean = false,
    pulsing: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha = if (pulsing) {
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "liveDot",
        )
        value
    } else {
        1f
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xB80A0D0C))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 6.dp else 7.dp)
                .clip(CircleShape)
                .background(Live.copy(alpha = dotAlpha)),
        )
        Text(
            text = label,
            color = Paper,
            style = MonoLabel.copy(fontSize = if (compact) 9.sp else 10.sp, letterSpacing = 1.2.sp),
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun SectionEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Lime,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        style = MonoLabel,
    )
}

@Composable
fun TopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(60.dp)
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
        Text(
            text = title,
            color = Paper,
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
fun CanseiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    textStyle: androidx.compose.ui.text.TextStyle? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        isError = isError,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, modifier = Modifier.size(20.dp)) }
        },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(16.dp),
        textStyle = textStyle ?: androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.Medium,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Paper,
            unfocusedTextColor = Paper,
            disabledTextColor = MutedDim,
            focusedContainerColor = CanseiSurface,
            unfocusedContainerColor = CanseiSurface,
            disabledContainerColor = CanseiSurface,
            cursorColor = Lime,
            focusedBorderColor = Lime,
            unfocusedBorderColor = Outline,
            disabledBorderColor = OutlineSoft,
            errorBorderColor = Live,
            focusedLabelColor = Lime,
            unfocusedLabelColor = Muted,
            disabledLabelColor = MutedDim,
            errorLabelColor = LiveBright,
            focusedLeadingIconColor = Lime,
            unfocusedLeadingIconColor = Muted,
            focusedTrailingIconColor = Paper,
            unfocusedTrailingIconColor = Muted,
            focusedPlaceholderColor = MutedDim,
            unfocusedPlaceholderColor = MutedDim,
            focusedSupportingTextColor = Muted,
            unfocusedSupportingTextColor = Muted,
            errorSupportingTextColor = LiveBright,
        ),
    )
}

@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    color: Color = CanseiSurface,
    borderColor: Color = OutlineSoft,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}

@Composable
fun ThinDivider(modifier: Modifier = Modifier, color: Color = OutlineSoft) {
    Box(modifier = modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Dot(color: Color, size: Dp = 7.dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun DemoTag(modifier: Modifier = Modifier) {
    Pill(
        text = "DEMO",
        modifier = modifier,
        background = Lime.copy(alpha = 0.13f),
        contentColor = Lime,
        borderColor = Lime.copy(alpha = 0.32f),
        style = MonoLabel.copy(fontSize = 9.sp, letterSpacing = 1.1.sp),
    )
}

@Composable
fun RoundIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    background: Color = SurfaceHigh,
    tint: Color = Lime,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    borderColor: Color = OutlineSoft,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(size / 3)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun NoRippleClickable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        ),
    ) {
        content()
    }
}

@Composable
fun LabeledValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label.uppercase(), style = MonoLabel, color = MutedDim, fontSize = 9.5.sp)
        Spacer(Modifier.height(3.dp))
        Text(text = value, style = MonoBody, color = Paper)
    }
}

