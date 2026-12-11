package com.droidforge

import org.junit.Assert.assertEquals
import org.junit.Test

class TextEditOperationsTest {
    @Test fun countsLiteralOccurrencesWithoutRegexInterpretation() {
        assertEquals(2, TextEditOperations.countOccurrences("a.b a.b axb", "a.b"))
    }

    @Test fun replacesAllLiteralOccurrences() {
        assertEquals("<tag> <tag>", TextEditOperations.replaceAllLiteral("<old> <old>", "old", "tag"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyFindQuery() {
        TextEditOperations.replaceAllLiteral("abc", "", "x")
    }
}
