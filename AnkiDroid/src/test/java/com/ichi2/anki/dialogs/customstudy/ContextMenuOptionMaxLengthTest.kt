// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.dialogs.customstudy

import android.os.Bundle
import android.os.Looper
import android.text.InputFilter
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.isVisible
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ichi2.anki.R
import com.ichi2.anki.RobolectricTest
import com.ichi2.anki.dialogs.customstudy.CustomStudyDialog.ContextMenuOption
import com.ichi2.anki.libanki.CardType
import com.ichi2.anki.libanki.Consts
import com.ichi2.anki.libanki.QueueType
import com.ichi2.anki.utils.ext.showDialogFragment
import com.ichi2.testutils.EmptyAnkiActivity
import com.ichi2.testutils.uninitializeField
import com.ichi2.utils.positiveButton
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ContextMenuOptionMaxLengthTest : RobolectricTest() {
    @Before
    override fun setUp() {
        super.setUp()
        uninitializeField<CustomStudyDialog>("deferredInitialization")
    }

    @Test
    fun `extend limit options allow 6 characters`() {
        assertEquals(6, ContextMenuOption.EXTEND_NEW.maxLength)
        assertEquals(6, ContextMenuOption.EXTEND_REV.maxLength)
    }

    @Test
    fun `'review forgotten cards' allows 2 characters`() {
        assertEquals(2, ContextMenuOption.STUDY_FORGOT.maxLength)
    }

    @Test
    fun `'review ahead', 'preview new cards' and 'study by card state or tag' allow 5 characters`() {
        assertEquals(5, ContextMenuOption.STUDY_AHEAD.maxLength)
        assertEquals(5, ContextMenuOption.STUDY_PREVIEW.maxLength)
        assertEquals(5, ContextMenuOption.STUDY_TAGS.maxLength)

        for (option in ContextMenuOption.entries) {
            val expectedDigits = max(abs(option.validRange.first), abs(option.validRange.last)).toString().length
            val expectedSign = if (option.validRange.first < 0) 1 else 0
            assertEquals(
                expectedDigits + expectedSign,
                option.maxLength,
                "maxLength mismatch for ${option.name}",
            )
        }
    }

    @Test
    fun `extend limit inputs are capped at 6 characters including the minus sign`() {
        addBasicNote()
        for (option in listOf(ContextMenuOption.EXTEND_NEW, ContextMenuOption.EXTEND_REV)) {
            withSubDialog(option) {
                val editText = binding.detailsEditText2
                assertLengthFilter(editText.filters, 6)

                onSubscreenEditText().perform(replaceText("1234567"))
                assertThat("${option.name} positive cap", editText.text.toString(), equalTo("123456"))

                editText.append("8")
                assertThat("${option.name} append after cap", editText.text.toString(), equalTo("123456"))

                onSubscreenEditText().perform(replaceText("-1234567"))
                assertThat("${option.name} negative cap", editText.text.toString(), equalTo("-12345"))

                editText.append("6")
                assertThat("${option.name} append after negative cap", editText.text.toString(), equalTo("-12345"))
            }
        }
    }

    @Test
    fun `'review forgotten cards' input is capped at 2 digits`() {
        addBasicNote()
        withSubDialog(ContextMenuOption.STUDY_FORGOT) { dialog ->
            val editText = binding.detailsEditText2
            assertLengthFilter(editText.filters, 2)

            onSubscreenEditText().perform(replaceText("123"))
            assertThat(editText.text.toString(), equalTo("12"))

            editText.append("4")
            assertThat(editText.text.toString(), equalTo("12"))

            onSubscreenEditText().perform(replaceText("31"))
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(editText.text.toString(), equalTo("31"))
            assertFalse(dialog.positiveButton.isEnabled, "31 is outside 1..30")
            assertNotNull(binding.detailsEditText2Layout.error)
        }
    }

    @Test
    fun `'study by card state or tag' input is capped at 5 digits`() {
        addBasicNote()
        withSubDialog(ContextMenuOption.STUDY_TAGS) { dialog ->
            val editText = binding.detailsEditText2
            assertLengthFilter(editText.filters, 5)

            onSubscreenEditText().perform(replaceText("123456"))
            assertThat(editText.text.toString(), equalTo("12345"))

            editText.append("7")
            assertThat(editText.text.toString(), equalTo("12345"))

            onSubscreenEditText().perform(replaceText("99999"))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(dialog.positiveButton.isEnabled)
        }
    }

    @Test
    fun `'review ahead' and 'preview new cards' inputs are capped at 5 digits and strip a leading zero`() {
        addBasicNote()
        for (option in listOf(ContextMenuOption.STUDY_AHEAD, ContextMenuOption.STUDY_PREVIEW)) {
            withSubDialog(option) {
                val editText = binding.detailsEditText2
                assertLengthFilter(editText.filters, 5)

                onSubscreenEditText().perform(replaceText("123456"))
                assertThat("${option.name} 5-digit cap", editText.text.toString(), equalTo("12345"))

                onSubscreenEditText().perform(replaceText("0"))
                editText.append("5")
                assertThat("${option.name} leading zero stripped", editText.text.toString(), equalTo("5"))
            }
        }
    }

    @Test
    @Config(qualifiers = "en")
    fun `'review ahead' strips a leading zero, updates the suffix and validates`() {
        // Card due tomorrow matches 'review ahead by 5 days'
        addBasicNote().firstCard().update {
            queue = QueueType.Rev
            type = CardType.Rev
            due = col.sched.today + 1
        }
        withSubDialog(ContextMenuOption.STUDY_AHEAD) { dialog ->
            val editText = binding.detailsEditText2
            assertLengthFilter(editText.filters, 5)
            assertEquals(1, editText.filters.size, "only the LengthFilter is set")

            onSubscreenEditText().perform(replaceText("0"))
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(dialog.positiveButton.isEnabled)

            editText.append("5")
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("5", editText.text.toString())
            assertEquals("days", binding.detailsEditText2Layout.suffixText.toString())
            assertTrue(dialog.positiveButton.isEnabled)

            onSubscreenEditText().perform(replaceText("123456"))
            assertEquals("12345", editText.text.toString())
        }
    }

    @Test
    @Config(qualifiers = "en")
    fun `'preview new cards' strips a leading zero and validates`() {
        addBasicNote()
        withSubDialog(ContextMenuOption.STUDY_PREVIEW) { dialog ->
            val editText = binding.detailsEditText2
            assertLengthFilter(editText.filters, 5)
            assertEquals(1, editText.filters.size, "only the LengthFilter is set")

            onSubscreenEditText().perform(replaceText("0"))
            editText.append("7")
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals("7", editText.text.toString())
            assertEquals("days", binding.detailsEditText2Layout.suffixText.toString())
            assertTrue(dialog.positiveButton.isEnabled)
        }
    }

    @Test
    fun `extend limits and other options strip leading zeros`() {
        addBasicNote()
        withSubDialog(ContextMenuOption.EXTEND_NEW) {
            val editText = binding.detailsEditText2

            onSubscreenEditText().perform(replaceText("012"))
            assertEquals("12", editText.text.toString())

            onSubscreenEditText().perform(replaceText("-012"))
            assertEquals("-12", editText.text.toString())

            onSubscreenEditText().perform(replaceText("00"))
            assertEquals("0", editText.text.toString())
        }

        // Verify the remaining CustomStudyDialog options also strip leading zeros.
        withSubDialog(ContextMenuOption.EXTEND_REV) {
            onSubscreenEditText().perform(replaceText("-012"))
            assertEquals("-12", binding.detailsEditText2.text.toString())
        }
        withSubDialog(ContextMenuOption.STUDY_FORGOT) {
            onSubscreenEditText().perform(replaceText("05"))
            assertEquals("5", binding.detailsEditText2.text.toString())
        }
        withSubDialog(ContextMenuOption.STUDY_TAGS) {
            onSubscreenEditText().perform(replaceText("05"))
            assertEquals("5", binding.detailsEditText2.text.toString())
        }
    }

    @Test
    fun `extend limits accepts -99999`() {
        addBasicNote()
        withSubDialog(ContextMenuOption.EXTEND_NEW) { dialog ->
            onSubscreenEditText().perform(replaceText("-99999"))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(dialog.positiveButton.isEnabled, "-99999 is inside -99999..99999")
            assertNull(binding.detailsEditText2Layout.error)

            onSubscreenEditText().perform(replaceText("100000"))
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(dialog.positiveButton.isEnabled, "100000 is outside -99999..99999")
            assertNotNull(binding.detailsEditText2Layout.error)

            onSubscreenEditText().perform(replaceText("99999"))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(dialog.positiveButton.isEnabled, "99999 is inside -99999..99999")
            assertNull(binding.detailsEditText2Layout.error)
        }
    }

    private fun assertLengthFilter(
        filters: Array<InputFilter>,
        expectedMax: Int,
    ) {
        val lengthFilters = filters.filterIsInstance<InputFilter.LengthFilter>()
        assertEquals(1, lengthFilters.size, "Expected exactly one LengthFilter")
        assertEquals(expectedMax, lengthFilters.single().max)
    }

    private fun withSubDialog(
        option: ContextMenuOption,
        block: CustomStudyDialog.(AlertDialog) -> Unit,
    ) {
        withCustomStudyFragment(argumentsDisplayingMainScreen()) { }
        val args =
            requireNotNull(
                CustomStudyDialog
                    .createSubDialog(
                        deckId = Consts.DEFAULT_DECK_ID,
                        contextMenuAttribute = option,
                    ).arguments,
            )
        withCustomStudyFragment(args) { fragment ->
            shadowOf(Looper.getMainLooper()).idle()
            fragment.block(fragment.dialog as AlertDialog)
        }
    }

    private inline fun withCustomStudyFragment(
        args: Bundle,
        block: (CustomStudyDialog) -> Unit,
    ) {
        val fragment = CustomStudyDialog().apply { arguments = args }
        Robolectric.buildActivity(EmptyAnkiActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.setContentView(CoordinatorLayout(activity).apply { id = R.id.root_layout })
            activity.showDialogFragment(fragment)
            val start = System.nanoTime()
            while (fragment.dialog?.findViewById<View>(R.id.progress_bar)?.isVisible == true) {
                check(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(10)) { "Custom Study did not finish loading" }
                Thread.yield()
                shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS)
            }
            shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS)
            block(fragment)
        }
    }

    private fun argumentsDisplayingMainScreen() =
        requireNotNull(
            CustomStudyDialog
                .createInstance(
                    deckId = Consts.DEFAULT_DECK_ID,
                ).arguments,
        )

    private fun onSubscreenEditText() =
        onView(withId(R.id.details_edit_text_2))
            .inRoot(isDialog())
}
