package com.miaowufm.player.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.appDialogContainerColor

@Composable
fun TipCoinDialog(
    title: String,
    coinBalance: Int,
    onDismiss: () -> Unit,
    onTip: (Int) -> Unit
) {
    var selectedAmount by remember { mutableStateOf(1) }
    var customAmount by remember { mutableStateOf("") }
    val quickAmounts = listOf(1, 5, 10, 20, 50)
    val submitAmount = (customAmount.toIntOrNull() ?: selectedAmount).coerceIn(1, 999)

    AppAlertDialog(
        containerColor = appDialogContainerColor(),
        tonalElevation = 0.dp,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = onDismiss,
        title = { Text("选择投币数量") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("当前余额：$coinBalance 喵币", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(quickAmounts) { amount ->
                        TipAmountChip(
                            amount = amount,
                            selected = customAmount.isBlank() && selectedAmount == amount,
                            onClick = {
                                selectedAmount = amount
                                customAmount = ""
                            }
                        )
                    }
                }
                AppTextField(
                    value = customAmount,
                    onValueChange = { value -> customAmount = value.filter { it.isDigit() }.take(3) },
                    modifier = Modifier.fillMaxWidth(),
                    label = "自定义数量",
                    placeholder = "1-999",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            AppDialogButtonRow(
                dismissText = "取消",
                onDismiss = onDismiss,
                confirmText = "投 $submitAmount 喵币",
                onConfirm = { onTip(submitAmount) }
            )
        },
        dismissButton = {}
    )
}

@Composable
fun TipAmountChip(amount: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .appSilentClickable(onClick = onClick),
        shape = AppShapes.Control,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text("${amount}枚", style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
    }
}
