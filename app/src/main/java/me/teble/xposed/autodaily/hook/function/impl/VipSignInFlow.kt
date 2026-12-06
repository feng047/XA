package me.teble.xposed.autodaily.hook.function.impl

/** rc8 membership check-in state machine; never submits video or reading completion. */
internal object VipSignInFlow {
    enum class Outcome { SIGNED, ALREADY_SIGNED, INTERRUPTED, UNKNOWN }
    fun run(query: () -> Int, sign: () -> Int): Outcome = when (query()) {
        0 -> when (sign()) {
            0 -> Outcome.SIGNED
            1 -> Outcome.ALREADY_SIGNED
            2 -> Outcome.INTERRUPTED
            else -> Outcome.UNKNOWN
        }
        1 -> Outcome.ALREADY_SIGNED
        2 -> Outcome.INTERRUPTED
        else -> Outcome.UNKNOWN
    }
}
