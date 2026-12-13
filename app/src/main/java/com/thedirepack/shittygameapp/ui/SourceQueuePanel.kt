package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.core.SourceContainer

/** Horizontally scrollable queue of pending sources; tapping the front source dispatches it. */
@Composable
fun SourceQueuePanel(
    sources: List<SourceContainer>,
    onDispatchFront: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sources.forEachIndexed { index, source ->
            val isFront = index == 0
            Box(
                modifier = Modifier
                    .widthIn(min = 72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isFront) {
                            ArtPalette.colorFor(source.color)
                        } else {
                            ArtPalette.colorFor(source.color).copy(alpha = 0.35f)
                        },
                    )
                    .then(
                        if (isFront) {
                            Modifier
                                .semantics {
                                    contentDescription = "Dispatch front source color ${source.color.value} quota ${source.quota}"
                                }
                                .clickable(onClick = onDispatchFront)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isFront) "▶ ${source.quota}" else "${source.quota}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
        }
        if (sources.isEmpty()) {
            Text(
                text = "—",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
