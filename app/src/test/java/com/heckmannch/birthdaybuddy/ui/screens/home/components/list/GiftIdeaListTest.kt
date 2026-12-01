package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.GiftIdea
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Tests for [GiftIdeaList] and [GiftIdeaItem] validating debouncing, focus tracking,
 * disposal flush of unsaved text, one-shot newly-added focus consumption,
 * and prevention of race conditions caused by asynchronous Room database echoes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GiftIdeaListTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun SemanticsNodeInteraction.assertEditableText(expected: String) {
        val editable = fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text ?: ""
        assertThat(editable).isEqualTo(expected)
    }

    @Test
    fun giftIdeaList_rapidTyping_debouncesCallsToOnTextChange() {
        val idea = GiftIdea(id = "idea_1", text = "")
        val textChanges = mutableListOf<String>()

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                GiftIdeaList(
                    giftIdeas = listOf(idea),
                    newlyAddedId = null,
                    onAddNewIdea = {},
                    onCheckedChange = { _, _ -> },
                    onTextChange = { _, newText -> textChanges.add(newText) },
                    onDelete = {},
                    onDone = {},
                )
            }
        }

        val textNode = composeRule.onNodeWithTag("gift_text_field")
        textNode.performTextInput("A")
        composeRule.mainClock.advanceTimeBy(100)
        textNode.performTextInput("B")
        composeRule.mainClock.advanceTimeBy(100)
        textNode.performTextInput("C")
        composeRule.mainClock.advanceTimeByFrame()

        // In-flight text field must show "ABC" immediately
        textNode.assertEditableText("ABC")

        // Before 300ms has elapsed since the last keystroke, onTextChange must not have fired yet
        assertThat(textChanges).isEmpty()

        // Advance beyond the 300ms debounce threshold
        composeRule.mainClock.advanceTimeBy(350)

        // Exactly one debounced emission with the full text "ABC"
        assertThat(textChanges).containsExactly("ABC")
    }

    @Test
    fun giftIdeaList_externalEchoDuringTyping_doesNotOverwriteLocalText() {
        var ideaState by mutableStateOf(GiftIdea(id = "idea_1", text = ""))

        composeRule.setContent {
            BirthdayBuddyTheme {
                GiftIdeaList(
                    giftIdeas = listOf(ideaState),
                    newlyAddedId = null,
                    onAddNewIdea = {},
                    onCheckedChange = { _, _ -> },
                    onTextChange = { _, _ -> },
                    onDelete = {},
                    onDone = {},
                )
            }
        }

        val textNode = composeRule.onNodeWithTag("gift_text_field")
        textNode.performTextInput("Socken")
        textNode.assertEditableText("Socken")

        // Simulate asynchronous Room flow emitting an outdated echo or intermediate write
        ideaState = ideaState.copy(text = "S")
        composeRule.waitForIdle()

        // Text in the focused text field must NOT be overwritten by the stale external state
        textNode.assertEditableText("Socken")
    }

    @Test
    fun giftIdeaList_focusLoss_immediatelyCommitsTextChange() {
        val idea = GiftIdea(id = "idea_1", text = "")
        val textChanges = mutableListOf<String>()
        var focusManager: FocusManager? = null

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            focusManager = LocalFocusManager.current
            BirthdayBuddyTheme {
                GiftIdeaList(
                    giftIdeas = listOf(idea),
                    newlyAddedId = null,
                    onAddNewIdea = {},
                    onCheckedChange = { _, _ -> },
                    onTextChange = { _, newText -> textChanges.add(newText) },
                    onDelete = {},
                    onDone = {},
                )
            }
        }

        val textNode = composeRule.onNodeWithTag("gift_text_field")
        textNode.performTextInput("Buch")
        composeRule.mainClock.advanceTimeByFrame()

        // Before 300ms debounce finishes, onTextChange has not fired
        assertThat(textChanges).isEmpty()

        // Trigger focus loss explicitly
        focusManager?.clearFocus()
        composeRule.mainClock.advanceTimeByFrame()

        // Focus loss must immediately commit the pending change without waiting for 300ms
        assertThat(textChanges).containsExactly("Buch")
    }

    @Test
    fun giftIdeaList_keyboardOnNext_immediatelyCommitsTextChangeAndCallsOnDone() {
        val idea = GiftIdea(id = "idea_1", text = "")
        val textChanges = mutableListOf<String>()
        var doneIdea: GiftIdea? = null

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                GiftIdeaList(
                    giftIdeas = listOf(idea),
                    newlyAddedId = null,
                    onAddNewIdea = {},
                    onCheckedChange = { _, _ -> },
                    onTextChange = { _, newText -> textChanges.add(newText) },
                    onDelete = {},
                    onDone = { doneIdea = it },
                )
            }
        }

        val textNode = composeRule.onNodeWithTag("gift_text_field")
        textNode.performTextInput("Kaffee")
        composeRule.mainClock.advanceTimeByFrame()

        // Trigger IME Next action before debounce timer expires
        textNode.performImeAction()
        composeRule.mainClock.advanceTimeByFrame()

        // Both onTextChange and onDone must be triggered with the updated text
        assertThat(textChanges).containsExactly("Kaffee")
        assertThat(doneIdea).isNotNull()
        assertThat(doneIdea?.text).isEqualTo("Kaffee")
    }

    @Test
    fun giftIdeaList_newlyAddedId_focusesOnceAndDoesNotRefocusAfterReopening() {
        val idea = GiftIdea(id = "idea_new", text = "")
        var newlyAddedId by mutableStateOf<String?>("idea_new")
        var showList by mutableStateOf(true)
        val focusedIds = mutableListOf<String>()

        composeRule.setContent {
            BirthdayBuddyTheme {
                if (showList) {
                    GiftIdeaList(
                        giftIdeas = listOf(idea),
                        newlyAddedId = newlyAddedId,
                        onAddNewIdea = {},
                        onCheckedChange = { _, _ -> },
                        onTextChange = { _, _ -> },
                        onDelete = {},
                        onNewlyAddedIdeaFocused = { id ->
                            focusedIds.add(id)
                            if (newlyAddedId == id) {
                                newlyAddedId = null
                            }
                        },
                        onDone = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gift_text_field").assertIsFocused()
        assertThat(focusedIds).containsExactly("idea_new")
        assertThat(newlyAddedId).isNull()

        // Close and reopen the list (simulating leaving and re-entering detail pane)
        showList = false
        composeRule.waitForIdle()
        showList = true
        composeRule.waitForIdle()

        // Reopening must not force focus again because newlyAddedId was cleared
        composeRule.onNodeWithTag("gift_text_field").assertIsNotFocused()
        assertThat(focusedIds).containsExactly("idea_new")
    }

    @Test
    fun giftIdeaList_leavingCompositionBeforeDebounceExpires_flushesPendingTextChange() {
        val idea = GiftIdea(id = "idea_1", text = "")
        var showList by mutableStateOf(true)
        val textChanges = mutableListOf<String>()

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                if (showList) {
                    GiftIdeaList(
                        giftIdeas = listOf(idea),
                        newlyAddedId = null,
                        onAddNewIdea = {},
                        onCheckedChange = { _, _ -> },
                        onTextChange = { _, newText -> textChanges.add(newText) },
                        onDelete = {},
                        onDone = {},
                    )
                }
            }
        }

        val textNode = composeRule.onNodeWithTag("gift_text_field")
        textNode.performTextInput("Konzertkarte")
        composeRule.mainClock.advanceTimeByFrame()

        // Debounce has not elapsed yet
        assertThat(textChanges).isEmpty()

        // Leave composition immediately (e.g. closing detail pane via Back)
        showList = false
        composeRule.mainClock.advanceTimeByFrame()

        // DisposableEffect must flush the unsaved text exactly once
        assertThat(textChanges).containsExactly("Konzertkarte")
    }

    @Test
    fun giftIdeaList_deletingItemBeforeDebounceExpires_doesNotFlushOnDispose() {
        val context = RuntimeEnvironment.getApplication()
        val deleteDescription = context.getString(R.string.gift_dialog_delete)
        var ideas by mutableStateOf(listOf(GiftIdea(id = "idea_1", text = "")))
        val textChanges = mutableListOf<String>()
        val deletedIds = mutableListOf<String>()

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                GiftIdeaList(
                    giftIdeas = ideas,
                    newlyAddedId = null,
                    onAddNewIdea = {},
                    onCheckedChange = { _, _ -> },
                    onTextChange = { _, newText -> textChanges.add(newText) },
                    onDelete = { idea ->
                        deletedIds.add(idea.id)
                        ideas = ideas.filterNot { it.id == idea.id }
                    },
                    onDone = {},
                )
            }
        }

        composeRule.onNodeWithTag("gift_text_field").performTextInput("Verwerfen")
        composeRule.mainClock.advanceTimeByFrame()
        assertThat(textChanges).isEmpty()

        // Delete item while unsaved debounced text is pending
        composeRule.onNodeWithContentDescription(deleteDescription).performClick()
        composeRule.mainClock.advanceTimeByFrame()

        assertThat(deletedIds).containsExactly("idea_1")
        assertThat(textChanges).isEmpty()
    }

    @Test
    fun giftIdeaList_leavingCompositionAfterDebounceSaved_doesNotDuplicateOnTextChange() {
        val idea = GiftIdea(id = "idea_1", text = "")
        var showList by mutableStateOf(true)
        val textChanges = mutableListOf<String>()

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                if (showList) {
                    GiftIdeaList(
                        giftIdeas = listOf(idea),
                        newlyAddedId = null,
                        onAddNewIdea = {},
                        onCheckedChange = { _, _ -> },
                        onTextChange = { _, newText -> textChanges.add(newText) },
                        onDelete = {},
                        onDone = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("gift_text_field").performTextInput("Tee")
        composeRule.mainClock.advanceTimeBy(350)
        assertThat(textChanges).containsExactly("Tee")

        // Leaving composition after debounce already persisted must not emit a duplicate write
        showList = false
        composeRule.mainClock.advanceTimeByFrame()

        assertThat(textChanges).containsExactly("Tee")
    }

    @Test
    fun homeState_clearNewlyAddedIdeaId_clearsOnlyMatchingIdOrAllWhenNull() {
        var homeState: com.heckmannch.birthdaybuddy.ui.screens.home.HomeState? = null
        composeRule.setContent {
            BirthdayBuddyTheme {
                homeState = com.heckmannch.birthdaybuddy.ui.screens.home.rememberHomeState()
            }
        }
        composeRule.waitForIdle()

        val state = checkNotNull(homeState)
        state.newlyAddedIdeaId = "idea_2"

        // Clearing a stale/different ID does not wipe out a newer pending ID
        state.clearNewlyAddedIdeaId("idea_1")
        assertThat(state.newlyAddedIdeaId).isEqualTo("idea_2")

        // Clearing the matching ID resets it to null
        state.clearNewlyAddedIdeaId("idea_2")
        assertThat(state.newlyAddedIdeaId).isNull()

        // Passing null clears unconditionally
        state.newlyAddedIdeaId = "idea_3"
        state.clearNewlyAddedIdeaId()
        assertThat(state.newlyAddedIdeaId).isNull()
    }
}
