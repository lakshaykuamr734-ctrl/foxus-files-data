package com.example

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.FocusScheduleEntity
import com.example.presentation.focus.ProceduralTreeGrowthCanvas
import com.example.presentation.planner.FocusSchedulesView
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
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun tree_growth_screenshot() {
    composeTestRule.setContent {
      MyApplicationTheme {
        ProceduralTreeGrowthCanvas(
          progress = 0.75f,
          isPaused = false,
          isNight = false,
          modifier = Modifier.size(300.dp, 300.dp)
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }

  @Test
  fun schedule_screen_screenshot() {
    val sampleSchedule = FocusScheduleEntity(
      id = 1L,
      title = "Morning Study",
      subjectTag = "Deep Study",
      startHour = 6,
      startMinute = 0,
      durationMinutes = 120,
      daysOfWeek = "Mon,Tue,Wed,Thu,Fri",
      mode = "PLACEMENT",
      isEnabled = true
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        FocusSchedulesView(
          schedules = listOf(sampleSchedule),
          canExactAlarm = true,
          hasNotifPermission = true,
          onOpenProgress = {},
          onToggleEnabled = {},
          onScheduleCardClicked = {},
          onAddSuggestedSchedule = {},
          onCreateSchedule = {},
          onFixNotifications = {},
          onFixExactAlarms = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/focus_schedules_screen.png")
  }
}
