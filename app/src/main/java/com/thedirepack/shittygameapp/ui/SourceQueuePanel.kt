package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.core.SourceContainer

/**
 * Multi-column crate grid for Ant Art. The top crate of every column is
 * accessible and tappable; crates behind it remain visibly queued in each column.
 */
@Composable
fun SourceQueuePanel(
    sources: List<SourceContainer>,
    onDispatchSource: (String) -> Unit,
    modifier: Modifier = Modifier,
    laneCount: Int = 4,
    visibleRows: Int = 4,
) {
    val byLane = (0 until laneCount).map { lane ->
        sources.filter { it.lane == lane }
    }
    val rowCount = (byLane.maxOfOrNull { it.size } ?: 0).coerceAtMost(visibleRows).coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in 0 until rowCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (lane in 0 until laneCount) {
                    val source = byLane[lane].getOrNull(row)
                    val isFront = row == 0 && source != null
                    if (source != null) {
                        val color = ArtPalette.colorFor(source.color)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isFront) 52.dp else 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isFront) color else color.copy(alpha = 0.38f))
                                .then(
                                    if (isFront) {
                                        Modifier
                                            .border(2.5.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                                            .semantics {
                                                contentDescription = "Dispatch lane ${lane + 1} color ${source.color.value} quota ${source.quota}"
                                            }
                                            .clickable { onDispatchSource(source.id) }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${source.quota}",
                                style = if (isFront) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (row == 0) 52.dp else 40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                }
            }
        }
    }
}
