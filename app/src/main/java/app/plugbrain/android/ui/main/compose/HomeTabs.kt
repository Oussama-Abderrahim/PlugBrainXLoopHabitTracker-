package app.plugbrain.android.ui.main.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** A bottom navigation bar over the [selected] tab's [content], which brings its own top bar. */
@Composable
fun HomeTabs(
  selected: HomeTab,
  onSelect: (HomeTab) -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Scaffold(
    modifier = modifier,
    // Each tab's own top bar takes the status bar; the navigation bar takes the bottom.
    contentWindowInsets = WindowInsets(0),
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        HomeTab.entries.forEach { tab ->
          NavigationBarItem(
            selected = tab == selected,
            onClick = { onSelect(tab) },
            icon = { Icon(imageVector = tab.icon, contentDescription = null) },
            label = { Text(text = stringResource(tab.label)) },
            // The theme sets no secondaryContainer, the default indicator, which would show Material's lavender.
            colors = NavigationBarItemDefaults.colors(
              selectedIconColor = MaterialTheme.colorScheme.primary,
              selectedTextColor = MaterialTheme.colorScheme.primary,
              indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
              unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .padding(innerPadding)
        .consumeWindowInsets(WindowInsets.navigationBars),
    ) {
      content()
    }
  }
}
