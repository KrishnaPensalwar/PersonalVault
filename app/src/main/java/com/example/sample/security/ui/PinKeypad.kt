package com.example.sample.security.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


@Composable
fun PinKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: Dp = 72.dp,
    onBiometric: (() -> Unit)? = null,
) {
    val rows = listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9'))
    val gap = 10.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val rowHeight = if (constraints.hasBoundedHeight) {
            ((maxHeight - gap * 3) / 4).coerceIn(44.dp, keyHeight)
        } else {
            keyHeight
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(rowHeight),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    row.forEach { digit ->
                        KeypadNumber(digit, Modifier.weight(1f).fillMaxHeight()) { onDigit(digit) }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(rowHeight),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                Spacer(Modifier.weight(1f))
                KeypadNumber('0', Modifier.weight(1f).fillMaxHeight()) { onDigit('0') }
                KeypadAction(Modifier.weight(1f).fillMaxHeight(), enabled = true, onClick = onBackspace) {
                    Box(
                        Modifier.size(28.dp).background(Color(0xFF1D4ED8), RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Close, "Delete digit", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadNumber(digit: Char, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = VaultCard,
        shadowElevation = 1.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(digit.toString(), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = VaultText)
//            Text(KeyLetters[digit].orEmpty(), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF777C87))
        }
    }
}

@Composable
private fun KeypadAction(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (enabled) Color(0xFFE7F0FF) else VaultCard,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
