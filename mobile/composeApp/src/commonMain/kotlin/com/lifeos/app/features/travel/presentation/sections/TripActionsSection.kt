package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppOutlinedButton
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/** "Düzenle" and "Seyahati Sil" at the end of Travel Detail, like Task Detail's actions. */
@Composable
fun TripActionsSection(
    enabled: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
        AppOutlinedButton(
            text = TravelStrings.DETAIL_ACTION_EDIT,
            onClick = onEditClick,
            enabled = enabled,
            leadingIcon = Icons.Filled.Edit,
        )
        AppOutlinedButton(
            text = TravelStrings.DETAIL_ACTION_DELETE,
            onClick = onDeleteClick,
            enabled = enabled,
            leadingIcon = Icons.Filled.Delete,
        )
    }
}

@Preview
@Composable
private fun TripActionsSectionPreview() {
    LifeOSTheme {
        TripActionsSection(enabled = true, onEditClick = {}, onDeleteClick = {})
    }
}
