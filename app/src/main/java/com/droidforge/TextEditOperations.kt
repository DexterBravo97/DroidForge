package com.droidforge

/** Literal, case-sensitive text operations used by the editor's Find & Replace panel. */
object TextEditOperations {
    fun countOccurrences(text: String, query: String): Int {
        if (query.isEmpty()) return 0
        var count = 0
        var from = 0
        while (true) {
            val index = text.indexOf(query, startIndex = from)
            if (index < 0) return count
            count++
            from = index + query.length
        }
    }

    fun replaceAllLiteral(text: String, query: String, replacement: String): String {
        require(query.isNotEmpty()) { "Enter text to find." }
        return text.replace(query, replacement)
    }
}
