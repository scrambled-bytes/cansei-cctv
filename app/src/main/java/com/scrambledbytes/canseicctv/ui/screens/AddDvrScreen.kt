package com.scrambledbytes.canseicctv.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrambledbytes.canseicctv.MainViewModel
import com.scrambledbytes.canseicctv.data.DvrBrand
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.net.ConnectionTestResult
import com.scrambledbytes.canseicctv.net.DvrService
import com.scrambledbytes.canseicctv.ui.components.CanseiPrimaryButton
import com.scrambledbytes.canseicctv.ui.components.CanseiSecondaryButton
import com.scrambledbytes.canseicctv.ui.components.CanseiTextField
import com.scrambledbytes.canseicctv.ui.components.CardSurface
import com.scrambledbytes.canseicctv.ui.components.SectionEyebrow
import com.scrambledbytes.canseicctv.ui.components.TopBar
import com.scrambledbytes.canseicctv.ui.components.canseiAmbient
import com.scrambledbytes.canseicctv.ui.theme.Amber
import com.scrambledbytes.canseicctv.ui.theme.Lime
import com.scrambledbytes.canseicctv.ui.theme.Live
import com.scrambledbytes.canseicctv.ui.theme.LiveBright
import com.scrambledbytes.canseicctv.ui.theme.LiveWash
import com.scrambledbytes.canseicctv.ui.theme.MonoBody
import com.scrambledbytes.canseicctv.ui.theme.MonoLabel
import com.scrambledbytes.canseicctv.ui.theme.Muted
import com.scrambledbytes.canseicctv.ui.theme.MutedDim
import com.scrambledbytes.canseicctv.ui.theme.Outline
import com.scrambledbytes.canseicctv.ui.theme.OutlineSoft
import com.scrambledbytes.canseicctv.ui.theme.Paper
import com.scrambledbytes.canseicctv.ui.theme.Surface as CanseiSurface
import com.scrambledbytes.canseicctv.ui.theme.SurfaceHigh
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun AddDvrScreen(
    existing: DvrProfile?,
    onBack: () -> Unit,
    onSave: (DvrProfile) -> Unit,
    testConnection: suspend (DvrProfile) -> Result<ConnectionTestResult>,
) {
    val isEditing = existing != null
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var brandName by rememberSaveable { mutableStateOf((existing?.brand ?: DvrBrand.AUTO).name) }
    val brand = DvrBrand.valueOf(brandName)
    var host by rememberSaveable { mutableStateOf(existing?.host.orEmpty()) }
    var httpPort by rememberSaveable { mutableStateOf((existing?.httpPort ?: 80).toString()) }
    var rtspPort by rememberSaveable { mutableStateOf((existing?.rtspPort ?: 554).toString()) }
    var dvrPort by rememberSaveable { mutableStateOf((existing?.dvrPort ?: 34567).toString()) }
    var username by rememberSaveable { mutableStateOf(existing?.username ?: "admin") }
    var password by rememberSaveable { mutableStateOf(existing?.password.orEmpty()) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var channelCount by rememberSaveable { mutableStateOf((existing?.channelCount ?: 4).toString()) }
    var liveTemplate by rememberSaveable { mutableStateOf(existing?.livePathTemplate.orEmpty()) }

    var hostError by remember { mutableStateOf<String?>(null) }
    var httpPortError by remember { mutableStateOf<String?>(null) }
    var rtspPortError by remember { mutableStateOf<String?>(null) }
    var dvrPortError by remember { mutableStateOf<String?>(null) }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var channelCountError by remember { mutableStateOf<String?>(null) }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ConnectionTestResult?>(null) }
    var testError by remember { mutableStateOf<String?>(null) }
    var testedFingerprint by rememberSaveable {
        mutableStateOf(
            existing?.takeIf { !it.isDemo && it.brand != DvrBrand.AUTO }?.let { connectionFingerprint(it) },
        )
    }

    fun currentFingerprint(): String = fingerprintOf(
        brand = brand,
        host = host,
        httpPort = httpPort,
        rtspPort = rtspPort,
        dvrPort = dvrPort,
        username = username,
        password = password,
        liveTemplate = liveTemplate,
    )

    val isTested = testedFingerprint != null && testedFingerprint == currentFingerprint()
    val canSave = isTested && !isTesting

    fun validateAndBuildDraft(): DvrProfile? {
        hostError = null
        httpPortError = null
        rtspPortError = null
        dvrPortError = null
        usernameError = null
        channelCountError = null
        var ok = true
        val cleanHost = DvrService.normalizeHost(host)
        if (cleanHost.isBlank()) {
            hostError = "Enter the DVR's IP address or hostname"
            ok = false
        } else if (cleanHost.any { it.isWhitespace() }) {
            hostError = "Remove spaces from the address"
            ok = false
        }
        val http = httpPort.trim().toIntOrNull()
        if (http == null || http !in 1..65535) {
            httpPortError = "Use 1–65535"
            ok = false
        }
        val rtsp = rtspPort.trim().toIntOrNull()
        if (rtsp == null || rtsp !in 1..65535) {
            rtspPortError = "Use 1–65535"
            ok = false
        }
        val dvr = dvrPort.trim().toIntOrNull()
        if (dvr == null || dvr !in 1..65535) {
            dvrPortError = "Use 1–65535"
            ok = false
        }
        if (brand != DvrBrand.GENERIC && username.isBlank()) {
            usernameError = "Enter the DVR username"
            ok = false
        }
        val channels = channelCount.trim().toIntOrNull()
        if (brand == DvrBrand.GENERIC && (channels == null || channels !in 1..64)) {
            channelCountError = "Use 1–64"
            ok = false
        }
        if (!ok) return null
        return DvrProfile(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = name.trim(),
            brand = brand,
            host = cleanHost,
            httpPort = http ?: 80,
            rtspPort = rtsp ?: 554,
            dvrPort = dvr ?: 34567,
            username = username.trim(),
            password = password,
            channelCount = if (brand == DvrBrand.GENERIC) (channels ?: 4) else (existing?.channelCount ?: 4),
            channelNames = existing?.channelNames.orEmpty(),
            livePathTemplate = if (brand == DvrBrand.GENERIC) liveTemplate.trim() else "",
            model = existing?.model.orEmpty(),
            isDemo = false,
            createdAt = existing?.createdAt ?: 0L,
        )
    }

    fun runTest() {
        focusManager.clearFocus()
        keyboard?.hide()
        val draft = validateAndBuildDraft() ?: return
        val fingerprintAtStart = currentFingerprint()
        isTesting = true
        testError = null
        scope.launch {
            val result = testConnection(draft)
            isTesting = false
            result.onSuccess { info ->
                testResult = info
                testedFingerprint = fingerprintAtStart
                testError = null
                if (name.isBlank()) {
                    name = info.deviceName.ifBlank { info.model }.ifBlank { defaultName(info.resolvedBrand) }
                }
            }.onFailure { error ->
                testResult = null
                testedFingerprint = null
                testError = MainViewModel.errorMessage(error)
            }
        }
    }

    fun save() {
        focusManager.clearFocus()
        keyboard?.hide()
        val draft = validateAndBuildDraft() ?: return
        val info = testResult.takeIf { isTested }
        val resolvedBrand = when {
            info != null -> info.resolvedBrand
            existing != null && existing.brand != DvrBrand.AUTO -> existing.brand
            draft.brand != DvrBrand.AUTO -> draft.brand
            else -> return
        }
        val count = info?.channelCount ?: existing?.channelCount ?: draft.channelCount
        val names = when {
            info != null -> info.channelNames
            existing != null && existing.channelCount == count -> existing.channelNames
            else -> existing?.channelNames.orEmpty().take(count).let { kept ->
                List(count) { index -> kept.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "Camera %02d".format(index + 1) }
            }
        }
        val finalName = draft.name.ifBlank {
            info?.deviceName?.ifBlank { info.model }?.ifBlank { null } ?: defaultName(resolvedBrand)
        }
        val finalProfile = draft.copy(
            name = finalName,
            brand = resolvedBrand,
            channelCount = count.coerceIn(1, 64),
            channelNames = names,
            model = info?.model?.takeIf { it.isNotBlank() } ?: existing?.model.orEmpty(),
            livePathTemplate = if (resolvedBrand == DvrBrand.GENERIC) liveTemplate.trim() else "",
            createdAt = existing?.createdAt ?: 0L,
        )
        onSave(finalProfile)
    }

    fun selectBrand(newBrand: DvrBrand) {
        if (newBrand == brand) return
        brandName = newBrand.name
        testError = null
        if (newBrand == DvrBrand.GENERIC && liveTemplate.isBlank()) {
            liveTemplate = DvrProfile.DEFAULT_GENERIC_TEMPLATE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .canseiAmbient()
            .imePadding(),
    ) {
        TopBar(
            title = if (isEditing) "Edit DVR" else "Connect a DVR",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                SectionEyebrow(if (isEditing) "EDIT CONNECTION" else "NEW CONNECTION")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isEditing) "Update your DVR" else "Point Cansei at your DVR",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Paper,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Cansei talks directly to your recorder on the local network. Nothing is routed through the cloud.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionEyebrow("DVR BRAND", color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrandOption(
                        brand = DvrBrand.AUTO,
                        selected = brand == DvrBrand.AUTO,
                        onClick = { selectBrand(DvrBrand.AUTO) },
                        modifier = Modifier.weight(1f),
                    )
                    BrandOption(
                        brand = DvrBrand.HIKVISION,
                        selected = brand == DvrBrand.HIKVISION,
                        onClick = { selectBrand(DvrBrand.HIKVISION) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrandOption(
                        brand = DvrBrand.DAHUA,
                        selected = brand == DvrBrand.DAHUA,
                        onClick = { selectBrand(DvrBrand.DAHUA) },
                        modifier = Modifier.weight(1f),
                    )
                    BrandOption(
                        brand = DvrBrand.XMEYE,
                        selected = brand == DvrBrand.XMEYE,
                        onClick = { selectBrand(DvrBrand.XMEYE) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BrandOption(
                        brand = DvrBrand.GENERIC,
                        selected = brand == DvrBrand.GENERIC,
                        onClick = { selectBrand(DvrBrand.GENERIC) },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.weight(1f))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionEyebrow("ADDRESS", color = Muted)
                CanseiTextField(
                    value = host,
                    onValueChange = { host = it; hostError = null },
                    label = "IP address or hostname",
                    placeholder = "192.168.1.64",
                    leadingIcon = Icons.Rounded.Dns,
                    isError = hostError != null,
                    supportingText = hostError ?: if (brand == DvrBrand.GENERIC) null else "The DVR's address on your Wi-Fi or LAN",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (brand) {
                        DvrBrand.AUTO, DvrBrand.HIKVISION, DvrBrand.DAHUA -> {
                            CanseiTextField(
                                value = httpPort,
                                onValueChange = { httpPort = it.filter(Char::isDigit).take(5); httpPortError = null },
                                label = "HTTP port",
                                placeholder = "80",
                                isError = httpPortError != null,
                                supportingText = httpPortError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                                modifier = Modifier.weight(1f),
                            )
                            CanseiTextField(
                                value = rtspPort,
                                onValueChange = { rtspPort = it.filter(Char::isDigit).take(5); rtspPortError = null },
                                label = "RTSP port",
                                placeholder = "554",
                                isError = rtspPortError != null,
                                supportingText = rtspPortError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        DvrBrand.XMEYE -> {
                            CanseiTextField(
                                value = rtspPort,
                                onValueChange = { rtspPort = it.filter(Char::isDigit).take(5); rtspPortError = null },
                                label = "RTSP port",
                                placeholder = "554",
                                isError = rtspPortError != null,
                                supportingText = rtspPortError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                                modifier = Modifier.weight(1f),
                            )
                            CanseiTextField(
                                value = dvrPort,
                                onValueChange = { dvrPort = it.filter(Char::isDigit).take(5); dvrPortError = null },
                                label = "DVRIP port",
                                placeholder = "34567",
                                isError = dvrPortError != null,
                                supportingText = dvrPortError ?: "Recordings",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        DvrBrand.GENERIC -> {
                            CanseiTextField(
                                value = rtspPort,
                                onValueChange = { rtspPort = it.filter(Char::isDigit).take(5); rtspPortError = null },
                                label = "RTSP port",
                                placeholder = "554",
                                isError = rtspPortError != null,
                                supportingText = rtspPortError,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionEyebrow("SIGN IN", color = Muted)
                CanseiTextField(
                    value = username,
                    onValueChange = { username = it; usernameError = null },
                    label = if (brand == DvrBrand.GENERIC) "Username (optional)" else "Username",
                    placeholder = "admin",
                    leadingIcon = Icons.Rounded.Person,
                    isError = usernameError != null,
                    supportingText = usernameError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                )
                CanseiTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = if (brand == DvrBrand.GENERIC) "Password (optional)" else "Password",
                    placeholder = "DVR password",
                    leadingIcon = Icons.Rounded.Lock,
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = Muted,
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboard?.hide() }),
                )
                Text(
                    text = "Stored encrypted on this device with Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedDim,
                )
            }

            if (brand == DvrBrand.GENERIC) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionEyebrow("GENERIC RTSP", color = Muted)
                    CardSurface(modifier = Modifier.fillMaxWidth(), color = Amber.copy(alpha = 0.07f), borderColor = Amber.copy(alpha = 0.25f)) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Rounded.Info, null, tint = Amber, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Generic RTSP always supports live view. If this DVR also exposes XMeye/DVRIP recordings on port 34567, recorded playback is detected automatically when credentials are filled in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Paper.copy(alpha = 0.85f),
                            )
                        }
                    }
                    CanseiTextField(
                        value = dvrPort,
                        onValueChange = { dvrPort = it.filter(Char::isDigit).take(5); dvrPortError = null },
                        label = "DVRIP port (recordings)",
                        placeholder = "34567",
                        isError = dvrPortError != null,
                        supportingText = dvrPortError ?: "Usually 34567 on XMeye-compatible DVRs",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                    )
                    CanseiTextField(
                        value = channelCount,
                        onValueChange = { channelCount = it.filter(Char::isDigit).take(2); channelCountError = null },
                        label = "Channels",
                        placeholder = "4",
                        isError = channelCountError != null,
                        supportingText = channelCountError ?: "How many camera channels your DVR has (1–64)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        textStyle = MonoBody.copy(fontSize = 15.sp, color = Paper),
                    )
                    CanseiTextField(
                        value = liveTemplate,
                        onValueChange = { liveTemplate = it },
                        label = "Live stream URL template",
                        placeholder = DvrProfile.DEFAULT_GENERIC_TEMPLATE,
                        singleLine = false,
                        supportingText = "Placeholders: {host}, {rtspPort}, {channel}, {stream}, {user}, {password}. {channel} is 1-based; {stream} is 0 for main and 1 for sub.",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboard?.hide() }),
                        textStyle = MonoBody.copy(fontSize = 13.sp, color = Paper, lineHeight = 18.sp),
                    )
                }
            } else {
                Text(
                    text = when (brand) {
                        DvrBrand.AUTO -> "Auto-detect tries Hikvision ISAPI, Dahua CGI and XMeye/DVRIP (port 34567), and finds your cameras automatically."
                        DvrBrand.XMEYE -> "XMeye / DVRIP login detects channels on port 34567. Live view uses the DVR's XMeye RTSP path; recordings are fetched over DVRIP and played on the phone."
                        else -> "Camera channels and names are detected automatically when you test the connection."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedDim,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }

            // Result / error feedback
            when {
                testError != null -> ErrorResultCard(testError!!)
                testResult != null && isTested -> {
                    val info = testResult!!
                    SuccessResultCard(info)
                }
                isEditing && isTested && testResult == null -> {
                    CardSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = Lime, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Existing connection. Save your changes, or run a test to refresh device details.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    }
                }
            }
            if (!isTested && testResult != null && !isTesting) {
                Text(
                    text = "Connection details changed — test again before saving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Amber,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        // Bottom action bar
        Surface(color = com.scrambledbytes.canseicctv.ui.theme.InkRaised, shadowElevation = 0.dp) {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(OutlineSoft))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canSave) {
                        CanseiSecondaryButton(
                            text = if (isTesting) "Testing…" else "Test again",
                            onClick = { runTest() },
                            enabled = !isTesting,
                            contentColor = Paper,
                            modifier = Modifier.weight(0.42f),
                        )
                        CanseiPrimaryButton(
                            text = if (isEditing) "Save changes" else "Save DVR",
                            onClick = { save() },
                            trailingIcon = Icons.Rounded.Check,
                            modifier = Modifier.weight(0.58f),
                        )
                    } else {
                        CanseiPrimaryButton(
                            text = if (isTesting) "Testing connection…" else if (testError != null) "Try again" else "Test connection",
                            onClick = { runTest() },
                            loading = isTesting,
                            trailingIcon = if (isTesting) null else Icons.AutoMirrored.Rounded.ArrowForward,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandOption(
    brand: DvrBrand,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Lime.copy(alpha = 0.10f) else CanseiSurface,
        border = BorderStroke(1.dp, if (selected) Lime.copy(alpha = 0.8f) else OutlineSoft),
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = brand.shortLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Lime else Paper,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (selected) Lime else Color.Transparent)
                        .border(1.5.dp, if (selected) Lime else Outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = com.scrambledbytes.canseicctv.ui.theme.OnLime,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = brand.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) Paper.copy(alpha = 0.78f) else MutedDim,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SuccessResultCard(info: ConnectionTestResult) {
    CardSurface(
        modifier = Modifier.fillMaxWidth(),
        color = Lime.copy(alpha = 0.075f),
        borderColor = Lime.copy(alpha = 0.32f),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Lime.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Lime, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("CONNECTION VERIFIED", style = MonoLabel, color = Lime, fontSize = 10.sp)
                    Spacer(Modifier.height(4.dp))
                    val title = info.deviceName.ifBlank { info.model }.ifBlank { info.resolvedBrand.label }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Paper,
                    )
                    Spacer(Modifier.height(3.dp))
                    val parts = buildList {
                        add(info.resolvedBrand.label)
                        add("${info.channelCount} ${if (info.channelCount == 1) "channel" else "channels"}")
                        if (info.model.isNotBlank() && !info.model.equals(title, ignoreCase = true)) add(info.model)
                    }
                    Text(
                        text = parts.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
            if (info.channelNames.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val preview = info.channelNames.take(4).joinToString("  ·  ")
                val suffix = if (info.channelNames.size > 4) "  +${info.channelNames.size - 4} more" else ""
                Text(
                    text = "Channels  $preview$suffix",
                    style = MonoBody.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = Paper.copy(alpha = 0.78f),
                    maxLines = 2,
                )
            }
            info.notes.forEach { note ->
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, null, tint = Amber, modifier = Modifier.size(16.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Amber.copy(alpha = 0.92f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorResultCard(message: String) {
    CardSurface(
        modifier = Modifier.fillMaxWidth(),
        color = LiveWash.copy(alpha = 0.72f),
        borderColor = Live.copy(alpha = 0.38f),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Live.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = LiveBright, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("COULDN'T CONNECT", style = MonoLabel, color = LiveBright, fontSize = 10.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Paper,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Check that your phone is on the same Wi-Fi or LAN and that the DVR is powered on.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
    }
}

private fun defaultName(brand: DvrBrand): String = when (brand) {
    DvrBrand.HIKVISION -> "Hikvision DVR"
    DvrBrand.DAHUA -> "Dahua DVR"
    DvrBrand.XMEYE -> "XMeye DVR"
    DvrBrand.GENERIC -> "RTSP Camera"
    DvrBrand.AUTO -> "My DVR"
}

private fun fingerprintOf(
    brand: DvrBrand,
    host: String,
    httpPort: String,
    rtspPort: String,
    dvrPort: String,
    username: String,
    password: String,
    liveTemplate: String,
): String = listOf(
    brand.name,
    DvrService.normalizeHost(host),
    httpPort.trim().toIntOrNull()?.toString() ?: httpPort.trim(),
    rtspPort.trim().toIntOrNull()?.toString() ?: rtspPort.trim(),
    dvrPort.trim().toIntOrNull()?.toString() ?: dvrPort.trim(),
    username.trim(),
    password,
    if (brand == DvrBrand.GENERIC) liveTemplate.trim() else "",
).joinToString("|")

private fun connectionFingerprint(profile: DvrProfile): String = fingerprintOf(
    brand = profile.brand,
    host = profile.host,
    httpPort = profile.httpPort.toString(),
    rtspPort = profile.rtspPort.toString(),
    dvrPort = profile.dvrPort.toString(),
    username = profile.username,
    password = profile.password,
    liveTemplate = profile.livePathTemplate,
)
