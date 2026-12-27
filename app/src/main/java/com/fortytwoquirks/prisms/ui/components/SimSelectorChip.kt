package com.fortytwoquirks.prisms.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.SimSelectionHelper
import com.fortytwoquirks.prisms.domain.SimSlotInfo

/**
 * Compact dual-SIM picker chip shown only when 2+ SIMs are active.
 * Displays a colored dot (carrier tint when available) and "SIM 1" / "SIM 2";
 * tapping opens a dropdown with full carrier names and smart-default indicator.
 */
@Composable
fun SimSelectorChip(
    sims: List<SimSlotInfo>,
    selectedSubId: Int?,
    smartSuggestedSubId: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sims.size < 2) return
    var expanded by remember { mutableStateOf(false) }
    val activeSim = sims.firstOrNull { it.subscriptionId == selectedSubId }
        ?: sims.firstOrNull { it.subscriptionId == smartSuggestedSubId }
        ?: sims.first()
    val dotColor = if (activeSim.iconTint != 0) Color(activeSim.iconTint) else MaterialTheme.colorScheme.primary

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "SIM ${activeSim.slotIndex + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            sims.forEach { sim ->
                val isSelected = sim.subscriptionId == activeSim.subscriptionId
                val isSmart = sim.subscriptionId == smartSuggestedSubId
                val simDot = if (sim.iconTint != 0) Color(sim.iconTint) else MaterialTheme.colorScheme.primary
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(simDot)
                            )
                            Spacer(Modifier.width(10.dp))
                            val suffix = when {
                                isSelected && isSmart -> " (selected · smart)"
                                isSelected -> " (selected)"
                                isSmart -> " (smart)"
                                else -> ""
                            }
                            Text(
                                text = SimSelectionHelper.shortLabel(sim) + suffix,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(sim.subscriptionId)
                    }
                )
            }
        }
    }
}
