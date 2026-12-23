package com.eid.wedjat.ui.model

/** One row on the vault screen. The password is carried for filling, never shown. */
data class VaultRow(
    val id: String,
    val title: String,
    val username: String,
    val host: String,
    val hasPassword: Boolean,
)

/** What the browser can offer about the page that is open right now. */
data class VaultOfferUi(
    val host: String,
    val save: Boolean,
    val username: String = "",
    val rows: List<VaultRow> = emptyList(),
)

data class VaultUi(
    val rows: List<VaultRow> = emptyList(),
    val query: String = "",
    val message: String? = null,
    val error: String? = null,
    val offer: VaultOfferUi? = null,
)
