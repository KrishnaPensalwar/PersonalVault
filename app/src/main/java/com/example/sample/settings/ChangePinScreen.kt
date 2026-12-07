package com.example.sample.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sample.common.AppMessages
import com.example.sample.navigation.LocalBackStack
import com.example.sample.security.ChangePinViewModel
import com.example.sample.security.ui.SecurityHero
import com.example.sample.security.ui.VaultNavy
import com.example.sample.security.ui.VaultPrimaryButton
import com.example.sample.security.ui.VaultRed
import com.example.sample.security.ui.VaultSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private const val PinLength = 6

@Composable
fun ChangePinScreen(viewModel: ChangePinViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val backStack = LocalBackStack.current
    var current by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            AppMessages.show("PIN changed")
            backStack.removeLastOrNull()
            viewModel.consumeSaved()
        }
    }

    val matches = next.length == PinLength && next == confirm
    val canSave = current.length == PinLength && next.length == PinLength && matches

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF7FBFF), Color(0xFFEAF2FF))))
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp),
        ) {
            SecurityHero(
                title = "Change Vault PIN",
                description = "Enter your current PIN, then choose a new 6-digit PIN. Your vault key stays the same, only its PIN wrap changes.",
                icon = Icons.Default.Lock,
            )
            Spacer(Modifier.height(20.dp))

            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 1.dp,
            ) {
                Column(Modifier.padding(18.dp)) {
                    PinField("Current PIN", current) { current = it.filter(Char::isDigit).take(PinLength) }
                    Spacer(Modifier.height(14.dp))
                    PinField("New PIN", next) { next = it.filter(Char::isDigit).take(PinLength) }
                    Spacer(Modifier.height(10.dp))
                    PinProgress(next.length)
                    Spacer(Modifier.height(14.dp))
                    PinField(
                        "Confirm new PIN",
                        confirm,
                        isError = confirm.length == PinLength && !matches,
                    ) { confirm = it.filter(Char::isDigit).take(PinLength) }
                    if (confirm.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        if (matches) {
                            MatchHint("PINs match", VaultNavy)
                        } else if (confirm.length == PinLength) {
                            MatchHint("PINs do not match", VaultRed)
                        }
                    }
                }
            }

            state.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = VaultRed, fontSize = 13.sp)
            }

            Spacer(Modifier.height(22.dp))
            VaultPrimaryButton("Save new PIN", enabled = canSave) {
                viewModel.onSubmit(current, next, confirm)
            }
        }

        if (state.saving) {
            Box(
                Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = VaultNavy)
            }
        }
    }
}

@Composable
private fun PinField(
    label: String,
    value: String,
    isError: Boolean = false,
    onValue: (String) -> Unit,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val bringIntoView = remember { BringIntoViewRequester() }

    suspend fun reveal() {
        bringIntoView.bringIntoView()
        delay(300)
        bringIntoView.bringIntoView()
    }

    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val digits = raw.filter(Char::isDigit).take(PinLength)
            onValue(digits)
            if (digits.length == PinLength) {
                keyboard?.hide()
                focusManager.clearFocus()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .onFocusEvent { if (it.isFocused) scope.launch { reveal() } },
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VaultNavy,
            focusedLabelColor = VaultNavy,
            cursorColor = VaultNavy,
        ),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Hide PIN" else "Show PIN",
                    tint = VaultSecondary,
                )
            }
        },
    )
}

@Composable
private fun PinProgress(length: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PinLength) { index ->
            Box(
                Modifier
                    .height(8.dp)
                    .width(26.dp)
                    .background(
                        if (index < length) VaultNavy else Color(0xFFD5DCE8),
                        RoundedCornerShape(50),
                    ),
            )
        }
    }
}

@Composable
private fun MatchHint(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.CheckCircle, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
