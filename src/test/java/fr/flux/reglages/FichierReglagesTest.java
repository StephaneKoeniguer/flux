package fr.flux.reglages;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FichierReglagesTest {

    @Test
    void sansFichierOnObtientLesValeursParDefaut(@TempDir Path dossier) {
        assertEquals(Reglages.parDefaut(), new FichierReglages(dossier).charger());
    }

    @Test
    void lesReglagesSurviventAUnRedemarrage(@TempDir Path dossier) throws Exception {
        Reglages r = new Reglages(dossier.resolve("Telechargements"), 500, 100, 5, false, false);
        new FichierReglages(dossier).enregistrer(r);
        assertEquals(r, new FichierReglages(dossier).charger());
    }

    @Test
    void lesValeursAbsurdesSontCorrigees(@TempDir Path dossier) throws Exception {
        Files.writeString(dossier.resolve("reglages.properties"),
                "limiteDescendante=-20\ntelechargementsSimultanes=999\nthemeSombre=pas-un-booleen\n");
        Reglages r = new FichierReglages(dossier).charger();
        assertEquals(0, r.limiteDescendante());
        assertEquals(Reglages.MAX_SIMULTANES, r.telechargementsSimultanes());
    }
}
