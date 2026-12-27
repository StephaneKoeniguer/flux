package fr.flux.moteur;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DetailsTorrentTest {

    @Test
    void ratioEnvoyeSurRecu() {
        DetailsTorrent d = new DetailsTorrent("id", "nom", "/tmp", 100, 200, 300, 0, 0, "", "", 0,
                List.of(), List.of(), List.of());
        assertEquals(1.5, d.ratio(), 1e-9);
    }

    @Test
    void ratioNulTantQueRienNEstRecu() {
        DetailsTorrent d = new DetailsTorrent("id", "nom", "/tmp", 100, 0, 300, 0, 0, "", "", 0,
                List.of(), List.of(), List.of());
        assertEquals(0, d.ratio());
    }

    @Test
    void progressionDUnFichier() {
        assertEquals(0.25, new DetailsTorrent.Fichier(0, "a.mkv", 400, 100, true).progression(), 1e-9);
        assertEquals(1, new DetailsTorrent.Fichier(1, "vide.txt", 0, 0, true).progression());
    }
}
