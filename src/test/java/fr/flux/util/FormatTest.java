package fr.flux.util;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormatTest {

    @Test
    void octetsSansUniteEnDessousDeMilleVingtQuatre() {
        assertEquals("512 o", Format.octets(512));
    }

    @Test
    void octetsAvecUnite() {
        Locale.setDefault(Locale.FRANCE);
        assertEquals("1,5 Mo", Format.octets(1_572_864));
        assertEquals("2,0 Go", Format.octets(2L * 1024 * 1024 * 1024));
    }

    @Test
    void dureeLisible() {
        assertEquals("", Format.duree(-1));
        assertEquals("45 s", Format.duree(45));
        assertEquals("12 min", Format.duree(12 * 60 + 30));
        assertEquals("2 h 05", Format.duree(2 * 3600 + 5 * 60));
        assertEquals("3 j 4 h", Format.duree(3 * 86400 + 4 * 3600));
    }
}
