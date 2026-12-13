package app.primer.notification

/**
 * Sinyal bangun yang bisa memicu evaluasi pengingat.
 *
 * - [SCREEN_ON] / [USER_PRESENT] berasal dari dynamic receiver saat app process tersedia.
 * - [PROCESS_START] adalah rekonsiliasi berbasis Usage Events ketika proses baru hidup,
 *   untuk menangkap sinyal interaktif yang terlewat saat proses mati.
 */
enum class WakeSignal {
    SCREEN_ON,
    USER_PRESENT,
    PROCESS_START,
}

/**
 * Aturan murni (tanpa dependensi Android) untuk memutuskan apakah sebuah sinyal bangun
 * boleh memicu evaluasi pengingat. Logika pengiriman sebenarnya tetap diatur Rust
 * (wake window, status routine, dedup, snooze) sehingga keputusan ini hanya gerbang awal.
 */
object SmartWakePolicy {
    fun shouldEvaluate(
        smartWakeEnabled: Boolean,
        remindersEnabled: Boolean,
        signal: WakeSignal,
        hasUsageAccess: Boolean,
        recentlyInteractive: Boolean,
    ): Boolean {
        if (!smartWakeEnabled || !remindersEnabled) return false
        return when (signal) {
            // Sinyal langsung dari OS selama app process hidup.
            WakeSignal.SCREEN_ON -> true
            WakeSignal.USER_PRESENT -> true
            // Rekonsiliasi hanya mungkin (dan hanya bermakna) jika Usage Access diberikan
            // dan memang ada interaksi pengguna baru-baru ini.
            WakeSignal.PROCESS_START -> hasUsageAccess && recentlyInteractive
        }
    }
}
