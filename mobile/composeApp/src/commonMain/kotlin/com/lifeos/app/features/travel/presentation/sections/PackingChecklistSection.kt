package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.components.StatusChip
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.domain.model.PackingCategory
import com.lifeos.app.features.travel.domain.model.PackingItem
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The AI plan's packing list, grouped by category. Ticks live only in the
 * screen's state (the backend doesn't store them), which the note says.
 */
@Composable
fun PackingChecklistSection(
    categories: List<PackingCategory>,
    onItemToggled: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allItems = categories.flatMap { it.items }
    val checkedCount = allItems.count { it.isChecked }

    AppCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = TravelStrings.PACKING_TITLE, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            StatusChip(label = TravelStrings.packingProgressLabel(checkedCount, allItems.size))
        }
        categories.forEach { category ->
            Spacer(modifier = Modifier.height(LifeOSSpacing.md))
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Column {
                category.items.forEach { item ->
                    PackingItemRow(item = item, onToggle = { onItemToggled(item.id) })
                }
            }
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Text(
            text = TravelStrings.PACKING_NOT_SAVED_NOTE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PackingItemRow(item: PackingItem, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = item.isChecked, role = Role.Checkbox, onValueChange = { onToggle() })
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LifeOSSpacing.sm),
    ) {
        Checkbox(checked = item.isChecked, onCheckedChange = null)
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
            color = if (item.isChecked) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview
@Composable
private fun PackingChecklistSectionPreview() {
    LifeOSTheme {
        PackingChecklistSection(
            categories = listOf(
                PackingCategory("Belgeler", listOf(PackingItem("0-0", "Pasaport", true))),
                PackingCategory("Elektronik", listOf(PackingItem("1-0", "Powerbank", false))),
            ),
            onItemToggled = {},
        )
    }
}
