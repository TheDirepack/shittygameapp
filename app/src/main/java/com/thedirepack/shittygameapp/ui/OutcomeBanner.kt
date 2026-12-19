package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome

/** Win/loss feedback with the contextual action (next level on win, retry on loss). */
@Composable
fun OutcomeBanner(
    outcome: Outcome,
    onNextLevel: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
    wonText: String? = null,
    lostText: String? = null,
    showNextOnWin: Boolean = true,
) {
    if (outcome == Outcome.RUNNING) return
    val won = outcome == Outcome.WON
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (won) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (won) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (won) {
                    wonText ?: stringResource(R.string.outcome_won)
                } else {
                    lostText ?: stringResource(R.string.outcome_lost)
                },
                style = MaterialTheme.typography.titleMedium,
            )
            if (won && showNextOnWin) {
                Button(onClick = onNextLevel) {
                    Text(stringResource(R.string.next_level))
                }
            } else if (!won) {
                Button(onClick = onRestart) {
                    Text(stringResource(R.string.restart))
                }
            }
        }
    }
}
