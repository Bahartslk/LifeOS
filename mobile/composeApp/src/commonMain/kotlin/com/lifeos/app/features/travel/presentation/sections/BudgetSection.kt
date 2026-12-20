package com.lifeos.app.features.travel.presentation.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lifeos.app.core.designsystem.components.AppCard
import com.lifeos.app.core.designsystem.theme.LifeOSSpacing
import com.lifeos.app.core.designsystem.theme.LifeOSTheme
import com.lifeos.app.features.travel.domain.model.BudgetSummary
import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.presentation.TravelStrings
import org.jetbrains.compose.ui.tooling.preview.Preview

/**
 * The AI plan's suggested split of the user's own budget, one bar per
 * category. It says so explicitly and shows no "spent" figure: the app
 * tracks no spending.
 */
@Composable
fun BudgetSection(
    budget: BudgetSummary,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Text(text = TravelStrings.BUDGET_TITLE, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(LifeOSSpacing.md))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = TravelStrings.BUDGET_TOTAL_LABEL, style = MaterialTheme.typography.titleMedium)
            Text(
                text = TravelStrings.moneyLabel(budget.total, budget.currency),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(LifeOSSpacing.md)) {
            BudgetShareRow(TravelStrings.BUDGET_ACCOMMODATION_LABEL, budget.accommodation, budget)
            BudgetShareRow(TravelStrings.BUDGET_TRANSPORTATION_LABEL, budget.transportation, budget)
            BudgetShareRow(TravelStrings.BUDGET_FOOD_LABEL, budget.food, budget)
            BudgetShareRow(TravelStrings.BUDGET_ACTIVITIES_LABEL, budget.activities, budget)
            BudgetShareRow(TravelStrings.BUDGET_MISCELLANEOUS_LABEL, budget.miscellaneous, budget)
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.lg))
        if (budget.note != null) {
            Text(text = budget.note, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(LifeOSSpacing.sm))
        }
        Text(
            text = TravelStrings.BUDGET_SUGGESTION_NOTE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BudgetShareRow(label: String, amount: Int, budget: BudgetSummary) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = TravelStrings.moneyLabel(amount, budget.currency),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(LifeOSSpacing.xs))
        LinearProgressIndicator(
            progress = { if (budget.total == 0) 0f else amount.toFloat() / budget.total },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun BudgetSectionPreview() {
    LifeOSTheme {
        BudgetSection(
            budget = BudgetSummary(
                currency = TripCurrency.TRY,
                total = 60_000,
                accommodation = 24_000,
                transportation = 18_000,
                food = 9_000,
                activities = 6_000,
                miscellaneous = 3_000,
                note = "Bu bütçe lüks konaklama için dar olabilir.",
            ),
        )
    }
}
