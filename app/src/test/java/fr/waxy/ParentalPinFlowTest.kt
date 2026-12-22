package fr.waxy

import fr.waxy.presentation.PinEntryState
import fr.waxy.presentation.PinEntryStep
import fr.waxy.presentation.PinSubmission
import fr.waxy.presentation.pinMatches
import org.junit.Assert.*
import org.junit.Test

class ParentalPinFlowTest {
    @Test fun digitAppendsAndNinthAfterEightDigitLimitIsIgnored() {
        val state = "12345678".fold(PinEntryState(setup = false)) { acc, digit -> acc.digit(digit) }
        assertEquals("12345678", state.entered)
        assertEquals(state, state.digit('9'))
    }

    @Test fun eraseRemovesOnlyLastDigitAndEmptyStaysEmpty() {
        assertEquals("123", PinEntryState(false, entered = "1234").erase().entered)
        assertEquals("", PinEntryState(false).erase().entered)
    }

    @Test fun invalidDigitIsIgnored() {
        val state = PinEntryState(false)
        assertEquals(state, state.digit('x'))
    }

    @Test fun submitRejectsIncompletePin() {
        assertEquals(PinSubmission.InvalidLength, PinEntryState(false, entered = "123").submit())
    }

    @Test fun createMovesToConfirmationAndClearsEntry() {
        val result = PinEntryState(true, entered = "1234").submit()
        assertTrue(result is PinSubmission.Confirm)
        val next = (result as PinSubmission.Confirm).next
        assertEquals(PinEntryStep.CONFIRM, next.step)
        assertEquals("1234", next.firstPin)
        assertEquals("", next.entered)
    }

    @Test fun confirmationMismatchIsRejectedAndCleared() {
        val state = PinEntryState(true, PinEntryStep.CONFIRM, "1235", "1234")
        val result = state.submit()
        assertTrue(result is PinSubmission.Mismatch)
        assertEquals("", (result as PinSubmission.Mismatch).next.entered)
        assertEquals(PinEntryStep.CONFIRM, result.next.step)
    }

    @Test fun matchingConfirmationReturnsPinForSaving() {
        assertEquals(PinSubmission.Accepted("1234"), PinEntryState(true, PinEntryStep.CONFIRM, "1234", "1234").submit())
    }

    @Test fun verifyAcceptsCompletePinAndUsesSavedPinComparison() {
        val result = PinEntryState(false, entered = "1234").submit()
        assertEquals(PinSubmission.Accepted("1234"), result)
        assertTrue(pinMatches("1234", "1234"))
        assertFalse(pinMatches("1235", "1234"))
    }

    @Test fun failedSavedPinComparisonDoesNotMatch() {
        assertFalse(pinMatches("123", "123"))
        assertFalse(pinMatches("123456789", "123456789"))
    }

    @Test fun backDismissesAndStateCannotReopenItself() {
        val closed = PinEntryState(false, entered = "12").dismiss()
        assertFalse(closed.open)
        assertEquals(closed, closed.digit('3'))
        assertEquals(PinSubmission.InvalidLength, closed.submit())
    }
}
