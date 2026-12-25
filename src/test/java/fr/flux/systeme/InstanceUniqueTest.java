package fr.flux.systeme;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstanceUniqueTest {

    @Test
    void sansAutreFluxRienNEstTransmis(@TempDir Path dossier) {
        assertFalse(new InstanceUnique(dossier).transmettre(List.of("magnet:?xt=urn:btih:abc")));
    }

    @Test
    void unDeuxiemeLancementTransmetSesLiensAuPremier(@TempDir Path dossier) throws Exception {
        BlockingQueue<List<String>> recus = new ArrayBlockingQueue<>(1);
        try (InstanceUnique premiere = new InstanceUnique(dossier)) {
            premiere.ecouter(recus::add);

            List<String> liens = List.of("magnet:?xt=urn:btih:abc&dn=Été", "/tmp/fichier.torrent");
            assertTrue(new InstanceUnique(dossier).transmettre(liens));
            assertEquals(liens, recus.poll(5, TimeUnit.SECONDS));
        }
        assertFalse(Files.exists(dossier.resolve("instance")), "le fichier doit disparaître à la fermeture");
    }

    @Test
    void unFichierPerimeNeBloquePasLeDemarrage(@TempDir Path dossier) throws Exception {
        // Flux s'est arrêté brutalement : le fichier pointe vers un port où plus personne n'écoute
        Files.writeString(dossier.resolve("instance"), "1\njeton\n");
        assertFalse(new InstanceUnique(dossier).transmettre(List.of()));
    }
}
