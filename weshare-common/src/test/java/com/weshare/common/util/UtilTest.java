package com.weshare.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UtilTest {
    @Test
    void codesUseUnambiguousAlphabetAndAreUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String c = Ids.newAccessCode(seen::contains);
            assertEquals(Ids.CODE_LENGTH, c.length());
            assertTrue(c.chars().allMatch(ch -> Ids.CODE_ALPHABET.indexOf(ch) >= 0), c);
            assertTrue(seen.add(c));
        }
    }

    @Test
    void normalizeCode() {
        assertEquals("K3X7QPMN", Ids.normalizeCode(" k3x7-qpmn "));
    }

    @Test
    void sanitizeFileNames() {
        assertEquals("passwd", FileNames.sanitize("../../etc/passwd"));
        assertEquals("file", FileNames.sanitize(".."));
        assertEquals("a_b.txt", FileNames.sanitize("a:b.txt"));
        assertEquals("c.csv", FileNames.sanitize("C:\\x\\c.csv"));
    }

    @Test
    void formatting() {
        assertEquals("512 B", Format.size(512));
        assertEquals("1.00 MB", Format.size(1024 * 1024));
        assertEquals("245 MB", Format.size(245L * 1024 * 1024));
        assertEquals("12.4 MB/s", Format.speed(12.4 * 1024 * 1024));
        assertEquals("1m 05s", Format.duration(65));
    }
}
