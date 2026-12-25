package fr.flux.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SystemeTest {

    @Test
    void reconnaitLesSystemes() {
        assertEquals(Systeme.MAC, Systeme.detecter("Mac OS X"));
        assertEquals(Systeme.WINDOWS, Systeme.detecter("Windows 11"));
        assertEquals(Systeme.LINUX, Systeme.detecter("Linux"));
    }
}
