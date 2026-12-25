package fr.flux.systeme;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanalSystemeTest {

    @Test
    void lesDemandesArriveesTropTotSontTransmisesALaConnexion() {
        CanalSysteme.recevoir(List.of("magnet:?a"));
        CanalSysteme.demanderFermeture();

        List<List<String>> recus = new ArrayList<>();
        AtomicBoolean quitte = new AtomicBoolean();
        CanalSysteme.connecter(recus::add, () -> quitte.set(true));
        CanalSysteme.recevoir(List.of("magnet:?b"));

        assertEquals(List.of(List.of("magnet:?a"), List.of("magnet:?b")), recus);
        assertTrue(quitte.get());
    }
}
