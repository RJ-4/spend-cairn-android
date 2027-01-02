package io.github.rj_4.spendcairn.ui.collection

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests which collection and which of its screens are kept for the session. */
class CollectionStepsTest {
    private val drafts = SavedStateHandle()
    private val steps = CollectionSteps(drafts)

    /**
     * A new collection is created and shown, and a copy of the saved state, as after Android ended
     * the process, is at the same place. Throws no exceptions.
     */
    @Test
    fun createdCollectionSurvivesTheEndOfTheProcess() {
        steps.showNew()
        assertEquals("", steps.open.value)
        drafts[NAME_KEY] = "Made-up trip"

        steps.created("id-1")
        assertEquals(CollectionStep.CHOOSE, steps.step.value)
        steps.go(CollectionStep.EDIT)

        val again = CollectionSteps(
            SavedStateHandle(drafts.keys().associateWith { drafts.get<Any?>(it) }),
        )
        assertEquals("", again.open.value)
        assertEquals("id-1", again.created.value)
        assertEquals(CollectionStep.EDIT, again.step.value)
    }

    /** Closing forgets the step and everything typed. Throws no exceptions. */
    @Test
    fun closingForgetsWhatWasTyped() {
        steps.show("id-1")
        steps.go(CollectionStep.EDIT)
        drafts[NAME_KEY] = "Made-up trip"
        drafts[NEW_ID_KEY] = "id-2"

        steps.close()

        assertNull(steps.open.value)
        assertNull(steps.created.value)
        assertEquals(CollectionStep.VIEW, steps.step.value)
        assertNull(drafts.get<String>(NAME_KEY))
        assertNull(drafts.get<String>(NEW_ID_KEY))
    }

    /** A name typed on one step does not come back on the next. Throws no exceptions. */
    @Test
    fun anotherStepDropsTheTypedName() {
        steps.show("id-1")
        drafts[NAME_KEY] = "Made-up trip"

        steps.go(CollectionStep.EDIT)

        assertNull(drafts.get<String>(NAME_KEY))
    }
}
