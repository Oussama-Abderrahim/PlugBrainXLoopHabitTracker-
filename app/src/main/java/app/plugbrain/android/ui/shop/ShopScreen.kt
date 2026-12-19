package app.plugbrain.android.ui.shop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Treat
import app.plugbrain.android.ui.boss.bossColor
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonTertiary
import app.plugbrain.android.ui.today.xpColor

/**
 * The shop: the coins held, then the passes the app applies and the treats bought on honor, each at
 * its price, and what was bought last. Closed, with why, while the coins or the time bank owe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
  state: ShopState?,
  onBuyPass: (Pass, target: String?) -> Unit,
  onBuyTreat: (Treat) -> Unit,
  onSaveMenu: (List<Treat>) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The pass whose habit or app is being picked, the purchase being confirmed, the menu being edited.
  var picking by rememberSaveable { mutableStateOf<Pass?>(null) }
  var confirming by rememberSaveable { mutableStateOf<Int?>(null) }
  var isEditing by rememberSaveable { mutableStateOf(false) }
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.shop_title), style = MaterialTheme.typography.headlineSmall) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.shop_close))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (state != null) {
      ShopContent(
        state = state,
        onPass = { offer -> if (offer.pass == Pass.DOUBLE_BANK) confirming = DOUBLE_BANK else picking = offer.pass },
        onTreat = { confirming = state.treats.indexOf(it) },
        onEdit = { isEditing = true },
        modifier = Modifier.padding(innerPadding),
      )
      picking?.let { pass ->
        PassChoiceDialog(
          offer = state.passes.first { it.pass == pass },
          onPick = { target ->
            picking = null
            onBuyPass(pass, target)
          },
          onDismiss = { picking = null },
        )
      }
      confirming?.let { index ->
        val treat = state.treats.getOrNull(index)
        ConfirmDialog(
          name = treat?.name ?: passName(Pass.DOUBLE_BANK),
          price = treat?.price ?: Pass.DOUBLE_BANK.price,
          isTreat = treat != null,
          onConfirm = {
            confirming = null
            if (treat != null) onBuyTreat(treat) else onBuyPass(Pass.DOUBLE_BANK, null)
          },
          onDismiss = { confirming = null },
        )
      }
      if (isEditing) {
        MenuEditor(
          treats = state.treats,
          onSave = {
            isEditing = false
            onSaveMenu(it)
          },
          onDismiss = { isEditing = false },
        )
      }
    }
  }
}

// The confirmation of a double bank day, which has no treat's place on the menu.
private const val DOUBLE_BANK = -1

@Composable
private fun ShopContent(
  state: ShopState,
  onPass: (PassOffer) -> Unit,
  onTreat: (Treat) -> Unit,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier,
  ) {
    item(key = "purse") { Purse(state) }
    item(key = "passes") { SectionTitle(stringResource(R.string.shop_passes)) }
    items(state.passes, key = { it.pass.name }) { offer ->
      PassRow(offer = offer, canPay = state.canPay(offer.pass.price), onBuy = { onPass(offer) })
    }
    item(key = "treats") {
      Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(stringResource(R.string.shop_treats), modifier = Modifier.weight(1f))
        PlugButtonTertiary(text = stringResource(R.string.shop_edit_menu), onClick = onEdit)
      }
    }
    items(state.treats, key = { "treat:${it.name}:${it.price}" }) { treat ->
      ShopItem(name = treat.name, price = treat.price, enabled = state.canPay(treat.price), onBuy = { onTreat(treat) })
    }
    if (state.bought.isNotEmpty()) {
      item(key = "bought") { SectionTitle(stringResource(R.string.shop_bought)) }
      items(state.bought.size) { index -> BoughtRow(state.bought[index], state.names, state.today) }
    }
  }
}

// The coins and the time bank, and why the shop is closed when it is.
@Composable
private fun Purse(state: ShopState) {
  val numbers = numberFormat()
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = pluralStringResource(R.plurals.boss_coins, state.coins, numbers.format(state.coins)),
      style = MaterialTheme.typography.headlineMedium,
      color = if (state.coins < 0) bossColor() else xpColor(),
    )
    Text(
      text = stringResource(R.string.shop_bank, state.bankMinutes),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!state.isOpen) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = bossColor().copy(alpha = CLOSED_ALPHA),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      ) {
        Text(
          text = if (state.coins < 0) {
            pluralStringResource(R.plurals.shop_closed_coins, -state.coins, numbers.format(-state.coins))
          } else {
            stringResource(R.string.shop_closed_bank, -state.bankMinutes)
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
  }
}

private const val CLOSED_ALPHA = 0.15f

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
  Text(text = text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.padding(top = 8.dp))
}

@Composable
private fun PassRow(offer: PassOffer, canPay: Boolean, onBuy: () -> Unit) {
  ShopItem(
    name = passName(offer.pass),
    price = offer.pass.price,
    enabled = canPay && offer.block == null,
    onBuy = onBuy,
    text = passText(offer.pass),
    note = offer.block?.let { passBlockText(it) },
  )
}

// A pass or a treat: its name, what it does and why it can't be bought, if it can't, and its price to tap.
@Composable
private fun ShopItem(
  name: String,
  price: Int,
  enabled: Boolean,
  onBuy: () -> Unit,
  text: String? = null,
  note: String? = null,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
        Text(text = name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        text?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        note?.let { Text(text = it, style = MaterialTheme.typography.labelMedium, color = bossColor()) }
      }
      PlugButtonSecondary(text = numberFormat().format(price), onClick = onBuy, enabled = enabled)
    }
  }
}

// "Today · 🛡️ Shield, Fajr · −120".
@Composable
private fun BoughtRow(purchase: Purchase, names: Map<String, String>, today: Long) {
  val day = when (purchase.day) {
    today -> stringResource(R.string.shop_today)
    today - 1 -> stringResource(R.string.shop_yesterday)
    else -> pluralStringResource(R.plurals.shop_days_ago, (today - purchase.day).toInt(), (today - purchase.day).toInt())
  }
  val what = purchase.pass?.let { pass ->
    listOfNotNull(passName(pass), purchase.target?.let { names[it] ?: it }).joinToString(", ")
  } ?: purchase.name
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    Text(
      text = "$day · $what",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    Text(text = "−${numberFormat().format(purchase.price)}", style = MaterialTheme.typography.bodyMedium, color = xpColor())
  }
}
