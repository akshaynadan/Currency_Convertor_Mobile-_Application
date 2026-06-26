package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.local.HistoricalRateEntity
import com.example.ui.components.InteractiveChart
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val mockRates = listOf(
        HistoricalRateEntity("EUR", "2026-06-20", 0.9200, 1718841600000L),
        HistoricalRateEntity("EUR", "2026-06-21", 0.9300, 1718928000000L),
        HistoricalRateEntity("EUR", "2026-06-22", 0.9100, 1719014400000L),
        HistoricalRateEntity("EUR", "2026-06-23", 0.9250, 1719100800000L),
        HistoricalRateEntity("EUR", "2026-06-24", 0.9200, 1719187200000L)
    )

    composeTestRule.setContent { 
        MyApplicationTheme { 
            InteractiveChart(
                historicalRates = mockRates,
                baseCode = "USD",
                targetCode = "EUR"
            ) 
        } 
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
