package app.plugbrain.android.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.designsystem.components.textfield.PlugTextField
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

class PlugTextFieldScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun plugTextFieldTests() {
        paparazzi.snapshotWithLargeFont {
            textFieldTest()
        }
    }

    @Test
    fun plugTextFieldDarkModeTests() {
        paparazzi.snapshot {
            textFieldTest(darkTheme = true)
        }
    }
}

@Composable
private fun textFieldTest(darkTheme: Boolean = false) {
    PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
        Column(
            modifier =
                Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            PlugTextField(value = "", onValueChange = {}, label = "Name", placeholder = "Morning adhkar")
            PlugTextField(
                value = "سبحان الله وبحمده، سبحان الله العظيم",
                onValueChange = {},
                label = "Phrase to repeat",
                singleLine = false,
                supportingText = "Shown on the counter at the gate",
            )
            PlugTextField(
                value = "0",
                onValueChange = {},
                label = "How many times",
                keyboardType = KeyboardType.Number,
                isError = true,
                supportingText = "A number from 1 to 10,000",
            )
        }
    }
}
