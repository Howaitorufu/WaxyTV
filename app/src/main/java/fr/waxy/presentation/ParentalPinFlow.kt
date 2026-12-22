package fr.waxy.presentation

enum class PinEntryStep { CREATE, CONFIRM, VERIFY }

data class PinEntryState(
    val setup: Boolean,
    val step: PinEntryStep = if (setup) PinEntryStep.CREATE else PinEntryStep.VERIFY,
    val entered: String = "",
    val firstPin: String = "",
    val open: Boolean = true,
) {
    fun digit(value: Char): PinEntryState =
        if (open && value in '0'..'9' && entered.length < MAX_PIN_LENGTH) copy(entered = entered + value) else this

    fun erase(): PinEntryState = if (open && entered.isNotEmpty()) copy(entered = entered.dropLast(1)) else this

    fun dismiss(): PinEntryState = copy(open = false)

    fun submit(): PinSubmission {
        if (!open || entered.length !in MIN_PIN_LENGTH..MAX_PIN_LENGTH) return PinSubmission.InvalidLength
        return when (step) {
            PinEntryStep.CREATE -> PinSubmission.Confirm(copy(step = PinEntryStep.CONFIRM, firstPin = entered, entered = ""))
            PinEntryStep.CONFIRM -> if (entered == firstPin) PinSubmission.Accepted(entered)
            else PinSubmission.Mismatch(copy(entered = ""))
            PinEntryStep.VERIFY -> PinSubmission.Accepted(entered)
        }
    }

    companion object {
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 8
    }
}

sealed interface PinSubmission {
    data object InvalidLength : PinSubmission
    data class Confirm(val next: PinEntryState) : PinSubmission
    data class Mismatch(val next: PinEntryState) : PinSubmission
    data class Accepted(val pin: String) : PinSubmission
}

internal fun pinMatches(candidate: String, saved: String): Boolean =
    candidate.length in PinEntryState.MIN_PIN_LENGTH..PinEntryState.MAX_PIN_LENGTH && candidate == saved
