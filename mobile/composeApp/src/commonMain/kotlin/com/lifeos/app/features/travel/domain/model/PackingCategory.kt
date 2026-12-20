package com.lifeos.app.features.travel.domain.model

/** One group of the packing checklist, e.g. "Belgeler". */
data class PackingCategory(
    val name: String,
    val items: List<PackingItem>,
)

data class PackingItem(
    val id: String,
    val label: String,
    val isChecked: Boolean,
)
