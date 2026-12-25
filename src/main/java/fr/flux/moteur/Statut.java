package fr.flux.moteur;

public enum Statut {
    RECHERCHE("Recherche des infos"),
    VERIFICATION("Vérification"),
    ATTENTE("En file d'attente"),
    TELECHARGEMENT("Téléchargement"),
    PAUSE("En pause"),
    PARTAGE("En partage"),
    TERMINE("Terminé"),
    ERREUR("Erreur");

    private final String libelle;

    Statut(String libelle) {
        this.libelle = libelle;
    }

    /** Un torrent arrêté par l'utilisateur ou bloqué par une erreur : le bouton propose de le relancer. */
    public boolean relancable() {
        return this == PAUSE || this == ERREUR;
    }

    @Override
    public String toString() {
        return libelle;   // c'est ce texte que la colonne Statut affiche
    }
}
