package com.rubiks.rubikscubetrainer.scanning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class ScanSessionTest {
    private static final List<String> FACES = Arrays.asList(
            "WWWWWWWWW", "RRRRRRRRR", "OOOOOOOOO",
            "YYYYYYYYY", "GGGGGGGGG", "BBBBBBBBB");

    @Test
    public void rejectsUnrecognizedAndRepeatedCentersWithoutAdvancing() {
        ScanSession scan = new ScanSession();
        assertNotNull(scan.capture(null));
        assertNotNull(scan.capture("WWWWnWWWW"));
        assertEquals(0, scan.size());
        assertNull(scan.capture(FACES.get(0)));
        assertNotNull(scan.capture("RROOWYYGG"));
        assertEquals(1, scan.size());
    }

    @Test
    public void retakesTheMostRecentFaceAndRestoresProgress() {
        ScanSession scan = new ScanSession();
        for (String face : FACES) assertNull(scan.capture(face));
        assertNotNull(scan.capture(FACES.get(0)));

        scan.back();
        assertEquals(5, scan.size());
        ScanSession restored = new ScanSession();
        for (String face : scan.snapshot()) assertNull(restored.capture(face));
        assertNull(restored.capture(FACES.get(5)));
        assertEquals(FACES, restored.snapshot());
    }
}
