package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val PURCHASES_KEY = stringPreferencesKey("shop_purchases")
private val MENU_KEY = stringPreferencesKey("shop_menu")

/** Everything bought in the shop, as the text the habits module writes, or null before the first. */
fun DataStore<Preferences>.getPurchases(): Flow<String?> = data.map { it[PURCHASES_KEY] }.distinctUntilChanged()

/** The shop's treats, as the text the habits module writes, or null until the menu is changed. */
fun DataStore<Preferences>.getShopMenu(): Flow<String?> = data.map { it[MENU_KEY] }.distinctUntilChanged()

/** Adds [purchase], a line, to what was bought. */
suspend fun DataStore<Preferences>.addPurchase(purchase: String) {
  edit { prefs ->
    val before = prefs[PURCHASES_KEY]
    prefs[PURCHASES_KEY] = if (before.isNullOrEmpty()) purchase else "$before\n$purchase"
  }
}

/** Saves the shop's treats. */
suspend fun DataStore<Preferences>.setShopMenu(menu: String) {
  edit { it[MENU_KEY] = menu }
}
