package com.bluetooth.gamepad.play

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bluetooth.gamepad.bluetooth.PollingRate
import com.bluetooth.gamepad.motion.MotionMode
import com.bluetooth.gamepad.motion.sensitivityText
import com.bluetooth.gamepad.motion.sensitivityToSlider
import com.bluetooth.gamepad.motion.sliderToSensitivity
import com.bluetooth.gamepad.ui.ChipOption
import com.bluetooth.gamepad.ui.ChoiceChips

class LiveTuning(
    val onSensitivity: (Float) -> Unit = {},
    val onInvertX: (Boolean) -> Unit = {},
    val onInvertY: (Boolean) -> Unit = {},
    val onPollingRate: (PollingRate) -> Unit = {}
)

@Composable
internal fun LiveTuningPanel(
    mode: MotionMode,
    motionAvailable: Boolean,
    sensitivity: Float,
    invertX: Boolean,
    invertY: Boolean,
    pollingRate: PollingRate,
    tuning: LiveTuning,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(300.dp)
            .background(cs.surface.copy(alpha = 0.97f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Live tuning", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = cs.onSurfaceVariant)
            }
        }
        if (motionAvailable) {
            Text(
                "Sensitivity: ${sensitivityText(mode, sensitivity)}",
                fontSize = 12.sp,
                color = cs.onSurfaceVariant
            )
            Slider(
                value = sensitivityToSlider(sensitivity),
                onValueChange = { tuning.onSensitivity(sliderToSensitivity(it)) }
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Invert X", fontSize = 12.sp, color = cs.onSurface)
                Switch(checked = invertX, onCheckedChange = tuning.onInvertX)
                if (mode == MotionMode.AIM) {
                    Text("Invert Y", fontSize = 12.sp, color = cs.onSurface, modifier = Modifier.padding(start = 8.dp))
                    Switch(checked = invertY, onCheckedChange = tuning.onInvertY)
                }
            }
        }
        Text("Stick update rate", fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        ChoiceChips(
            options = PollingRate.entries.map { ChipOption(it, it.label) },
            selected = pollingRate,
            onSelect = tuning.onPollingRate
        )
        Spacer(Modifier.height(8.dp))
    }
}
