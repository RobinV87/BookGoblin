package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test

class ComicCompanionTest {
    @Test fun acceptsValidCountsAndRejectsImpossibleOrUnknownContracts() {
        assertEquals(ComicCompanionSummary(4, 80, 3, 2), ComicCompanion.decode(1,4,80,3,2))
        assertEquals(ComicCompanionSummary(0,0,0,0), ComicCompanion.decode(1,0,0,0,0))
        assertNull(ComicCompanion.decode(2,4,80,3,2))
        assertNull(ComicCompanion.decode(1,4,2,3,2))
        assertNull(ComicCompanion.decode(1,4,80,3,4))
        assertNull(ComicCompanion.decode(1,4,80,5,0))
        assertNull(ComicCompanion.decode(1,4,80,0,0))
        assertNull(ComicCompanion.decode(1,1,2_000_001,1,0))
    }
}
