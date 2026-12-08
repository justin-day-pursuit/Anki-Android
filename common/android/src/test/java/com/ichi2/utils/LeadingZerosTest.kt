// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.utils

import android.content.Context
import android.text.InputFilter
import android.text.Spanned
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for [stripLeadingZeros] and [EditText.stripLeadingZerosOnInput].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LeadingZerosTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `stripLeadingZeros removes leading zeros from unsigned numbers`() {
        assertEquals("1", stripLeadingZeros("01"))
        assertEquals("0", stripLeadingZeros("00"))
        assertEquals("0", stripLeadingZeros("000"))
        assertEquals("0", stripLeadingZeros("0"))
        assertEquals("10", stripLeadingZeros("0010"))
        assertEquals("100", stripLeadingZeros("100"))
        assertEquals("", stripLeadingZeros(""))
        assertEquals("1", stripLeadingZeros("1"))
        assertEquals("5", stripLeadingZeros("00005"))
        assertEquals("0", stripLeadingZeros("0000"))
        assertEquals("100", stripLeadingZeros("0100"))
    }

    @Test
    fun `stripLeadingZeros keeps the minus sign of signed numbers`() {
        assertEquals("-12", stripLeadingZeros("-012"))
        assertEquals("-0", stripLeadingZeros("-00"))
        assertEquals("-0", stripLeadingZeros("-0"))
        assertEquals("-", stripLeadingZeros("-"))
        assertEquals("-5", stripLeadingZeros("-5"))
        assertEquals("-5", stripLeadingZeros("-00005"))
        assertEquals("-0", stripLeadingZeros("-000"))
        assertEquals("-100", stripLeadingZeros("-100"))
        assertEquals("-100", stripLeadingZeros("-0100"))
    }

    @Test
    fun `typing after a zero replaces the zero`() {
        val editText =
            EditText(context).apply {
                stripLeadingZerosOnInput()
            }

        editText.setText("0")
        editText.append("1")
        assertEquals("1", editText.text.toString())

        editText.setText("0")
        editText.append("0")
        assertEquals("0", editText.text.toString())

        editText.setText("000")
        editText.append("5")
        assertEquals("5", editText.text.toString())

        editText.setText("-0")
        editText.append("1")
        assertEquals("-1", editText.text.toString())

        editText.setText("-0")
        editText.append("0")
        assertEquals("-0", editText.text.toString())

        editText.setText("-")
        editText.append("0")
        editText.append("5")
        assertEquals("-5", editText.text.toString())
    }

    @Test
    fun `works alongside a LengthFilter`() {
        // LengthFilter runs before TextWatcher; verify both caps and stripping compose cleanly.
        val editText =
            EditText(context).apply {
                filters = arrayOf(InputFilter.LengthFilter(5))
                stripLeadingZerosOnInput()
            }

        editText.setText("0")
        editText.append("1234")
        assertEquals("1234", editText.text.toString())

        editText.append("5")
        assertEquals("12345", editText.text.toString())

        editText.append("6")
        assertEquals("12345", editText.text.toString())

        editText.setText("00123")
        assertEquals("123", editText.text.toString())
    }

    @Test
    fun `cursor stays at the end after stripping`() {
        val editText =
            EditText(context).apply {
                stripLeadingZerosOnInput()
            }

        editText.setText("0")
        editText.setSelection(1)
        editText.text.insert(1, "5")
        assertEquals("5", editText.text.toString())
        assertEquals(1, editText.selectionStart)
        assertEquals(1, editText.selectionEnd)

        editText.setText("0")
        editText.setSelection(1)
        editText.append("0")
        assertEquals("0", editText.text.toString())
        assertEquals(1, editText.selectionStart)
        assertEquals(1, editText.selectionEnd)

        editText.setText("-0")
        editText.setSelection(2)
        editText.text.insert(2, "5")
        assertEquals("-5", editText.text.toString())
        assertEquals(2, editText.selectionStart)
        assertEquals(2, editText.selectionEnd)
    }

    @Test
    fun `cursor stays in place when editing mid-string`() {
        val editText =
            EditText(context).apply {
                stripLeadingZerosOnInput()
            }

        // Inserting '0' at index 0 before "12" strips the inserted zero and keeps cursor at 0.
        editText.setText("12")
        editText.setSelection(0)
        editText.text.insert(0, "0")
        assertEquals("12", editText.text.toString())
        assertEquals(0, editText.selectionStart)
        assertEquals(0, editText.selectionEnd)

        // Inserting '0' at index 1 inside "12" produces "102" and advances cursor to 2.
        editText.setText("12")
        editText.setSelection(1)
        editText.text.insert(1, "0")
        assertEquals("102", editText.text.toString())
        assertEquals(2, editText.selectionStart)
        assertEquals(2, editText.selectionEnd)

        // Backspacing '1' from "102" leaves "02" -> stripped to "2" with cursor safely at 0.
        editText.text.delete(0, 1)
        assertEquals("2", editText.text.toString())
        assertTrue(editText.selectionStart in 0..editText.text.length)
        assertTrue(editText.selectionEnd in 0..editText.text.length)
        assertEquals(0, editText.selectionStart)

        // Signed mid-string: inserting '0' right after '-' in "-12" strips it and keeps cursor at 1.
        editText.setText("-12")
        editText.setSelection(1)
        editText.text.insert(1, "0")
        assertEquals("-12", editText.text.toString())
        assertEquals(1, editText.selectionStart)
        assertEquals(1, editText.selectionEnd)

        // Inserting '0' after "-1" in "-12" produces "-102" with cursor at 3.
        editText.setText("-12")
        editText.setSelection(2)
        editText.text.insert(2, "0")
        assertEquals("-102", editText.text.toString())
        assertEquals(3, editText.selectionStart)
        assertEquals(3, editText.selectionEnd)
    }

    @Test
    fun `only the zero span is deleted, keeping existing spans`() {
        // Verifies the watcher deletes only the leading-zero span rather than replacing all text,
        // which would wipe out interior spans (like IME composing spans).
        val editText =
            EditText(context).apply {
                stripLeadingZerosOnInput()
            }

        editText.setText("12")
        val interiorMarker = Any()
        editText.text.setSpan(interiorMarker, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        editText.text.insert(0, "0")
        assertEquals("12", editText.text.toString())
        assertEquals(0, editText.text.getSpanStart(interiorMarker))
        assertEquals(1, editText.text.getSpanEnd(interiorMarker))
    }

    @Test
    fun `later listeners see the stripped text and the watcher does not loop`() {
        val observedTexts = mutableListOf<String>()
        val editText =
            EditText(context).apply {
                stripLeadingZerosOnInput()
                doAfterTextChanged { editable ->
                    observedTexts.add(editable?.toString().orEmpty())
                }
            }

        editText.setText("0")
        editText.append("1")

        assertEquals("1", editText.text.toString())
        assertEquals("1", observedTexts.last())
        assertFalse(observedTexts.contains("01"), "Subsequent watcher should not see unstripped '01'")

        // No-op edits should not trigger extra mutations or infinite loops.
        val countBeforeNoOp = observedTexts.size
        editText.setText("42")
        assertEquals("42", editText.text.toString())
        assertEquals(countBeforeNoOp + 1, observedTexts.size)
        assertEquals("42", observedTexts.last())
    }
}
