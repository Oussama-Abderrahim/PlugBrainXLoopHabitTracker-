package app.plugbrain.android.ui.shop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.habits.boss.Treat
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonTertiary
import app.plugbrain.android.ui.designsystem.components.textfield.PlugTextField
import java.time.format.DateTimeFormatter

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun passName(pass: Pass): String = stringResource(
  when (pass) {
    Pass.SHIELD -> R.string.pass_shield
    Pass.SKIP -> R.string.pass_skip
    Pass.FREE_NIGHT -> R.string.pass_free_night
    Pass.DOUBLE_BANK -> R.string.pass_double_bank
  },
)

@Composable
internal fun passText(pass: Pass): String = when (pass) {
  Pass.SHIELD -> stringResource(R.string.pass_shield_text)
  Pass.SKIP -> stringResource(R.string.pass_skip_text)
  Pass.FREE_NIGHT -> stringResource(R.string.pass_free_night_text, Stakes.FREE_NIGHT_FROM.format(TIME), Stakes.FREE_NIGHT_UNTIL.format(TIME))
  Pass.DOUBLE_BANK -> stringResource(R.string.pass_double_bank_text)
}

@Composable
internal fun passBlockText(block: PassBlock): String = when (block) {
  PassBlock.ALL_SHIELDED -> stringResource(R.string.pass_block_all_shielded)
  PassBlock.NOTHING_TO_SKIP -> stringResource(R.string.pass_block_nothing_to_skip)
  PassBlock.FREE_NIGHT_TAKEN -> stringResource(R.string.pass_block_free_night_taken)
  PassBlock.TOO_LATE -> stringResource(R.string.pass_block_too_late, Shop.FREE_NIGHT_LAST_CALL.format(TIME))
  PassBlock.NO_APPS -> stringResource(R.string.pass_block_no_apps)
  PassBlock.DOUBLE_BANK_TAKEN -> stringResource(R.string.pass_block_double_bank_taken)
}

/** The habit or app a pass goes to, picked from [offer]'s choices: a tap buys it. */
@Composable
internal fun PassChoiceDialog(offer: PassOffer, onPick: (String) -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(
          when (offer.pass) {
            Pass.SHIELD -> R.string.shop_pick_shield
            Pass.SKIP -> R.string.shop_pick_skip
            else -> R.string.shop_pick_free_night
          },
          numberFormat().format(offer.pass.price),
        ),
      )
    },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
        itemsIndexed(offer.choices, key = { _, choice -> choice.id }) { _, choice ->
          TextButton(onClick = { onPick(choice.id) }, modifier = Modifier.fillMaxWidth()) {
            Text(
              text = if (offer.pass == Pass.SHIELD && choice.shields > 0) {
                pluralStringResource(R.plurals.shop_shields_held, choice.shields, choice.name, choice.shields)
              } else {
                choice.name
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.shop_cancel)) } },
  )
}

/** "Buy ☕ Coffee out for 80 coins?", on honor for a treat. */
@Composable
internal fun ConfirmDialog(name: String, price: Int, isTreat: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val coins = pluralStringResource(R.plurals.boss_coins, price, numberFormat().format(price))
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.shop_confirm_title, name, coins)) },
    text = { Text(stringResource(if (isTreat) R.string.shop_confirm_treat else R.string.shop_confirm_pass)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.shop_buy)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.shop_cancel)) } },
  )
}

/** The treats on the menu, each a name and a price, to change, remove or add to. */
@Composable
internal fun MenuEditor(treats: List<Treat>, onSave: (List<Treat>) -> Unit, onDismiss: () -> Unit) {
  val rows = remember { treats.map { it.name to it.price.toString() }.toMutableStateList() }
  val valid = rows.mapNotNull { (name, price) -> price.toIntOrNull()?.takeIf { it > 0 && name.isNotBlank() }?.let { Treat(name.trim(), it) } }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.shop_menu_title)) },
    text = {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.heightIn(max = 420.dp)) {
        itemsIndexed(rows) { index, (name, price) ->
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlugTextField(
              value = name,
              onValueChange = { rows[index] = it to price },
              label = stringResource(R.string.shop_menu_name),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
              PlugTextField(
                value = price,
                onValueChange = { text -> rows[index] = name to text.filter(Char::isDigit).take(PRICE_DIGITS) },
                label = stringResource(R.string.shop_menu_price),
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { rows.removeAt(index) }) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.shop_menu_remove, name))
              }
            }
          }
        }
        item {
          Column {
            PlugButtonTertiary(text = stringResource(R.string.shop_menu_add), onClick = { rows.add("" to "") }, icon = Icons.Rounded.Add)
            Text(
              text = stringResource(R.string.shop_menu_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = { onSave(valid) }) { Text(stringResource(R.string.shop_menu_save)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.shop_cancel)) } },
  )
}

private const val PRICE_DIGITS = 5
