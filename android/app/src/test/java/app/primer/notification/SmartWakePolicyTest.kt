package app.primer.notification

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartWakePolicyTest {
    private fun evaluate(
        smartWakeEnabled: Boolean = true,
        remindersEnabled: Boolean = true,
        signal: WakeSignal = WakeSignal.SCREEN_ON,
        hasUsageAccess: Boolean = false,
        recentlyInteractive: Boolean = false,
    ): Boolean = SmartWakePolicy.shouldEvaluate(
        smartWakeEnabled = smartWakeEnabled,
        remindersEnabled = remindersEnabled,
        signal = signal,
        hasUsageAccess = hasUsageAccess,
        recentlyInteractive = recentlyInteractive,
    )

    @Test
    fun disabledWhenSmartWakeIsOff() {
        assertFalse(evaluate(smartWakeEnabled = false, signal = WakeSignal.USER_PRESENT))
    }

    @Test
    fun disabledWhenRemindersAreOff() {
        assertFalse(evaluate(remindersEnabled = false, signal = WakeSignal.USER_PRESENT))
    }

    @Test
    fun screenOnTriggersWithoutUsageAccess() {
        assertTrue(evaluate(signal = WakeSignal.SCREEN_ON, hasUsageAccess = false))
    }

    @Test
    fun userPresentTriggersWithoutUsageAccess() {
        assertTrue(evaluate(signal = WakeSignal.USER_PRESENT, hasUsageAccess = false))
    }

    @Test
    fun processStartIsSkippedWithoutUsageAccess() {
        assertFalse(
            evaluate(
                signal = WakeSignal.PROCESS_START,
                hasUsageAccess = false,
                recentlyInteractive = true,
            ),
        )
    }

    @Test
    fun processStartIsSkippedWithoutRecentInteraction() {
        assertFalse(
            evaluate(
                signal = WakeSignal.PROCESS_START,
                hasUsageAccess = true,
                recentlyInteractive = false,
            ),
        )
    }

    @Test
    fun processStartTriggersWithUsageAccessAndRecentInteraction() {
        assertTrue(
            evaluate(
                signal = WakeSignal.PROCESS_START,
                hasUsageAccess = true,
                recentlyInteractive = true,
            ),
        )
    }
}
