package app.primer.data.rust

import uniffi.rust_core.FfiDomainException
import uniffi.rust_core.FfiReminderDecision
import uniffi.rust_core.FfiReminderEvaluationInput
import uniffi.rust_core.calculateDailyProgress as calculateDailyProgressFfi
import uniffi.rust_core.evaluateReminder as evaluateReminderFfi

class RustCoreGateway {
    @Throws(FfiDomainException::class)
    fun evaluateReminder(input: FfiReminderEvaluationInput): FfiReminderDecision =
        evaluateReminderFfi(input)

    fun calculateDailyProgress(completed: UInt, total: UInt): Double =
        calculateDailyProgressFfi(completed, total)
}
