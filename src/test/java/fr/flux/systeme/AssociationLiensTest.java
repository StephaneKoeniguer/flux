package fr.flux.systeme;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AssociationLiensTest {

    @Test
    void leFichierRegistreEchappeLeChemin() {
        String reg = AssociationLiens.contenuRegistre("C:\\Users\\Moi\\AppData\\Local\\Flux\\Flux.exe");
        assertTrue(reg.startsWith("\uFEFFWindows Registry Editor Version 5.00"));
        assertTrue(reg.contains("@=\"\\\"C:\\\\Users\\\\Moi\\\\AppData\\\\Local\\\\Flux\\\\Flux.exe\\\" \\\"%1\\\"\""));
        assertTrue(reg.contains("\"URL Protocol\"=\"\""));
    }
}
