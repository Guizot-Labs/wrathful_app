package com.rinaldi.wrathful.core.designsystem

import com.rinaldi.wrathful.core.designsystem.component.GroupingTransformation
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupingTransformationTest {

    @Test fun groupDigits() {
        assertEquals("", GroupingTransformation.groupDigits("", '.'))
        assertEquals("999", GroupingTransformation.groupDigits("999", '.'))
        assertEquals("1.000", GroupingTransformation.groupDigits("1000", '.'))
        assertEquals("125,000", GroupingTransformation.groupDigits("125000", ','))
        assertEquals("1.250.000", GroupingTransformation.groupDigits("1250000", '.'))
    }

    @Test fun cursorMapsPastSeparators() {
        // "1250000" → "1.250.000"
        val len = 7
        assertEquals(0, GroupingTransformation.groupedOffset(len, 0))
        assertEquals(2, GroupingTransformation.groupedOffset(len, 1)) // setelah "1."
        assertEquals(4, GroupingTransformation.groupedOffset(len, 3)) // "1.25|"
        assertEquals(6, GroupingTransformation.groupedOffset(len, 4)) // "1.250.|"
        assertEquals(9, GroupingTransformation.groupedOffset(len, 7)) // akhir teks
    }

    @Test fun cursorAtEndOfShortTextHasNoSeparator() {
        assertEquals(3, GroupingTransformation.groupedOffset(3, 3))
        assertEquals(5, GroupingTransformation.groupedOffset(4, 4)) // "1.000|"
    }
}
