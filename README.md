# Flux

Un client BitTorrent de bureau, léger et sans publicité, écrit en Java avec JavaFX. On l'installe d'un double-clic sur macOS, Windows ou Linux, sans Java à installer ni commande à lancer.

![Icône de Flux](packaging/icones/flux.png)

## Fonctionnalités

- **Ajouter un torrent** : coller un lien magnet, ouvrir un ou plusieurs fichiers `.torrent`, ou les glisser dans la fenêtre (un lien magnet glissé depuis le navigateur marche aussi).
- **Liens magnet du navigateur** : un clic sur un lien magnet, ou un double-clic sur un `.torrent`, l'envoie directement à Flux, même s'il est déjà ouvert.
- **Suivi en direct** : progression, poids et temps restants, vitesse, nombre de pairs, débit total.
- **Panneau de détails** sous la liste : infos générales (reçu, envoyé, ratio, dates), fichiers, pairs connectés, trackers.
- **Choix des fichiers** : dans l'onglet Fichiers, décocher un fichier évite de le télécharger. Le choix est conservé au redémarrage.
- **Actions** : pause, reprise, suppression (avec ou sans les fichiers), affichage dans le Finder ou l'Explorateur. Par les boutons de chaque ligne, le clic droit ou la touche Supprimer.
- **Reprise automatique** : à la fermeture, l'état de chaque torrent est sauvegardé. Au lancement suivant, tout repart là où ça s'était arrêté, y compris les torrents en pause.
- **File d'attente** : seuls N torrents téléchargent en même temps, les autres attendent leur tour.
- **Réglages** : dossier de téléchargement, limites de vitesse, nombre de téléchargements simultanés, thème clair ou sombre.
- **Barre des menus** (macOS) ou **zone de notification** (Windows) : fermer la fenêtre laisse Flux télécharger en arrière-plan, avec une notification à la fin de chaque téléchargement.

## Installer Flux

Les installeurs sont sur la page **Releases** du dépôt GitHub.

| Système | Fichier | Installation |
|---|---|---|
| macOS (Apple Silicon) | `Flux-x.y.z.dmg` | Ouvrir le `.dmg`, glisser Flux dans Applications |
| Windows | `Flux-x.y.z.msi` | Double-clic. Installation dans ton profil, sans droits administrateur |
| Debian, Ubuntu | `flux_x.y.z_amd64.deb` | `sudo apt install ./flux_x.y.z_amd64.deb` |

### Premier lancement sur macOS

Au premier lancement, macOS refuse de l'ouvrir. Pour l'autoriser :

1. Lance Flux une fois, puis ferme le message d'avertissement.
2. Va dans **Réglages Système > Confidentialité et sécurité**, puis clique sur **Ouvrir quand même** en face de Flux.

Tu peux aussi le faire en une commande : `xattr -dr com.apple.quarantine /Applications/Flux.app`

Sur Windows, SmartScreen peut afficher « Windows a protégé votre ordinateur » : clique sur **Informations complémentaires**, puis sur **Exécuter quand même**.

### Ouvrir les liens magnet avec Flux

- **macOS** : l'installeur déclare Flux pour les liens `magnet:` et les fichiers `.torrent`. Si BitTorrent Web est encore installé, macOS peut continuer à l'utiliser : désinstalle-le.
- **Windows et Linux** : dans Flux, ouvre **Réglages**, puis clique sur **Ouvrir les liens magnet avec Flux**. Si le navigateur propose encore une autre application, choisis Flux une fois.

## Développer

### Prérequis

- **JDK 21**. Sur macOS : `brew install openjdk@21`
- Rien d'autre : le wrapper Gradle (`gradlew`) télécharge la bonne version de Gradle, puis Gradle télécharge JavaFX et jlibtorrent pour ton système.

### Commandes

```bash
./gradlew run      # lancer Flux
./gradlew test     # lancer les tests
./gradlew build    # compiler et tester
```

Dans IntelliJ IDEA, lance la tâche Gradle **application > run** (panneau Gradle à droite) plutôt que la méthode `main()` directement.

Pour tester sans toucher à tes vrais torrents, lance Flux avec un autre dossier de données :

```bash
FLUX_DONNEES=/tmp/flux-essai ./gradlew run
```

### Où Flux range ses fichiers

| | macOS | Windows | Linux |
|---|---|---|---|
| Données (réglages, reprises) | `~/Library/Application Support/Flux` | `%APPDATA%\Flux` | `~/.local/share/flux` |
| Téléchargements (par défaut) | `~/Downloads/Flux` | `~\Downloads\Flux` | `~/Téléchargements/Flux` |

Dans le dossier de données :
- `reglages.properties` : les réglages, en texte lisible ;
- `reprises/<hash>.resume` : un fichier par torrent, pour la reprise au lancement suivant ;
- `instance` : le port local du Flux en cours d'exécution, s'il y en a un.

## Architecture

```
fr.flux
├── Lanceur                  point d'entrée : instance unique, intégration macOS, puis JavaFX
├── App                      assemble le moteur, la fenêtre, les réglages et la barre système
├── moteur/                  le SEUL package qui utilise jlibtorrent
│   ├── MoteurTorrent        session, alertes, actions, sauvegarde et reprise
│   ├── Reprises             fichiers .resume sur le disque
│   ├── EtatTorrent          photo immuable d'un torrent, transmise à l'interface
│   ├── DetailsTorrent       photo détaillée (fichiers, pairs, trackers) pour le panneau de détails
│   └── Statut
├── model/                   le modèle JavaFX (properties)
│   ├── Torrent
│   └── ListeTorrents        la liste observable et les débits totaux
├── view/                    l'interface
│   ├── MainView             assemble la fenêtre, glisser-déposer
│   ├── BarreAjout, BarreEtat, TableTorrents
│   ├── PanneauDetails       onglets Général, Fichiers, Pairs, Trackers (LigneFichier)
│   ├── CelluleActions, CelluleFormatee
│   └── DialogueSuppression, DialogueReglages
├── reglages/                Reglages (record) et FichierReglages
├── systeme/                 tout ce qui parle au système d'exploitation
│   ├── InstanceUnique       un seul Flux à la fois (connexion locale 127.0.0.1)
│   ├── CanalSysteme         file d'attente des liens reçus avant que la fenêtre existe
│   ├── IntegrationMac       liens magnet et fichiers venant de macOS (Apple Events)
│   ├── BarreSysteme         icône dans la barre des menus ou la zone de notification
│   ├── AssociationLiens     déclarer Flux pour les liens magnet (Windows, Linux)
│   └── Explorateur          afficher un fichier dans le Finder ou l'Explorateur
└── util/                    Format, Dossiers, Systeme
```

Les dépendances vont toujours dans le même sens : `view → model → moteur`, et tout le monde peut utiliser `util`. Le moteur ne connaît ni JavaFX ni l'interface.

```
 thread jlibtorrent                          thread JavaFX
 ──────────────────                          ─────────────
 alerte STATE_UPDATE
   → copie dans des EtatTorrent (immuables)
   → Platform.runLater(...) ──── file ────→  ListeTorrents.appliquer(...)
                                             → les properties changent
                                             → la TableView se redessine
```

### Comment un lien magnet cliqué arrive dans Flux

```
                        Flux n'est pas lancé            Flux est déjà lancé
macOS          Apple Event → IntegrationMac        Apple Event → IntegrationMac
Windows/Linux  argument → Lanceur                  nouveau processus → InstanceUnique
                                                     → envoi au Flux existant, puis arrêt
                     └──────────────→ CanalSysteme → MainView.recevoir(...)
```

## Construire les installeurs

### Automatiquement, avec GitHub Actions

Le workflow `.github/workflows/installeurs.yml` construit les trois installeurs sur des machines macOS, Windows et Linux de GitHub. Pour publier une version :

```bash
# 1. Mettre le numéro de version dans build.gradle.kts (version = "1.1.0"), puis commiter
git tag v1.1.0
git push origin v1.1.0
```

Une dizaine de minutes plus tard, les installeurs sont joints à une Release dans l'onglet **Releases** du dépôt. Le workflow peut aussi être lancé à la main depuis l'onglet **Actions** : les installeurs sont alors téléchargeables en bas de la page du workflow.

Le workflow `verification.yml` compile et teste le projet à chaque push.

### À la main, sur ta machine

Il faut un JDK 21 **qui contient JavaFX**, par exemple Liberica JDK Full (version « Full », sur bell-sw.com).

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # le JDK avec JavaFX
./packaging/empaqueter.sh dmg
```

Le script `packaging/empaqueter.sh` fait quatre étapes :
1. **Gradle** rassemble le jar de Flux et ses bibliothèques, sans JavaFX (`./gradlew preparerPaquet`) ;
2. **jdeps** liste les modules Java dont le programme a besoin ;
3. **jlink** fabrique un Java réduit à ces modules, JavaFX compris (environ 60 Mo au lieu de 300) ;
4. **jpackage** emballe le tout dans un installeur natif. Sur macOS, le script ajoute ensuite au `Info.plist` la déclaration des liens `magnet:` et des fichiers `.torrent`, puis re-signe l'application.

Les icônes sont générées par `packaging/icones/generer.py` (Python, avec `cairocffi` et `Pillow`).

## Feuille de route

- [x] **1. Projet Gradle et première fenêtre** : cycle de vie d'une `Application`, `Stage` / `Scene` / `Node`
- [x] **2. Mise en page et style** : `BorderPane`, `HBox`, `TableView`, thème AtlantaFX, CSS JavaFX
- [x] **3. Le modèle et les properties** : classe `Torrent`, `ObservableList`, cellules personnalisées, bindings
- [x] **4. Brancher jlibtorrent** : session, alertes, JNI
- [x] **5. Les threads** : `Platform.runLater`, records immuables, `volatile`
- [x] **6. Les actions** : pause, reprise, suppression, icônes, fichiers `.torrent`, glisser-déposer
- [x] **7. La persistance** : reprise des téléchargements, réglages
- [x] **8. L'intégration système** : liens magnet, instance unique, barre des menus
- [x] **9. Le packaging** : jlink, jpackage, GitHub Actions

Idées pour la suite : limiter la vitesse par torrent, signer l'application macOS, un build pour les Mac Intel.

## Notions abordées

Un aide-mémoire de ce que le projet m'a appris, étape par étape.

**Les bases de JavaFX**
- Cycle de vie : `main()` → `launch()` → `init()` → `start(Stage)` → `stop()`.
- `Stage` est la fenêtre, `Scene` son contenu, et les `Node` forment un arbre, le *scene graph*, comme le DOM.
- Règle d'or : on ne modifie l'interface que depuis le **thread JavaFX**.
- `setOnAction` attend un `EventHandler<ActionEvent>`, une interface fonctionnelle : on lui passe une lambda.

**Mise en page et style**
- Conteneurs : `VBox` / `HBox` (≈ flexbox), `BorderPane` (5 zones), `GridPane`. `HBox.setHgrow(..., Priority.ALWAYS)` ≈ `flex-grow: 1`.
- CSS JavaFX : propriétés préfixées `-fx-`, couleurs nommées du thème (`-color-fg-muted`). La spécificité CSS s'applique comme sur le web.
- Classe CSS pour ce qu'**est** un élément, pseudo-classe (`pseudoClassStateChanged`) pour son **état**.
- `getResource("x.css")` cherche relativement au package de la classe.

**Properties et modèle**
- Une property est une valeur qui prévient ses abonnés quand elle change. Convention : `getNom()`, `setNom()`, `nomProperty()`.
- `ObservableList` : la `TableView` voit seule les ajouts et suppressions. `SortedList` : une vue triée qui ne modifie pas l'originale.
- `setCellValueFactory` dit **quelle donnée** afficher, `setCellFactory` dit **comment**. Les cellules sont recyclées : toujours gérer le cas `vide`.
- `Bindings.createStringBinding(calcul, dépendances…)` : une valeur recalculée quand ses dépendances changent.
- `ReadOnlyLongWrapper` : modifiable à l'intérieur de la classe, en lecture seule à l'extérieur.

**Le moteur et les threads**
- jlibtorrent est une enveloppe Java (JNI) autour de libtorrent, en C++. Un plantage natif (SIGBUS) tue le processus sans exception Java : on lit le rapport de plantage du système.
- Les alertes arrivent sur le thread du moteur. `Platform.runLater` dépose une tâche dans la file du thread JavaFX, et l'ordre est garanti (FIFO).
- Un `record` immuable se transmet sans risque d'un thread à l'autre. `volatile` rend une écriture visible par les autres threads.
- La JVM attend la fin de ses threads non-daemon : tout ce qu'on crée (thread, pool, socket), on le ferme.

**Persistance**
- Les *resume data* de libtorrent : l'état complet d'un torrent, sauvegardé à la fermeture et à intervalle régulier, relu au démarrage.
- Écrire dans un fichier temporaire puis le renommer (`ATOMIC_MOVE`) : un plantage pendant l'écriture ne corrompt jamais le fichier.
- Un identifiant qui devient un nom de fichier doit être validé (pas de `../`).
- Le constructeur compact d'un `record` valide et corrige les valeurs.

**Intégration au système**
- Sous Windows et Linux, un lien cliqué lance un **nouveau processus** : l'instance unique lui fait transmettre le lien au Flux déjà ouvert, par une connexion locale protégée par un jeton.
- Sous macOS, liens et fichiers arrivent par des Apple Events, reçus avec `java.awt.Desktop`.
- AWT (barre système) et JavaFX cohabitent, chacun avec son thread : `EventQueue.invokeLater` d'un côté, `Platform.runLater` de l'autre.
- `Platform.setImplicitExit(false)` : fermer la dernière fenêtre n'arrête plus l'application.

**Packaging**
- `jdeps` → `jlink` → `jpackage` : on embarque un Java réduit au strict nécessaire, et l'utilisateur n'a rien à installer.
- Une matrice GitHub Actions construit chaque installeur sur son propre système.
- Modifier une application macOS après sa signature casse la signature : il faut re-signer.

## Dépannage

| Symptôme | Cause et solution |
|---|---|
| Tout ce qui concerne JavaFX est souligné en rouge dans IntelliJ | IntelliJ n'a pas relu `build.gradle.kts` : **Reload All Gradle Projects**. Vérifier aussi que *Gradle JVM* et le SDK du projet sont en Java 21. |
| *JavaFX runtime components are missing* | L'application a été lancée sans Gradle. Utiliser `./gradlew run`. |
| Plantage avec *SIGBUS* au bout de quelques minutes | Conflit entre les gestionnaires de signaux de la JVM et de libtorrent quand les fichiers sont mappés en mémoire. Corrigé par `setPosixDiskIO()` dans `MoteurTorrent` : ne pas retirer cette ligne. |
| La liste reste vide alors que le téléchargement avance | L'alerte `STATE_UPDATE` doit être demandée explicitement dans `types()` : jlibtorrent ne l'envoie jamais aux écouteurs « tous types ». |
| Gradle ne trouve pas un moteur natif jlibtorrent (`Could not resolve com.frostwire:jlibtorrent-…`) | Le nom de l'artefact natif dépend du système : `jlibtorrent-macosx-arm64`, `jlibtorrent-macosx-x86_64`, `jlibtorrent-windows`, `jlibtorrent-linux-x86_64`, `jlibtorrent-linux-arm64`. Le forcer au besoin avec `./gradlew build -PjlibtorrentNatif=<nom>`. |
| `empaqueter.sh` : *Ce JDK ne contient pas JavaFX* | `JAVA_HOME` doit pointer sur un JDK avec JavaFX (Liberica Full, Zulu FX). |
| macOS : « Flux est endommagé » | La signature a été cassée après coup. Le script re-signe l'application : relancer `empaqueter.sh`, ou faire `codesign --force --deep --sign - /Applications/Flux.app`. |

Pense à ne télécharger que des contenus que tu as le droit de télécharger.
