import uniffi.rust_core.*

fun main() {
    // Host smoke test: uses generated UniFFI Kotlin bindings + JNA + Windows DLL.
    val input = FfiReminderEvaluationInput(
        enabled = true,
        wakeWindowStartHour = 5u,
        wakeWindowStartMinute = 0u,
        wakeWindowEndHour = 9u,
        wakeWindowEndMinute = 0u,
        snoozeMinutes = 10u,
        maxFollowUps = 2u,
        followUpIntervalMinutes = 15u,
        profile = FfiNotificationProfile.PERSISTENT,
        nowHour = 6u,
        nowMinute = 30u,
        routineCompleted = false,
        initialSentToday = false,
        followUpsSent = 0u,
        minutesSinceLastReminder = null,
        snoozeActive = false,
        kind = FfiTriggerKind.INITIAL,
        triggerAlreadyEmitted = false,
    )

    val decision = evaluateReminder(input)
    check(decision == FfiReminderDecision.ALLOW_INITIAL) {
        "expected ALLOW_INITIAL but got $decision"
    }

    val bad = input.copy(nowHour = 99u)
    val err = try {
        evaluateReminder(bad)
        null
    } catch (e: FfiDomainException) {
        e
    }
    check(err != null) { "expected FfiDomainException for invalid time" }
    val msg = err.message ?: ""
    check(msg.startsWith("invalid_time:")) { "expected stable code prefix, got: $msg" }

    println("SMOKE_OK decision=$decision error=$msg")
}
