package fr.flux.moteur;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReprisesTest {

    private static final String ID = "dd8255ecdc7ca55fb0bbf81323d87062db1f6d1c";

    @Test
    void enregistrerPuisRelirePuisSupprimer(@TempDir Path dossier) throws Exception {
        Reprises reprises = new Reprises(dossier.resolve("reprises"));
        reprises.enregistrer(ID, new byte[]{1, 2, 3});
        assertEquals(1, reprises.tous().size());
        assertArrayEquals(new byte[]{1, 2, 3}, java.nio.file.Files.readAllBytes(reprises.tous().get(0)));

        reprises.supprimer(ID);
        assertTrue(reprises.tous().isEmpty());
    }

    @Test
    void unIdentifiantNePeutPasSortirDuDossier(@TempDir Path dossier) {
        Reprises reprises = new Reprises(dossier);
        assertThrows(IllegalArgumentException.class, () -> reprises.enregistrer("../../etc/passwd", new byte[0]));
    }
}
