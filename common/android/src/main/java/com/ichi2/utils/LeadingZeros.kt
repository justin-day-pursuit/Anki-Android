// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.utils

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * Finds the span of redundant leading zeros in [text], ignoring an optional leading `-`.
 *
 * If the number is made only of zeros (`"000"`, `"-00"`), one zero is kept so the value stays `0`.
 *
 * Shared by [stripLeadingZeros] and [stripLeadingZerosOnInput] so both agree on what is stripped.
 *
 * @return the range of indices to remove, or `null` if nothing needs removing
 */
private fun redundantLeadingZeros(text: CharSequence): IntRange? {
    val start = if (text.startsWith('-')) 1 else 0
    var end = start
    while (end < text.length && text[end] == '0') end++
    // keep a single zero when the whole number is zeros
    if (end == text.length && end > start) end--
    return if (end > start) start until end else null
}

/**
 * Removes redundant leading zeros: `"01"` -> `"1"`, `"000"` -> `"0"`, `"-012"` -> `"-12"`.
 *
 * Pure function; the editing counterpart for views is [stripLeadingZerosOnInput].
 */
fun stripLeadingZeros(text: String): String {
    val range = redundantLeadingZeros(text) ?: return text
    return text.removeRange(range)
}

/**
 * Strips redundant leading zeros from this [EditText] as the user types.
 *
 * Only the zero span is deleted (`Editable.delete`), so the cursor and any IME composing spans are
 * adjusted by the editable itself. This replaces the old `NonLeadingZeroInputFilter`, which blocked
 * the keystroke instead (so "0" followed by "5" was rejected).
 *
 * Call this **before** registering other text listeners (`doAfterTextChanged`, ...): listeners
 * registered later then see the already-stripped text as the final value.
 *
 * The watcher is idempotent: when there is nothing to strip it makes no edit, so it cannot loop.
 */
fun EditText.stripLeadingZerosOnInput() {
    addTextChangedListener(
        object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int,
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int,
            ) = Unit

            override fun afterTextChanged(editable: Editable?) {
                val range = redundantLeadingZeros(editable ?: return) ?: return
                editable.delete(range.first, range.last + 1)
            }
        },
    )
}
