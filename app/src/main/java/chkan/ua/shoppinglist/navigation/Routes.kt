package chkan.ua.shoppinglist.navigation

import chkan.ua.core.models.ListRole
import kotlinx.serialization.Serializable

@Serializable
object FirstListRoute

@Serializable
object ListsRoute

@Serializable
data class ItemsRoute(val listId: String, val listTitle: String, val role: String )

@Serializable
object SettingsRoute

@Serializable
data object PaywallRoute