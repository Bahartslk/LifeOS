package com.lifeos.app.features.ai.presentation.sections

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing

/**
 * Approves something the AI prepared: progress while it is saved, then
 * disabled with a check mark, so it can't be done twice. [label] and
 * [description] are the texts for the state it is in.
 */
@Composable
fun ConfirmActionButton(
    label: String,
    description: String,
    isWorking: Boolean,
    isDone: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isWorking && !isDone,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                isWorking -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                isDone -> Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            if (isWorking || isDone) Spacer(Modifier.width(LifeOSSpacing.xs))
            Text(label)
        }
    }
}
