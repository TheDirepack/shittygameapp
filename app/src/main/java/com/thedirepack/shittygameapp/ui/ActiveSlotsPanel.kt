package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.core.ActiveJob

/** Shows the fixed number of active slots; filled slots show the running job's remaining quota. */
@Composable
fun ActiveSlotsPanel(
    activeJobs: List<ActiveJob>,
    maxActiveSlots: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(maxActiveSlots) { index ->
            val job = activeJobs.getOrNull(index)
            Box(
                modifier = Modifier
                    .widthIn(min = 56.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (job != null) ArtPalette.colorFor(job.color)
                        else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (job != null) "${job.remainingQuota}" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (job != null) androidx.compose.ui.graphics.Color.White
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
