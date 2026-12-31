package io.github.rj_4.spendcairn.ui.profile

import androidx.lifecycle.SavedStateHandle
import io.github.rj_4.spendcairn.data.Account
import io.github.rj_4.spendcairn.data.ApiFailure
import io.github.rj_4.spendcairn.data.ApiResult
import io.github.rj_4.spendcairn.data.FakeProfileRepository
import io.github.rj_4.spendcairn.data.Notice
import io.github.rj_4.spendcairn.ui.expenseform.SaveProblem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tests the logic of Profile, of its display name and of its privacy notice. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val profiles = FakeProfileRepository()
    private val saved = SavedStateHandle()

    /** Runs the ViewModel's coroutines on test time. Throws no exceptions. */
    @Before
    fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    /** Restores the main dispatcher. Throws no exceptions. */
    @After
    fun resetMain() = Dispatchers.resetMain()

    /**
     * Creates the ViewModel, as opening Profile does, and lets it finish.
     *
     * Throws no exceptions.
     *
     * @return the ViewModel.
     */
    private fun TestScope.open(): ProfileViewModel {
        val viewModel = ProfileViewModel(profiles, saved)
        advanceUntilIdle()
        return viewModel
    }

    /**
     * Opens the name, types one and saves it.
     *
     * Throws no exceptions.
     *
     * @param name what is typed.
     * @return the ViewModel.
     */
    private fun TestScope.save(name: String): ProfileViewModel {
        val viewModel = open()
        viewModel.editName("Asha")
        viewModel.type(name)
        viewModel.saveName()
        advanceUntilIdle()
        return viewModel
    }

    /**
     * Profile asks for the masked email address when it opens.
     *
     * @throws AssertionError if it is not shown.
     */
    @Test
    fun `PROF-1 the masked email address is asked for when Profile opens`() = runTest {
        val viewModel = ProfileViewModel(profiles, saved)
        assertEquals(ProfileState(loading = true), viewModel.state)

        advanceUntilIdle()

        assertEquals(ProfileState(email = "as***@example.com", expenseCount = 3), viewModel.state)
    }

    /**
     * A profile that could not be loaded says why and is asked for again.
     *
     * @throws AssertionError if it is not.
     */
    @Test
    fun `APP-3 a profile that could not be loaded is asked for again`() = runTest {
        val answer = profiles.onProfile
        profiles.onProfile = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = open()
        assertEquals(ProfileState(loadFailure = ApiFailure.NoConnection), viewModel.state)

        profiles.onProfile = answer
        viewModel.load()
        // A second tap while it is asked for does nothing.
        viewModel.load()
        advanceUntilIdle()

        assertEquals(ProfileState(email = "as***@example.com", expenseCount = 3), viewModel.state)
        assertEquals(2, profiles.asked)
    }

    /**
     * Names of 1 and of 50 characters are sent, without the spaces around them.
     *
     * @throws AssertionError if one is not sent as it should be.
     */
    @Test
    fun `PROF-1 a name of 1 to 50 characters is saved without the spaces around it`() = runTest {
        val longest = "a".repeat(50)
        // 50 characters of two UTF-16 units each.
        val symbols = String(Character.toChars(0x1FAA8)).repeat(50)

        listOf("A", longest, symbols).forEach {
            val viewModel = save("  $it ")

            assertNull(viewModel.state.edit)
        }

        assertEquals(listOf("A", longest, symbols), profiles.renames)
        assertNull(saved.get<String>(NAME_KEY))
    }

    /**
     * A name of no or of 51 characters is not sent.
     *
     * @throws AssertionError if it is sent or no reason is given.
     */
    @Test
    fun `PROF-1 a name of 0 or 51 characters is not sent`() = runTest {
        val cases = listOf(
            "" to NameProblem.Missing,
            "   " to NameProblem.Missing,
            "a".repeat(51) to NameProblem.TooLong,
        )

        cases.forEach { (name, problem) ->
            val viewModel = save(name)

            assertEquals(NameEdit(name, problem = problem), viewModel.state.edit)
        }
        assertEquals(emptyList<String>(), profiles.renames)
    }

    /**
     * While the name is sent, it cannot be typed, sent again or left.
     *
     * @throws AssertionError if one of them works.
     */
    @Test
    fun `PROF-1 nothing changes while the name is sent`() = runTest {
        val answer = CompletableDeferred<Unit>()
        profiles.onRename = { name ->
            answer.await()
            ApiResult.Success(Account(name, email = "as***@example.com"))
        }
        val viewModel = save("Asha Rao")

        viewModel.type("Other")
        viewModel.saveName()
        viewModel.closeName()

        assertEquals(NameEdit("Asha Rao", saving = true), viewModel.state.edit)
        assertEquals(listOf("Asha Rao"), profiles.renames)
        answer.complete(Unit)
        advanceUntilIdle()
        assertNull(viewModel.state.edit)
    }

    /**
     * The server's words are kept for a refused name, and typing removes them.
     *
     * @throws AssertionError if they are not shown.
     */
    @Test
    fun `PROF-1 a refused name shows the server's words until it is typed again`() = runTest {
        profiles.onRename = { ApiResult.Failure(ApiFailure.InvalidName("Made-up reason.")) }
        val viewModel = save("Asha Rao")
        assertEquals(
            NameEdit("Asha Rao", problem = NameProblem.Refused("Made-up reason.")),
            viewModel.state.edit,
        )

        viewModel.type("Asha R")

        assertEquals(NameEdit("Asha R"), viewModel.state.edit)
    }

    /**
     * A name that was not saved says why, keeps the typed text and can be sent again.
     *
     * @throws AssertionError if the reason is wrong or the text is lost.
     */
    @Test
    fun `APP-3 a name that was not saved says why and stays`() = runTest {
        val cases = listOf(
            ApiFailure.NoConnection to SaveProblem.NO_CONNECTION,
            ApiFailure.RateLimited(5) to SaveProblem.TOO_MANY_TRIES,
            ApiFailure.Other(null) to SaveProblem.OTHER,
        )

        cases.forEach { (failure, problem) ->
            profiles.onRename = { ApiResult.Failure(failure) }

            val viewModel = save("Asha Rao")

            assertEquals(
                NameEdit("Asha Rao", problem = NameProblem.NotSaved(problem)),
                viewModel.state.edit,
            )
            assertEquals("Asha Rao", saved.get<String>(NAME_KEY))
        }
    }

    /**
     * After a save that the server may have done, leaving the name asks for the profile again,
     * which passes on the name that the server has.
     *
     * @throws AssertionError if nothing is asked or the new name is not passed on.
     */
    @Test
    fun `PROF-1 a save with an unknown outcome loads the profile again`() = runTest {
        val cases = listOf(ApiFailure.NoConnection, ApiFailure.Other("INTERNAL_SERVER_ERROR"))

        cases.forEach { failure ->
            profiles.onProfile = { ApiResult.Success(Account("Asha", email = "as***@example.com")) }
            profiles.onRename = { ApiResult.Failure(failure) }
            val viewModel = save("Asha Rao")
            val before = profiles.asked
            profiles.onProfile = {
                ApiResult.Success(Account("Asha Rao", email = "as***@example.com"))
            }
            val names = mutableListOf<String>()
            val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                profiles.names.collect { names += it }
            }

            viewModel.closeName()
            advanceUntilIdle()

            assertEquals(before + 1, profiles.asked)
            assertEquals(listOf("Asha Rao"), names)
            collecting.cancel()
        }
    }

    /**
     * A refused name and a name that was one too many are not stored, so nothing is asked again.
     *
     * @throws AssertionError if the profile is asked for again.
     */
    @Test
    fun `PROF-1 a save that was surely not done loads nothing again`() = runTest {
        val cases = listOf(ApiFailure.InvalidName("Made-up reason."), ApiFailure.RateLimited(5))

        cases.forEach { failure ->
            profiles.onRename = { ApiResult.Failure(failure) }
            val viewModel = save("Asha Rao")
            val before = profiles.asked

            viewModel.closeName()
            advanceUntilIdle()

            assertEquals(before, profiles.asked)
        }
    }

    /**
     * An answer about the profile that is still on its way cannot bring the old name back: it is
     * given up when the name is saved. After a save that failed, the profile is asked for again.
     *
     * @throws AssertionError if the old answer arrives or nothing is asked again.
     */
    @Test
    fun `PROF-1 a load that is under way is given up for a save`() = runTest {
        val never = CompletableDeferred<ApiResult<Account>>()
        profiles.onProfile = { never.await() }
        profiles.onRename = { ApiResult.Failure(ApiFailure.NoConnection) }
        val viewModel = save("Asha Rao")

        viewModel.closeName()
        advanceUntilIdle()

        assertEquals(ProfileState(loading = true), viewModel.state)
        assertEquals(2, profiles.asked)
    }

    /**
     * The typed name is there again after Android ended the process, and leaving the screen
     * forgets it.
     *
     * @throws AssertionError if it is lost too early or kept too long.
     */
    @Test
    fun `APP-3 the typed name is kept until its screen is left`() = runTest {
        val viewModel = open()
        // Nothing to type into yet.
        viewModel.type("x")
        viewModel.saveName()
        viewModel.editName("Asha")
        viewModel.type("Asha R")

        val again = open()
        assertEquals(NameEdit("Asha R"), again.state.edit)
        again.closeName()

        assertNull(again.state.edit)
        assertNull(saved.get<String>(NAME_KEY))
        assertEquals(emptyList<String>(), profiles.renames)
    }

    /**
     * The privacy notice is asked for each time it is opened.
     *
     * @throws AssertionError if it is not shown or not closed.
     */
    @Test
    fun `PROF-2 the privacy notice is loaded when it is opened`() = runTest {
        val viewModel = open()

        viewModel.openNotice()
        assertEquals(NoticeView.Loading, viewModel.state.notice)
        advanceUntilIdle()

        assertEquals(
            NoticeView.Shown(Notice(1, "Privacy notice", listOf("Made-up text."))),
            viewModel.state.notice,
        )
        viewModel.closeNotice()
        assertNull(viewModel.state.notice)
    }

    /**
     * A notice that did not arrive, or that has no title or no text, says so.
     *
     * @throws AssertionError if it is shown.
     */
    @Test
    fun `PROF-2 a notice that could not be loaded or is empty is not shown`() = runTest {
        val viewModel = open()
        val cases = listOf(
            ApiResult.Failure(ApiFailure.NoConnection) to ApiFailure.NoConnection,
            ApiResult.Success(Notice(1, " ", listOf("Text."))) to ApiFailure.Other(null),
            ApiResult.Success(Notice(1, "Title", listOf(" "))) to ApiFailure.Other(null),
        )

        cases.forEach { (answer, failure) ->
            profiles.onNotice = { answer }
            viewModel.openNotice()
            advanceUntilIdle()

            assertEquals(NoticeView.Failed(failure), viewModel.state.notice)
        }
    }

    /**
     * An answer that arrives after the notice was closed does not open it again.
     *
     * @throws AssertionError if it does.
     */
    @Test
    fun `PROF-2 a closed notice stays closed`() = runTest {
        val viewModel = open()
        val answer = CompletableDeferred<ApiResult<Notice>>()
        profiles.onNotice = { answer.await() }
        viewModel.openNotice()
        advanceUntilIdle()

        viewModel.closeNotice()
        answer.complete(ApiResult.Failure(ApiFailure.NoConnection))
        advanceUntilIdle()

        assertNull(viewModel.state.notice)
    }

    /**
     * Opening the screen that deletes the account asks for the number of expenses again, so that
     * it is the current one, and shows none until the answer.
     *
     * @throws AssertionError if the old number is shown.
     */
    @Test
    fun `PROF-3 the number of expenses is asked for again when the screen opens`() = runTest {
        val viewModel = open()
        profiles.onProfile = { ApiResult.Success(Account("Asha", expenseCount = 4)) }

        viewModel.openDelete()
        assertEquals("", viewModel.state.delete)
        assertNull(viewModel.state.expenseCount)
        advanceUntilIdle()

        assertEquals(4, viewModel.state.expenseCount)
        assertEquals(2, profiles.asked)
    }

    /**
     * A number that was asked for before the screen opened does not arrive on it.
     *
     * @throws AssertionError if the older answer wins.
     */
    @Test
    fun `PROF-3 an older answer does not replace the current number`() = runTest {
        val old = CompletableDeferred<ApiResult<Account>>()
        profiles.onProfile = { old.await() }
        val viewModel = open()
        profiles.onProfile = { ApiResult.Success(Account("Asha", expenseCount = 4)) }

        viewModel.openDelete()
        old.complete(ApiResult.Success(Account("Asha", expenseCount = 1)))
        advanceUntilIdle()

        assertEquals(4, viewModel.state.expenseCount)
    }

    /**
     * Only the word DELETE in capitals confirms, not a part of it or more than it. Spaces around
     * it do not matter.
     *
     * @throws AssertionError if another text confirms.
     */
    @Test
    fun `PROF-3 only the word DELETE in capitals confirms`() = runTest {
        val viewModel = open()
        viewModel.openDelete()

        listOf("", "DELET", "delete", "Delete", "DEL ETE", "DELETED", "DELETE DELETE").forEach {
            viewModel.typeDelete(it)
            assertFalse(it, viewModel.state.deleteConfirmed)
        }
        listOf("DELETE", "DELETE ", " DELETE ").forEach {
            viewModel.typeDelete(it)
            assertTrue(it, viewModel.state.deleteConfirmed)
        }
    }

    /**
     * The saved state keeps that the screen is open, never what was typed, so it does not come
     * back ready to delete after Android ended the process.
     *
     * @throws AssertionError if the word is kept, or the screen is not.
     */
    @Test
    fun `PROF-3 the typed word is not saved`() = runTest {
        open().apply {
            openDelete()
            typeDelete("DELETE")
        }

        val again = open()
        assertEquals("", again.state.delete)
        again.closeDelete()

        assertNull(again.state.delete)
        assertNull(saved.get<Boolean>(DELETE_KEY))
        again.typeDelete("DELETE")
        assertNull(again.state.delete)
    }
}
