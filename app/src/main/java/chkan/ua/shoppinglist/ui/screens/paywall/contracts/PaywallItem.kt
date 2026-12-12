package chkan.ua.shoppinglist.ui.screens.paywall.contracts

data class PaywallItem(
    val id: String,
    val isSelected: Boolean = false,
    val price: String,
    val pricePerMonth: String? = null,
)