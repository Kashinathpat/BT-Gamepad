package com.bluetooth.gamepad.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class ChipOption<T>(val value: T, val label: String, val enabled: Boolean = true)

@Composable
internal fun <T> ChoiceChips(options: List<ChipOption<T>>, selected: T, onSelect: (T) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val active = option.value == selected && option.enabled
            Surface(
                onClick = { if (option.enabled) onSelect(option.value) },
                enabled = option.enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                shape = RoundedCornerShape(999.dp),
                color = if (active) cs.primary else cs.surfaceContainerHigh,
                border = if (active) null else BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        option.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) cs.onPrimary else cs.onSurface
                    )
                }
            }
        }
    }
}
