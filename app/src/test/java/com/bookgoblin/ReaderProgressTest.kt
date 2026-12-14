package com.bookgoblin
import org.junit.Test
import org.junit.Assert.*
class ReaderProgressTest {
    @Test fun estimates() {
        assertEquals(158, estimatedReaderPages(0.34, 465))
        assertEquals(0, estimatedReaderPages(0.0, 465))
        assertEquals(465, estimatedReaderPages(1.0, 465))
        assertNull(estimatedReaderPages(Double.NaN, 465))
        assertNull(estimatedReaderPages(1.1, 465))
        assertNull(estimatedReaderPages(0.5, 0))
    }
}
