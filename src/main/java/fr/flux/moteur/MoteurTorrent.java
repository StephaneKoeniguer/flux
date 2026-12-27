package fr.flux.moteur;

import com.frostwire.jlibtorrent.AddTorrentParams;
import com.frostwire.jlibtorrent.AlertListener;
import com.frostwire.jlibtorrent.AnnounceEntry;
import com.frostwire.jlibtorrent.FileStorage;
import com.frostwire.jlibtorrent.PeerInfo;
import com.frostwire.jlibtorrent.Priority;
import com.frostwire.jlibtorrent.SessionHandle;
import com.frostwire.jlibtorrent.SessionManager;
import com.frostwire.jlibtorrent.SessionParams;
import com.frostwire.jlibtorrent.Sha1Hash;
import com.frostwire.jlibtorrent.TorrentFlags;
import com.frostwire.jlibtorrent.TorrentHandle;
import com.frostwire.jlibtorrent.TorrentInfo;
import com.frostwire.jlibtorrent.TorrentStatus;
import com.frostwire.jlibtorrent.Vectors;
import com.frostwire.jlibtorrent.alerts.AddTorrentAlert;
import com.frostwire.jlibtorrent.alerts.Alert;
import com.frostwire.jlibtorrent.alerts.AlertType;
import com.frostwire.jlibtorrent.alerts.MetadataReceivedAlert;
import com.frostwire.jlibtorrent.alerts.SaveResumeDataAlert;
import com.frostwire.jlibtorrent.alerts.StateUpdateAlert;
import com.frostwire.jlibtorrent.alerts.TorrentErrorAlert;
import com.frostwire.jlibtorrent.alerts.TorrentFinishedAlert;
import com.frostwire.jlibtorrent.alerts.TorrentRemovedAlert;
import com.frostwire.jlibtorrent.swig.add_torrent_params;
import com.frostwire.jlibtorrent.swig.byte_vector;
import com.frostwire.jlibtorrent.swig.error_code;
import com.frostwire.jlibtorrent.swig.torrent_flags_t;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Le moteur BitTorrent de Flux : la SEULE classe qui utilise jlibtorrent.
 * <p>
 * Le reste de l'application ne manipule que des identifiants (le hash du torrent, en texte) et des
 * {@link EtatTorrent}. Les écouteurs sont appelés sur le thread du moteur : c'est à l'interface de
 * repasser sur le thread JavaFX.
 */
public class MoteurTorrent {

    private static final long SAUVEGARDE_PERIODIQUE_MIN = 5;
    private static final long ATTENTE_SAUVEGARDE_S = 10;

    private final SessionManager session = new SessionManager();
    private final ScheduledExecutorService horloge = Executors.newSingleThreadScheduledExecutor(tache -> {
        Thread fil = new Thread(tache, "horloge-moteur");
        fil.setDaemon(true);
        return fil;
    });
    private final Reprises reprises;

    private volatile File dossierTelechargements;
    private volatile Consumer<List<EtatTorrent>> ecouteur = etats -> { };
    private volatile Consumer<String> ecouteurSuppression = id -> { };
    private volatile Consumer<String> ecouteurFin = nom -> { };
    private volatile CountDownLatch attenteSauvegardes;

    /** Torrents en cours de restauration au démarrage (pour ne pas les traiter comme des ajouts). */
    private final Set<String> enRestauration = ConcurrentHashMap.newKeySet();
    /** Torrents retirés : leurs sauvegardes tardives ne doivent pas les faire réapparaître. */
    private final Set<String> retires = ConcurrentHashMap.newKeySet();
    /** Torrents vus en train de télécharger : seuls eux déclenchent une notification de fin. */
    private final Set<String> vusEnTelechargement = ConcurrentHashMap.newKeySet();
    /** Le dossier de destination de chaque torrent, relevé à son ajout. */
    private final Map<String, String> dossiers = new ConcurrentHashMap<>();

    /**
     * @param dossierTelechargements où enregistrer les nouveaux téléchargements
     * @param dossierDonnees         où Flux range ses fichiers de reprise
     */
    public MoteurTorrent(Path dossierTelechargements, Path dossierDonnees) {
        this.dossierTelechargements = dossierTelechargements.toFile();
        this.reprises = new Reprises(dossierDonnees.resolve("reprises"));
    }

    // ------------------------------------------------------------------ cycle de vie

    public void demarrer() {
        session.addListener(new AlertListener() {
            @Override
            public int[] types() {
                // Liste explicite : STATE_UPDATE n'est jamais envoyée aux listeners « tous types »
                return new int[]{
                        AlertType.ADD_TORRENT.swig(),
                        AlertType.STATE_UPDATE.swig(),
                        AlertType.METADATA_RECEIVED.swig(),
                        AlertType.TORRENT_FINISHED.swig(),
                        AlertType.TORRENT_REMOVED.swig(),
                        AlertType.TORRENT_ERROR.swig(),
                        AlertType.SAVE_RESUME_DATA.swig(),
                        AlertType.SAVE_RESUME_DATA_FAILED.swig()
                };
            }

            @Override
            public void alert(Alert<?> alert) {
                traiterAlerte(alert);
            }
        });

        SessionParams parametres = new SessionParams();
        // Sans fichiers mappés en mémoire, libtorrent n'intercepte plus SIGBUS,
        // ce qui entrait en conflit avec la JVM et faisait planter l'application.
        parametres.setPosixDiskIO();
        session.start(parametres);

        restaurer();

        horloge.scheduleAtFixedRate(session::postTorrentUpdates, 1, 1, TimeUnit.SECONDS);
        // Filet de sécurité : si Flux est tué brutalement, on ne perd au pire que 5 minutes
        horloge.scheduleAtFixedRate(this::sauvegarderModifies,
                SAUVEGARDE_PERIODIQUE_MIN, SAUVEGARDE_PERIODIQUE_MIN, TimeUnit.MINUTES);

        log("Moteur démarré. Téléchargements dans " + dossierTelechargements);
    }

    /**
     * Sauvegarde l'état de tous les torrents, puis arrête le moteur.
     * Bloque quelques secondes au maximum : à appeler à la fermeture de l'application.
     */
    public void arreter() {
        horloge.shutdownNow();

        TorrentHandle[] torrents = session.getTorrentHandles();
        CountDownLatch fin = new CountDownLatch(torrents.length);
        attenteSauvegardes = fin;
        for (TorrentHandle torrent : torrents) {
            if (torrent.isValid()) {
                torrent.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
            } else {
                fin.countDown();
            }
        }
        try {
            if (!fin.await(ATTENTE_SAUVEGARDE_S, TimeUnit.SECONDS)) {
                log("Certaines sauvegardes n'ont pas répondu à temps");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        attenteSauvegardes = null;

        session.stop();
        log("Moteur arrêté");
    }

    // ------------------------------------------------------------------ écouteurs

    /** Appelé sur le thread du moteur, environ chaque seconde, avec les torrents qui ont changé. */
    public void surMiseAJour(Consumer<List<EtatTorrent>> ecouteur) {
        this.ecouteur = ecouteur;
    }

    /** Appelé sur le thread du moteur quand un torrent a vraiment été retiré. */
    public void surSuppression(Consumer<String> ecouteur) {
        this.ecouteurSuppression = ecouteur;
    }

    /** Appelé sur le thread du moteur, avec le nom du torrent, quand un téléchargement se termine. */
    public void surFin(Consumer<String> ecouteur) {
        this.ecouteurFin = ecouteur;
    }

    // ------------------------------------------------------------------ réglages

    /** @param limiteDescendante Ko/s, 0 = pas de limite (idem pour limiteMontante) */
    public void appliquerLimites(int limiteDescendante, int limiteMontante, int telechargementsSimultanes) {
        session.downloadRateLimit(limiteDescendante * 1024);
        session.uploadRateLimit(limiteMontante * 1024);
        session.maxActiveDownloads(telechargementsSimultanes);
    }

    /** Le nouveau dossier ne vaut que pour les torrents ajoutés ensuite. */
    public void changerDossier(Path dossier) {
        this.dossierTelechargements = dossier.toFile();
    }

    // ------------------------------------------------------------------ actions

    public void ajouterMagnet(String lien) {
        log("Ajout demandé");
        preparerDossier();
        session.download(lien, dossierTelechargements, new torrent_flags_t());
    }

    /** @throws IllegalArgumentException si le fichier n'est pas un torrent valide */
    public void ajouterFichier(File fichier) {
        log("Ajout du fichier " + fichier.getName());
        TorrentInfo infos = new TorrentInfo(fichier);
        preparerDossier();
        session.download(infos, dossierTelechargements);
    }

    public void mettreEnPause(String id) {
        TorrentHandle handle = trouver(id);
        if (handle != null) {
            // Un torrent "auto-managed" serait relancé automatiquement : on le retire de la gestion auto
            handle.unsetFlags(TorrentFlags.AUTO_MANAGED);
            handle.pause();
            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
        }
    }

    public void reprendre(String id) {
        TorrentHandle handle = trouver(id);
        if (handle != null) {
            handle.swig().clear_error();   // un torrent en erreur doit être « acquitté » avant de repartir
            handle.setFlags(TorrentFlags.AUTO_MANAGED);
            handle.resume();
            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
        }
    }

    public void supprimer(String id, boolean avecFichiers) {
        TorrentHandle handle = trouver(id);
        if (handle == null) {
            return;
        }
        retires.add(id);
        if (avecFichiers) {
            session.remove(handle, SessionHandle.DELETE_FILES);
        } else {
            session.remove(handle);
        }
    }

    // ------------------------------------------------------------------ détails et fichiers

    /**
     * Les détails d'un torrent : fichiers, pairs, trackers…
     * <p>
     * Interroge libtorrent de façon synchrone (quelques millisecondes, parfois plus) :
     * à appeler depuis un thread de travail, jamais depuis le thread JavaFX.
     *
     * @return vide si le torrent n'existe plus
     */
    public Optional<DetailsTorrent> details(String id) {
        TorrentHandle handle = trouver(id);
        if (handle == null) {
            return Optional.empty();
        }
        TorrentStatus status = handle.status();

        List<DetailsTorrent.Fichier> fichiers = new ArrayList<>();
        String commentaire = "";
        String createur = "";
        long creeLe = 0;
        TorrentInfo infos = handle.torrentFile();   // null tant que les infos d'un magnet manquent
        if (infos != null && infos.isValid()) {
            FileStorage stockage = infos.files();
            long[] recus = handle.fileProgress();
            Priority[] priorites = handle.filePriorities();
            // Dans un torrent à plusieurs fichiers, tous les chemins commencent par le nom du
            // torrent (le dossier racine) : on le retire pour un affichage plus lisible.
            String racine = infos.name();
            for (int i = 0; i < stockage.numFiles(); i++) {
                String chemin = stockage.filePath(i);
                if (stockage.numFiles() > 1 && chemin.length() > racine.length() && chemin.startsWith(racine)) {
                    chemin = chemin.substring(racine.length() + 1);
                }
                fichiers.add(new DetailsTorrent.Fichier(
                        i,
                        chemin,
                        stockage.fileSize(i),
                        i < recus.length ? recus[i] : 0,
                        i >= priorites.length || priorites[i] != Priority.IGNORE));
            }
            commentaire = infos.comment();
            createur = infos.creator();
            creeLe = infos.creationDate();
        }

        List<DetailsTorrent.Pair> pairs = new ArrayList<>();
        for (PeerInfo pair : handle.peerInfo()) {
            pairs.add(new DetailsTorrent.Pair(pair.ip(), pair.client(), pair.progress(), pair.downSpeed(), pair.upSpeed()));
        }

        List<String> trackers = new ArrayList<>();
        for (AnnounceEntry tracker : handle.trackers()) {
            trackers.add(tracker.url());
        }

        return Optional.of(new DetailsTorrent(
                id,
                status.name(),
                handle.savePath(),
                status.totalWanted(),
                status.allTimeDownload(),
                status.allTimeUpload(),
                status.addedTime(),
                status.completedTime(),
                commentaire == null ? "" : commentaire,
                createur == null ? "" : createur,
                creeLe,
                List.copyOf(fichiers),
                List.copyOf(pairs),
                List.copyOf(trackers)));
    }

    /** Inclut ou exclut un fichier du téléchargement. Un fichier exclu n'est pas téléchargé. */
    public void choisirFichier(String id, int index, boolean telecharger) {
        TorrentHandle handle = trouver(id);
        if (handle != null) {
            handle.filePriority(index, telecharger ? Priority.NORMAL : Priority.IGNORE);
            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT);   // le choix survit au redémarrage
        }
    }

    /** Inclut ou exclut tous les fichiers d'un coup. */
    public void choisirTousLesFichiers(String id, boolean telecharger) {
        TorrentHandle handle = trouver(id);
        if (handle == null) {
            return;
        }
        TorrentInfo infos = handle.torrentFile();
        if (infos != null && infos.isValid()) {
            handle.prioritizeFiles(Priority.array(telecharger ? Priority.NORMAL : Priority.IGNORE, infos.numFiles()));
            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
        }
    }

    // ------------------------------------------------------------------ alertes

    private void traiterAlerte(Alert<?> alert) {
        switch (alert.type()) {
            case ADD_TORRENT -> torrentAjoute((AddTorrentAlert) alert);
            case STATE_UPDATE -> {
                List<EtatTorrent> etats = new ArrayList<>();
                for (TorrentStatus status : ((StateUpdateAlert) alert).status()) {
                    etats.add(convertir(status));
                }
                ecouteur.accept(etats);
            }
            case METADATA_RECEIVED -> {
                MetadataReceivedAlert infos = (MetadataReceivedAlert) alert;
                log("Infos reçues : " + infos.torrentName());
                // On sauvegarde tout de suite : au prochain démarrage, plus besoin de les redemander
                infos.handle().saveResumeData(TorrentHandle.SAVE_INFO_DICT);
            }
            case TORRENT_FINISHED -> {
                TorrentFinishedAlert fin = (TorrentFinishedAlert) alert;
                String id = fin.handle().infoHash().toHex();
                fin.handle().saveResumeData(TorrentHandle.SAVE_INFO_DICT);
                if (vusEnTelechargement.remove(id)) {
                    log("Terminé : " + fin.torrentName());
                    ecouteurFin.accept(fin.torrentName());
                }
            }
            case TORRENT_REMOVED -> {
                String id = ((TorrentRemovedAlert) alert).infoHash().toHex();
                log("Retiré : " + id);
                dossiers.remove(id);
                vusEnTelechargement.remove(id);
                try {
                    reprises.supprimer(id);
                } catch (IOException e) {
                    log("Impossible de supprimer le fichier de reprise : " + e.getMessage());
                }
                ecouteurSuppression.accept(id);
            }
            case TORRENT_ERROR -> log("Erreur sur " + ((TorrentErrorAlert) alert).torrentName()
                    + " : " + ((TorrentErrorAlert) alert).error().message());
            case SAVE_RESUME_DATA -> {
                enregistrerReprise((SaveResumeDataAlert) alert);
                signalerSauvegarde();
            }
            case SAVE_RESUME_DATA_FAILED -> signalerSauvegarde();
            default -> {
                // les autres alertes ne nous intéressent pas
            }
        }
    }

    private void torrentAjoute(AddTorrentAlert ajout) {
        if (ajout.error().isError()) {
            log("Ajout impossible : " + ajout.error().message());
            return;
        }
        TorrentHandle handle = ajout.handle();
        if (!handle.isValid()) {
            return;
        }
        String id = handle.infoHash().toHex();
        retires.remove(id);
        dossiers.put(id, handle.savePath());

        if (enRestauration.remove(id)) {
            // Torrent repris d'une session précédente : il retrouve l'état sauvegardé (en pause ou non)
            log("Repris : " + ajout.torrentName());
        } else {
            handle.resume();
            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
            log("Ajouté : " + ajout.torrentName());
        }
    }

    // ------------------------------------------------------------------ sauvegarde et reprise

    /** Relit les fichiers de reprise et rajoute chaque torrent dans l'état où il était. */
    private void restaurer() {
        List<Path> fichiers;
        try {
            fichiers = reprises.tous();
        } catch (IOException e) {
            log("Lecture des reprises impossible : " + e.getMessage());
            return;
        }
        for (Path fichier : fichiers) {
            try {
                byte_vector tampon = Vectors.bytes2byte_vector(Files.readAllBytes(fichier));
                error_code erreur = new error_code();
                add_torrent_params parametres = add_torrent_params.read_resume_data(tampon, erreur);
                if (erreur.value() != 0) {
                    log("Fichier de reprise illisible, ignoré : " + fichier.getFileName() + " (" + erreur.message() + ")");
                    continue;
                }
                enRestauration.add(parametres.getInfo_hashes().get_best().to_hex());
                session.swig().async_add_torrent(parametres);
            } catch (IOException | RuntimeException e) {
                log("Reprise impossible pour " + fichier.getFileName() + " : " + e.getMessage());
            }
        }
        if (!fichiers.isEmpty()) {
            log(fichiers.size() + " torrent(s) à reprendre");
        }
    }

    private void enregistrerReprise(SaveResumeDataAlert alerte) {
        AddTorrentParams parametres = alerte.params();
        String id = parametres.swig().getInfo_hashes().get_best().to_hex();
        if (retires.contains(id)) {
            return;   // sauvegarde arrivée après la suppression : on l'ignore
        }
        try {
            reprises.enregistrer(id, AddTorrentParams.writeResumeData(parametres).bencode());
        } catch (IOException | RuntimeException e) {
            log("Sauvegarde impossible pour " + alerte.torrentName() + " : " + e.getMessage());
        }
    }

    private void signalerSauvegarde() {
        CountDownLatch fin = attenteSauvegardes;
        if (fin != null) {
            fin.countDown();
        }
    }

    private void sauvegarderModifies() {
        for (TorrentHandle torrent : session.getTorrentHandles()) {
            if (torrent.isValid() && torrent.needSaveResumeData()) {
                torrent.saveResumeData(TorrentHandle.SAVE_INFO_DICT);
            }
        }
    }

    // ------------------------------------------------------------------ outils

    private void preparerDossier() {
        if (!dossierTelechargements.isDirectory() && !dossierTelechargements.mkdirs()) {
            throw new IllegalArgumentException("Impossible de créer le dossier " + dossierTelechargements);
        }
    }

    /** Retrouve le torrent jlibtorrent à partir de son hash. Renvoie null s'il n'existe plus. */
    private TorrentHandle trouver(String id) {
        return session.find(new Sha1Hash(id));
    }

    private EtatTorrent convertir(TorrentStatus status) {
        String id = status.infoHash().toHex();
        Statut statut = statutDe(status);
        if (statut == Statut.TELECHARGEMENT) {
            vusEnTelechargement.add(id);
        }
        long reste = status.totalWanted() - status.totalWantedDone();
        int vitesse = status.downloadPayloadRate();
        return new EtatTorrent(
                id,
                status.name(),
                status.totalWanted(),
                Math.max(0, reste),
                status.progress(),
                statut,
                vitesse,
                status.uploadPayloadRate(),
                status.numPeers(),
                dossiers.getOrDefault(id, ""),
                vitesse > 0 && reste > 0 ? reste / vitesse : -1);
    }

    private static Statut statutDe(TorrentStatus status) {
        if (status.errorCode().isError()) {
            return Statut.ERREUR;
        }
        boolean enPause = status.flags().and_(TorrentFlags.PAUSED).nonZero();
        if (enPause) {
            // En pause ET géré automatiquement : c'est la file d'attente de libtorrent qui le retient
            boolean automatique = status.flags().and_(TorrentFlags.AUTO_MANAGED).nonZero();
            return automatique ? Statut.ATTENTE : Statut.PAUSE;
        }
        return switch (status.state()) {
            case DOWNLOADING_METADATA -> Statut.RECHERCHE;
            case CHECKING_FILES, CHECKING_RESUME_DATA -> Statut.VERIFICATION;
            case SEEDING -> Statut.PARTAGE;
            case FINISHED -> Statut.TERMINE;
            default -> Statut.TELECHARGEMENT;
        };
    }

    // Affiche le message avec le nom du thread qui l'exécute
    private static void log(String message) {
        System.out.println("[" + Thread.currentThread().getName() + "] " + message);
    }
}
