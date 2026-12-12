package com.example

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.SessionState
import com.example.presentation.MainViewModel
import com.example.presentation.navigation.MainScreen
import com.example.ui.theme.LocalAppInForeground
import com.example.ui.theme.MyApplicationTheme
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

  private val mainViewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    requestHighestDisplayRefreshRate()
    runCatching { Checkout.preload(applicationContext) }
    com.example.ai.configureAppCheck(this, intent)
    com.example.notifications.MotivationalNotificationScheduler.ensureChannel(this)
    com.example.notifications.ScheduleAlarmScheduler.ensureAlarmChannel(this)
    com.example.notifications.MotivationalNotificationScheduler.schedulePeriodic(this)
    mainViewModel.handleScheduleAlarmIntent(intent)

    // Sync lock status only when focus active status or strict preference changes (avoids running on 1s timer ticks)
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        mainViewModel.uiState
            .map { state ->
              val isFocusing = state.sessionState == SessionState.ACTIVE ||
                  state.sessionState == SessionState.CALIBRATING ||
                  state.sessionState == SessionState.MOVED_WARNING ||
                  state.sessionState == SessionState.RESTORED
              Triple(isFocusing, state.strictLockEnabled, state.isStrictLockActive)
            }
            .distinctUntilChanged()
            .collect { (isFocusing, strictEnabled, lockActive) ->
              if (isFocusing && !lockActive) {
                mainViewModel.lockManager.startFocusLock(this@MainActivity, forceStrict = strictEnabled)
              } else if (!isFocusing && lockActive) {
                mainViewModel.lockManager.stopFocusLock(this@MainActivity)
              }
            }
      }
    }

    setContent {
      // Permanent OLED Pitch-Black Night Theme across all screens & dialogs
      val isDark = true
      var isInForeground by remember { mutableStateOf(true) }
      DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_START -> isInForeground = true
            Lifecycle.Event.ON_STOP -> isInForeground = false
            else -> {}
          }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
      }
      CompositionLocalProvider(LocalAppInForeground provides isInForeground) {
        MyApplicationTheme(darkTheme = isDark) {
          MainScreen(viewModel = mainViewModel)
        }
      }
    }
  }

  override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
    mainViewModel.onRazorpayPaymentResult(
      success = true,
      paymentIdOrError = razorpayPaymentId.orEmpty()
    )
  }

  override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
    mainViewModel.onRazorpayPaymentResult(
      success = false,
      paymentIdOrError = response ?: "Payment cancelled ($code)"
    )
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    mainViewModel.handleScheduleAlarmIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    mainViewModel.lockManager.refreshCapabilities()
    mainViewModel.lockManager.syncCurrentMode(this)
    mainViewModel.syncTimerOnForegroundResume()
    try {
      val animScale = Settings.Global.getFloat(
        contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
      )
      mainViewModel.setSystemReducedMotion(animScale == 0f)
    } catch (_: Exception) {}
  }

  private fun requestHighestDisplayRefreshRate() {
    try {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        val currentDisplay = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
          display
        } else {
          @Suppress("DEPRECATION")
          windowManager.defaultDisplay
        } ?: return
        val currentMode = currentDisplay.mode
        val highestRateMode = currentDisplay.supportedModes
          .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
          .maxByOrNull { it.refreshRate }
        if (highestRateMode != null && highestRateMode.modeId != currentMode.modeId) {
          val params = window.attributes
          params.preferredDisplayModeId = highestRateMode.modeId
          window.attributes = params
        }
      }
    } catch (_: Exception) {}
  }
}
