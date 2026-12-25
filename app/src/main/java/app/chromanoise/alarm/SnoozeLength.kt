package app.chromanoise.alarm

/** The steps of the − / + buttons on a ringing alarm: 1–5 minutes one by one, then in fives. */
object SnoozeLength {
    const val MIN = 1
    const val MAX = 60

    fun longer(minutes: Int): Int = (if (minutes < 5) minutes + 1 else (minutes / 5 + 1) * 5).coerceIn(MIN, MAX)

    fun shorter(minutes: Int): Int = (if (minutes <= 5) minutes - 1 else (minutes - 1) / 5 * 5).coerceIn(MIN, MAX)
}
