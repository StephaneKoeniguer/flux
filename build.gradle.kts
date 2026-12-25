plugins {
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
}

group = "fr.flux"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://dl.frostwire.com/maven") {
        content {
            includeGroup("com.frostwire")   // ce dépôt ne sert QUE pour les bibliothèques FrostWire
        }
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

javafx {
    version = "21.0.5"
    modules("javafx.controls")
}

application {
    // Le Lanceur gère l'instance unique et l'intégration macOS avant de démarrer JavaFX
    mainClass = "fr.flux.Lanceur"
}

val jlibtorrentVersion = "2.0.15.3"

// La partie native de jlibtorrent (le moteur C++) dépend du système et du processeur.
// On peut la forcer avec : ./gradlew build -PjlibtorrentNatif=jlibtorrent-linux-arm64
val jlibtorrentNatif: String = providers.gradleProperty("jlibtorrentNatif").getOrElse(run {
    val systeme = System.getProperty("os.name").lowercase()
    val arm = System.getProperty("os.arch") in setOf("aarch64", "arm64")
    when {
        systeme.contains("mac") -> if (arm) "jlibtorrent-macosx-arm64" else "jlibtorrent-macosx-x86_64"
        systeme.contains("win") -> "jlibtorrent-windows"
        else -> if (arm) "jlibtorrent-linux-arm64" else "jlibtorrent-linux"
    }
})

dependencies {
    implementation("io.github.mkpaz:atlantafx-base:2.0.1")
    implementation("com.frostwire:jlibtorrent:$jlibtorrentVersion")
    implementation("com.frostwire:$jlibtorrentNatif:$jlibtorrentVersion")
    implementation("org.kordamp.ikonli:ikonli-javafx:12.4.0")
    implementation("org.kordamp.ikonli:ikonli-feather-pack:12.4.0")

    testImplementation("org.junit.jupiter:junit-jupiter:6.0.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.0.3")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName = "flux"
    manifest {
        attributes(
            "Implementation-Title" to "Flux",
            "Implementation-Version" to project.version,
        )
    }
}

// Rassemble le jar de Flux et ses bibliothèques dans build/paquet/lib, pour jpackage.
// JavaFX en est exclu : il sera intégré au Java embarqué par jlink (voir packaging/empaqueter.sh).
val preparerPaquet by tasks.registering(Sync::class) {
    group = "distribution"
    description = "Prépare les fichiers à empaqueter dans un installeur."
    from(tasks.jar)
    from(configurations.runtimeClasspath.map { classpath -> classpath.filter { !it.name.startsWith("javafx-") } })
    into(layout.buildDirectory.dir("paquet/lib"))
}
