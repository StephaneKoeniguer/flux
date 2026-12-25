package fr.flux.systeme;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;

/**
 * Garantit qu'un seul Flux tourne à la fois.
 * <p>
 * Sous Windows et Linux, cliquer sur un lien magnet lance un <b>nouveau</b> processus Flux, avec le
 * lien en argument. Ce nouveau processus regarde si un Flux tourne déjà : si oui, il lui transmet le
 * lien et s'arrête aussitôt. La communication passe par une connexion réseau <b>locale</b>
 * (127.0.0.1, inaccessible depuis l'extérieur), protégée par un jeton aléatoire.
 * <p>
 * Le premier Flux écrit son port et son jeton dans le fichier « instance » de son dossier de données.
 */
public final class InstanceUnique implements AutoCloseable {

    private static final String REPONSE_OK = "OK";
    private static final int DELAI_MS = 1500;

    private final Path fichier;
    private ServerSocket serveur;

    public InstanceUnique(Path dossierDonnees) {
        this.fichier = dossierDonnees.resolve("instance");
    }

    /**
     * Tente de confier les arguments à un Flux déjà lancé.
     *
     * @return true si un autre Flux les a reçus (ce processus peut alors s'arrêter)
     */
    public boolean transmettre(List<String> arguments) {
        if (!Files.isRegularFile(fichier)) {
            return false;
        }
        try {
            List<String> lignes = Files.readAllLines(fichier, StandardCharsets.UTF_8);
            if (lignes.size() < 2) {
                return false;
            }
            int port = Integer.parseInt(lignes.get(0).trim());
            String jeton = lignes.get(1).trim();

            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), DELAI_MS);
                socket.setSoTimeout(DELAI_MS);
                BufferedWriter sortie = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                sortie.write(jeton);
                sortie.newLine();
                for (String argument : arguments) {
                    // Un argument ne peut pas contenir de retour à la ligne : on les retire par sécurité
                    sortie.write(argument.replace('\n', ' ').replace('\r', ' '));
                    sortie.newLine();
                }
                sortie.flush();
                socket.shutdownOutput();

                BufferedReader entree = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                return REPONSE_OK.equals(entree.readLine());
            }
        } catch (IOException | NumberFormatException e) {
            // Fichier périmé (Flux s'est arrêté brutalement) ou port pris par autre chose :
            // il n'y a pas d'autre Flux, c'est nous qui serons la première instance.
            return false;
        }
    }

    /**
     * Devient la première instance : écoute les Flux lancés ensuite et transmet ce qu'ils envoient.
     * Le thread d'écoute est un thread « daemon » : il n'empêche pas l'application de s'arrêter.
     */
    public void ecouter(Consumer<List<String>> recepteur) throws IOException {
        serveur = new ServerSocket(0, 10, InetAddress.getLoopbackAddress());
        byte[] octets = new byte[16];
        new SecureRandom().nextBytes(octets);
        String jeton = HexFormat.of().formatHex(octets);

        Files.createDirectories(fichier.getParent());
        Files.writeString(fichier, serveur.getLocalPort() + "\n" + jeton + "\n", StandardCharsets.UTF_8);

        Thread fil = new Thread(() -> boucle(jeton, recepteur), "instance-unique");
        fil.setDaemon(true);
        fil.start();
    }

    private void boucle(String jeton, Consumer<List<String>> recepteur) {
        while (!serveur.isClosed()) {
            try (Socket client = serveur.accept()) {
                client.setSoTimeout(DELAI_MS);
                BufferedReader entree = new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                if (!jeton.equals(entree.readLine())) {
                    continue;   // pas un Flux : on ignore
                }
                List<String> arguments = new ArrayList<>();
                String ligne;
                while ((ligne = entree.readLine()) != null) {
                    if (!ligne.isBlank()) {
                        arguments.add(ligne);
                    }
                }
                BufferedWriter sortie = new BufferedWriter(
                        new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8));
                sortie.write(REPONSE_OK);
                sortie.newLine();
                sortie.flush();
                recepteur.accept(arguments);
            } catch (IOException e) {
                if (!serveur.isClosed()) {
                    System.err.println("Instance unique : connexion ignorée (" + e.getMessage() + ")");
                }
            }
        }
    }

    @Override
    public void close() {
        try {
            if (serveur != null) {
                serveur.close();
                Files.deleteIfExists(fichier);
            }
        } catch (IOException e) {
            // rien de grave : le fichier périmé sera ignoré au prochain lancement
        }
    }
}
