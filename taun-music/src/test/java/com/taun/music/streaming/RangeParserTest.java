package com.taun.music.streaming;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The cases a player actually sends, plus the ones that must not crash.
 * Run with: mvn test
 */
class RangeParserTest {

    private static final long LENGTH = 1000;

    @Test
    void noHeaderMeansWholeFile() throws Exception {
        assertNull(RangeParser.parse(null, LENGTH));
        assertNull(RangeParser.parse("", LENGTH));
    }

    @Test
    void fromZeroToEnd() throws Exception {
        RangeParser.ByteRange range = RangeParser.parse("bytes=0-", LENGTH);
        assertEquals(0, range.start());
        assertEquals(999, range.end());
        assertEquals(1000, range.length());
    }

    @Test
    void middleOfTheFile() throws Exception {
        RangeParser.ByteRange range = RangeParser.parse("bytes=200-299", LENGTH);
        assertEquals(200, range.start());
        assertEquals(299, range.end());
        assertEquals(100, range.length());
    }

    @Test
    void endPastTheFileIsClamped() throws Exception {
        RangeParser.ByteRange range = RangeParser.parse("bytes=900-999999", LENGTH);
        assertEquals(900, range.start());
        assertEquals(999, range.end());
    }

    @Test
    void suffixRangeIsTheTail() throws Exception {
        RangeParser.ByteRange range = RangeParser.parse("bytes=-100", LENGTH);
        assertEquals(900, range.start());
        assertEquals(999, range.end());
        assertEquals(100, range.length());
    }

    @Test
    void startPastTheEndIsUnsatisfiable() {
        assertThrows(RangeParser.UnsatisfiableRangeException.class,
                () -> RangeParser.parse("bytes=1000-1200", LENGTH));
    }

    @Test
    void backwardsRangeIsUnsatisfiable() {
        assertThrows(RangeParser.UnsatisfiableRangeException.class,
                () -> RangeParser.parse("bytes=500-100", LENGTH));
    }

    @Test
    void multiRangeFallsBackToWholeFile() throws Exception {
        assertNull(RangeParser.parse("bytes=0-99,200-299", LENGTH));
    }

    @Test
    void unknownUnitFallsBackToWholeFile() throws Exception {
        assertNull(RangeParser.parse("items=0-99", LENGTH));
    }

    @Test
    void caseInsensitiveHeader() throws Exception {
        RangeParser.ByteRange range = RangeParser.parse("BYTES=0-9", LENGTH);
        assertEquals(0, range.start());
        assertEquals(9, range.end());
    }
}
