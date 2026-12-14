package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.DifficultyTier

/** Compact shared header bar for playable modes with back navigation, optional difficulty tier, and restart. */
@Composable
fun ModeTopBar(
    title: String,
    levelIndex: Int,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
    difficultyTier: DifficultyTier? = null,
) {
    val backCd = stringResource(R.string.back_to_modes_cd)
    val restartCd = stringResource(R.string.restart_level_cd)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.semantics { contentDescription = backCd },
            ) {
                Text("← ${stringResource(R.string.back_to_modes)}")
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.level_badge, levelIndex + 1),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (difficultyTier != null) {
                    val badgeColor = when (difficultyTier) {
                        DifficultyTier.TUTORIAL -> Color(0xFF4CAF50)
                        DifficultyTier.EASY -> Color(0xFF29B6F6)
                        DifficultyTier.MEDIUM -> Color(0xFFFFB300)
                        DifficultyTier.HARD -> Color(0xFFFF7043)
                        DifficultyTier.EXPERT -> Color(0xFFE53935)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = difficultyTier.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            TextButton(
                onClick = onRestart,
                modifier = Modifier.semantics { contentDescription = restartCd },
            ) {
                Text(stringResource(R.string.restart))
            }
        }
    }
}
