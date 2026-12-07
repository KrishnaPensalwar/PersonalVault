package com.example.sample.security.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.vaulet.app.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PinSetupFlow(
    error: String?,
    saving: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    onSubmit: (pin: String, confirmPin: String, recoveryQuestionId: Int, recoveryAnswer: String) -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var pin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    when (step) {
        0 -> SetupVaultPinScreen(
            confirming = false,
            error = localError ?: error,
            onBack = onDismiss,
            onPinReady = {
                pin = it
                localError = null
                step = 1
            },
        )

        1 -> SetupVaultPinScreen(
            confirming = true,
            error = localError,
            onBack = { step = 0; localError = null },
            onPinReady = { confirm ->
                if (confirm != pin) {
                    localError = "PINs do not match."
                } else {
                    localError = null
                    step = 2
                }
            },
        )

        else -> SetupRecoveryQuestionScreen(
            error = localError ?: error,
            saving = saving,
            onBack = { step = 1 },
            onComplete = { questionId, answer -> onSubmit(pin, pin, questionId, answer) },
        )
    }
}

@Composable
fun SetupVaultPinScreen(
    confirming: Boolean,
    error: String?,
    onBack: (() -> Unit)?,
    onPinReady: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var pinVisible by remember(confirming) { mutableStateOf(false) }
    var rejected by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pending) {
        val value = pending ?: return@LaunchedEffect
        withFrameNanos { }
        onPinReady(value)
        pending = null
        pin = ""
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF7FBFF), Color(0xFFEAF2FF))))
            .navigationBarsPadding(),
    ) {
        val screenHeight = maxHeight
        val landscape = maxWidth > maxHeight
        val short = screenHeight < 740.dp
        val shield = when {
            landscape -> 44.dp
            screenHeight < 640.dp -> 48.dp
            short -> 72.dp
            else -> 104.dp
        }
        Column(
            Modifier
                .fillMaxSize()
                .then(if (landscape) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 20.dp)
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VaultHeader(if (confirming) "Confirm Vault PIN" else "Setup Vault PIN", onBack)
            Image(
                painterResource(R.drawable.ic_vault_shield),
                contentDescription = null,
                modifier = Modifier.size(shield),
                contentScale = ContentScale.Fit,
            )
            Text(
                if (confirming) "Confirm Vault PIN" else "Create Vault PIN",
                fontSize = if (short) 22.sp else 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0B1F44),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (confirming) {
                    "Re-enter the same 6-digit PIN to confirm it."
                } else {
                    "Set a 6-digit PIN to quickly unlock your vault and decrypt credentials on this device."
                },
                fontSize = if (short) 13.sp else 15.sp,
                lineHeight = if (short) 16.sp else 20.sp,
                color = Color(0xFF5C6578),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (short) 6.dp else 10.dp))
            PinIndicators(length = pin.length, pin = pin, visible = pinVisible)
            Spacer(Modifier.height(4.dp))
            Text(
                "${pin.length} of $PinLength digits entered",
                color = Color(0xFF4B5568),
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            )
            TextButton(onClick = { pinVisible = !pinVisible }) {
                Icon(
                    if (pinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = null,
                    tint = Color(0xFF1D4ED8),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (pinVisible) "Hide PIN" else "See entered PIN",
                    color = Color(0xFF1D4ED8),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
            if (!confirming) {
                Spacer(Modifier.height(if (short) 6.dp else 10.dp))
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White
                ) {
                    Column(Modifier.padding(if (short) 10.dp else 14.dp)) {
                        Text(
                            "Hardware Security Protocol",
                            fontWeight = FontWeight.Bold,
                            fontSize = if (short) 13.sp else 15.sp,
                            color = Color(0xFF0B1F44),
                        )
                        Spacer(Modifier.height(4.dp))
                        ProtocolLine("6 digits required for key derivation", compact = short)
                        ProtocolLine("Avoid simple repetitions (e.g. 111111)", compact = short)
                        ProtocolLine("Hardware-backed Keystore AES-256", compact = short)
                    }
                }
            }
            (rejected ?: error)?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = VaultRed, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            if (confirming && !landscape) Spacer(Modifier.weight(1f))
            PinKeypad(
                onDigit = { digit ->
                    if (pin.length >= PinLength) return@PinKeypad
                    pin += digit
                    rejected = null
                    if (pin.length == PinLength) {
                        if (pin.all { it == pin.first() }) {
                            rejected = "Avoid using six identical digits."
                            pin = ""
                            return@PinKeypad
                        }
                        pending = pin
                    }
                },
                onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                keyHeight = if (landscape) 60.dp else 72.dp,
                modifier = Modifier
                    .then(if (landscape || confirming) Modifier else Modifier.weight(1f))
                    .padding(top = 8.dp),
            )
            if (screenHeight >= 620.dp) {
                Spacer(Modifier.height(if (short) 6.dp else 10.dp))
                Surface(shape = RoundedCornerShape(50), color = Color(0xFFE7F0FF)) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Info,
                            null,
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Both entries must match before recovery setup.",
                            color = Color(0xFF1D4ED8),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        if (pending != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xCCF7FBFF)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF1D4ED8))
            }
        }
    }
}

@Composable
private fun ProtocolLine(text: String, compact: Boolean = false) {
    Row(
        Modifier.padding(vertical = if (compact) 1.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.CheckCircle,
            null,
            tint = Color(0xFF12B76A),
            modifier = Modifier.size(if (compact) 14.dp else 18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = if (compact) 12.sp else 14.sp, color = Color(0xFF3D4658))
    }
}
