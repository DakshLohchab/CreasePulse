package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.model.PlayerRole
import com.example.ui.theme.LocalCricketColors

private enum class OtpStep {
    ENTER_PHONE,
    VERIFY_CODE,
    COMPLETE_PROFILE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val localRepo = remember(context) { LocalSessionAndGullyRepository.getInstance(context) }
    val cricketColors = LocalCricketColors.current

    // 0 = Google Cloud Sign-In, 1 = Offline OTP Sign-In (Low/No Internet)
    var selectedMode by remember { mutableIntStateOf(0) }
    var isCheckingAuto by remember { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // OTP & Profile Onboarding state
    var otpStep by remember { mutableStateOf(OtpStep.ENTER_PHONE) }
    var contactPhone by remember { mutableStateOf("") }
    var generatedOtp by remember { mutableStateOf<String?>(null) }
    var enteredOtp by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("22") }
    var email by remember { mutableStateOf("") }
    var preferredRole by remember { mutableStateOf(PlayerRole.ALL_ROUNDER) }
    var beginnerModePref by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAuto = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAuto = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Stadium Banner Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(205.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_stadium_hero_1794749327716),
                    contentDescription = "Floodlit local cricket stadium",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            RoundedCornerShape(50)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LEAGUES • GULLY • SUNDAY T20",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Score local leagues, Sunday pickup games & gully cricket — online or offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Explicit User Choice: Google Sign-In vs Offline OTP Sign-In
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "CHOOSE HOW YOU WANT TO SIGN IN",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AuthTabButton(
                        selected = selectedMode == 0,
                        icon = Icons.Filled.CloudDone,
                        title = "Google Sign-In",
                        subtitle = "Cloud Sync & Leagues",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_google_signin"),
                        onClick = {
                            selectedMode = 0
                            errorMessage = null
                        }
                    )
                    AuthTabButton(
                        selected = selectedMode == 1,
                        icon = Icons.Filled.PhoneAndroid,
                        title = "OTP Sign-In",
                        subtitle = "Works Offline / Low Signal",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_otp_signin"),
                        onClick = {
                            selectedMode = 1
                            errorMessage = null
                        }
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (selectedMode == 0) {
                    // GOOGLE SIGN-IN PANEL
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Best when you have internet: syncs leagues across phones, supports 6-char Join Codes & Battery-Loss Scorer Handoff.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                errorMessage = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    }
                                )
                            },
                            enabled = !isSigningIn && !isCheckingAuto,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn || isCheckingAuto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (isCheckingAuto) "Checking session..." else "Signing in...",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Text(
                                    text = "Sign in with Google",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                selectedMode = 1
                                errorMessage = null
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Weak internet on the ground? Use Offline OTP Login →",
                                color = cricketColors.maximumSix
                            )
                        }
                    }
                } else {
                    // OFFLINE OTP LOGIN + PROFILE ONBOARDING PANEL
                    when (otpStep) {
                        OtpStep.ENTER_PHONE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "No internet on the ground? Enter your contact number to generate an instant on-device 6-digit OTP and score offline.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = contactPhone,
                                    onValueChange = { contactPhone = it.take(16) },
                                    label = { Text("Mobile / Contact Number") },
                                    placeholder = { Text("e.g. 9876543210") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_phone_input")
                                )
                                Button(
                                    onClick = {
                                        errorMessage = null
                                        localRepo.generateLocalOtp(contactPhone)
                                            .onSuccess { code ->
                                                generatedOtp = code
                                                enteredOtp = ""
                                                otpStep = OtpStep.VERIFY_CODE
                                            }
                                            .onFailure { err ->
                                                errorMessage = err.localizedMessage
                                            }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("send_otp_button")
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Get 6-Digit Offline OTP", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        OtpStep.VERIFY_CODE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AnimatedVisibility(visible = generatedOtp != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(14.dp)
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "ON-DEVICE OFFLINE OTP PASSCODE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = generatedOtp ?: "",
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Works with zero signal • Tap Auto-Fill",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { enteredOtp = generatedOtp.orEmpty() },
                                                modifier = Modifier.testTag("autofill_otp_button")
                                            ) {
                                                Text("Auto-Fill")
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = enteredOtp,
                                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) enteredOtp = it },
                                    label = { Text("Enter 6-Digit OTP") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_code_input")
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            otpStep = OtpStep.ENTER_PHONE
                                            errorMessage = null
                                        },
                                        modifier = Modifier.weight(1f).height(50.dp)
                                    ) {
                                        Text("Change Number")
                                    }
                                    Button(
                                        onClick = {
                                            errorMessage = null
                                            localRepo.verifyLocalOtp(contactPhone, enteredOtp)
                                                .onSuccess { existingProfile ->
                                                    if (existingProfile != null) {
                                                        // Pre-populate if user wants or sign right in
                                                        fullName = existingProfile.fullName
                                                        ageText = existingProfile.age.toString()
                                                        email = existingProfile.email
                                                        preferredRole = existingProfile.preferredRole
                                                        beginnerModePref = existingProfile.isBeginnerMode
                                                        onAuthSuccess()
                                                    } else {
                                                        otpStep = OtpStep.COMPLETE_PROFILE
                                                    }
                                                }
                                                .onFailure { err ->
                                                    errorMessage = err.localizedMessage
                                                }
                                        },
                                        enabled = enteredOtp.length == 6,
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .height(50.dp)
                                            .testTag("verify_otp_button")
                                    ) {
                                        Text("Verify OTP", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        OtpStep.COMPLETE_PROFILE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "OTP Verified! Complete Your Cricketer Profile",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Your Full Name *") },
                                    placeholder = { Text("e.g. Rohit Verma") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_name_input")
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = ageText,
                                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) ageText = it },
                                        label = { Text("Age *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .testTag("profile_age_input")
                                    )
                                    OutlinedTextField(
                                        value = contactPhone,
                                        onValueChange = { contactPhone = it.take(16) },
                                        label = { Text("Contact Number *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1.6f)
                                            .testTag("profile_contact_input")
                                    )
                                }

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    label = { Text("Email Address (Optional)") },
                                    placeholder = { Text("e.g. rohit@cricket.com") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_email_input")
                                )

                                Text("Playing Role", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PlayerRole.entries.forEach { role ->
                                        FilterChip(
                                            selected = preferredRole == role,
                                            onClick = { preferredRole = role },
                                            label = { Text(role.label) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Beginner-Friendly Guided Scoring",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Shows plain-English labels & step-by-step tips for your first match",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = beginnerModePref,
                                        onCheckedChange = { beginnerModePref = it }
                                    )
                                }

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        val parsedAge = ageText.toIntOrNull() ?: 22
                                        localRepo.saveAndActivateOtpProfile(
                                            contactPhone = contactPhone,
                                            fullName = fullName,
                                            age = parsedAge,
                                            email = email,
                                            preferredRole = preferredRole,
                                            isBeginnerMode = beginnerModePref
                                        ).onSuccess {
                                            onAuthSuccess()
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("complete_profile_button")
                                ) {
                                    Text(
                                        text = "Save Profile & Start Scoring",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Standout feature highlights
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureRow(
                    icon = Icons.Filled.SportsCricket,
                    tint = MaterialTheme.colorScheme.primary,
                    title = "Gully Cricket, Sunday Pickup & Full Leagues",
                    subtitle = "Start a 5-over gully game or Sunday T20 in 10 seconds — rename auto-generated players anytime."
                )
                FeatureRow(
                    icon = Icons.Filled.School,
                    tint = cricketColors.maximumSix,
                    title = "Beginner-Friendly Guided Scoring Mode",
                    subtitle = "Simple vs Pro Pad toggle, plain-English buttons & 'What to Tap Next' coach banner."
                )
                FeatureRow(
                    icon = Icons.Filled.Bolt,
                    tint = cricketColors.boundaryFour,
                    title = "Works Offline (OTP) or Cloud Synced (Google)",
                    subtitle = "No signal on the ground? Use OTP login. Back online? Sync leagues & Scorer Handoff PINs."
                )
            }
        }
    }
}

@Composable
private fun AuthTabButton(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.Bold)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    val cricketColors = LocalCricketColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
