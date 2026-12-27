package fr.flux;

import fr.flux.systeme.CanalSysteme;
import fr.flux.systeme.InstanceUnique;
import fr.flux.systeme.IntegrationMac;
import fr.flux.util.Dossiers;
import fr.flux.util.Systeme;
import javafx.application.Application;

import java.io.IOException;
import java.util.List;

/**
 * Le point d'entrée de Flux. Avant de lancer l'interface, il :
 * <ol>
 *     <li>regarde si Flux tourne déjà : si oui, lui transmet les liens reçus et s'arrête ;</li>
 *     <li>sinon, se met à l'écoute des Flux qui seront lancés ensuite ;</li>
 *     <li>sur macOS, branche la réception des liens magnet et des fichiers ouverts depuis le Finder ;</li>
 *     <li>lance enfin l'application JavaFX.</li>
 * </ol>
 * Séparer ce point d'entrée de la classe {@link App} évite aussi l'erreur « JavaFX runtime
 * components are missing » quand le programme est lancé sans Gradle.
 */
public final class Lanceur {

    private Lanceur() { }

    public static void main(String[] args) {
        // Sur macOS, AWT nomme l'application d'après la classe principale (« Lanceur ») dans
        // la barre des menus : « Quitter Lanceur ». On lui donne son vrai nom, AVANT tout appel à AWT.
        System.setProperty("apple.awt.application.name", "Flux");

        List<String> arguments = List.of(args);

        InstanceUnique instance = new InstanceUnique(Dossiers.donnees());
        if (instance.transmettre(arguments)) {
            System.out.println("Flux est déjà ouvert : la demande lui a été transmise.");
            return;
        }
        try {
            instance.ecouter(CanalSysteme::recevoir);
            App.instanceUnique = instance;
        } catch (IOException e) {
            System.err.println("Impossible d'écouter les autres lancements de Flux : " + e.getMessage());
        }

        if (!arguments.isEmpty()) {
            CanalSysteme.recevoir(arguments);
        }
        if (Systeme.ACTUEL == Systeme.MAC) {
            IntegrationMac.installer();
        }

        Application.launch(App.class, args);
    }
}
