// SPDX-License-Identifier: GPL-3.0-or-later
// SPDX-FileCopyrightText: Copyright (c) 2026 Rakshita Chauhan <chauhanrakshita64@gmail.com>

package com.ichi2.preferences

import android.os.Bundle
import android.os.Looper
import android.text.InputFilter
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.FragmentActivity
import androidx.preference.PreferenceFragmentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ichi2.anki.R
import com.ichi2.anki.RobolectricTest
import com.ichi2.preferences.IncrementerNumberRangePreferenceCompat.Companion.ValidationResult
import com.ichi2.preferences.IncrementerNumberRangePreferenceCompat.Companion.validate
import com.ichi2.preferences.IncrementerNumberRangePreferenceCompat.IncrementerNumberRangeDialogFragmentCompat
import com.ichi2.utils.positiveButton
import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.core.IsEqual
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.ichi2.anki.common.android.R as CommonR

@RunWith(AndroidJUnit4::class)
class IncrementerNumberRangePreferenceCompatTest : RobolectricTest() {
    @Test
    fun testValidationLogic() {
        val min = 30
        val max = 99999

        assertThat(
            "A number within the min/max range should be VALID",
            validate("60", 60, min, max),
            IsEqual(ValidationResult.VALID),
        )

        assertThat(
            "An empty string should return EMPTY state",
            validate("", null, min, max),
            IsEqual(ValidationResult.EMPTY),
        )

        assertThat(
            "A number greater than the maximum should return OVERFLOW",
            validate("100000", 100000, min, max),
            IsEqual(ValidationResult.OVERFLOW),
        )

        assertThat(
            "A number less than the minimum should return UNDERFLOW",
            validate("29", 29, min, max),
            IsEqual(ValidationResult.UNDERFLOW),
        )

        assertThat(
            "A number exceeding Integer limits should return INVALID",
            validate("9999999999", null, min, max),
            IsEqual(ValidationResult.INVALID),
        )
    }

    @Test
    fun `typing after a zero replaces it and enables the positive button`() {
        withIncrementerDialog(min = 1, max = 100, initialValue = 5) { dialogFragment, dialog ->
            val editText = dialogFragment.editText
            val positiveButton = dialog.positiveButton

            // Only the LengthFilter from NumberRangePreferenceCompat is set.
            assertTrue(
                editText.filters.all { it is InputFilter.LengthFilter },
                "Unexpected InputFilters: ${editText.filters.toList()}",
            )

            editText.setText("0")
            assertEquals("0", editText.text.toString())
            assertFalse(positiveButton.isEnabled, "0 is below min=1")

            editText.append("3")
            assertEquals("3", editText.text.toString())
            assertTrue(positiveButton.isEnabled, "3 is within 1..100")

            editText.setText("00")
            assertEquals("0", editText.text.toString())
            assertFalse(positiveButton.isEnabled, "0 is below min=1")
        }
    }

    /** Hosts [IncrementerNumberRangeDialogFragmentCompat] inside a real PreferenceFragmentCompat so dialog state is bound. */
    private fun withIncrementerDialog(
        min: Int,
        max: Int,
        initialValue: Int,
        block: (IncrementerNumberRangeDialogFragmentCompat, AlertDialog) -> Unit,
    ) {
        Robolectric.buildActivity(FragmentActivity::class.java).use { controller ->
            val activity = controller.get()
            activity.setTheme(CommonR.style.Theme_AnkiDroid)
            controller.setup()

            val hostFragment = HostPreferenceFragment()
            activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, hostFragment)
                .commitNow()

            val context = hostFragment.requireContext()

            @Suppress("DEPRECATION")
            val attrs =
                Robolectric
                    .buildAttributeSet()
                    .addAttribute(R.attr.min, min.toString())
                    .addAttribute(R.attr.max, max.toString())
                    .build()
            val preference =
                IncrementerNumberRangePreferenceCompat(context, attrs).apply {
                    key = "test_incrementer_pref"
                    isPersistent = false
                    setValue(initialValue)
                }
            hostFragment.preferenceScreen.addPreference(preference)

            val dialogFragment = preference.makeDialogFragment()
            dialogFragment.arguments = Bundle().apply { putString("key", preference.key) }
            @Suppress("DEPRECATION")
            dialogFragment.setTargetFragment(hostFragment, 0)
            dialogFragment.show(hostFragment.parentFragmentManager, "androidx.preference.PreferenceFragment.DIALOG")
            shadowOf(Looper.getMainLooper()).idle()

            block(dialogFragment, dialogFragment.requireDialog() as AlertDialog)
        }
    }

    class HostPreferenceFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(
            savedInstanceState: Bundle?,
            rootKey: String?,
        ) {
            preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        }
    }
}
