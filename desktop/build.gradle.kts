/*
 * DAYLA für Linux (.deb und .rpm) – Compose for Desktop.
 * Kalender-Logik, Wetter und die komplette Oberfläche (Dashboard + Einstellungen) kommen
 * unverändert aus der Android-App (app/…/core und app/…/ui), siehe sharedDirs.
 */
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val appVersion: String = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.0.0"

// Plattformneutraler Code der Android-App, der unverändert mitübersetzt wird
val syncShared by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/java/at/b05/dayla")) { include("core/**", "ui/**") }
    into(layout.buildDirectory.dir("shared-src/at/b05/dayla"))
}

val genVersion by tasks.registering {
    val out = layout.buildDirectory.dir("generated-res")
    inputs.property("version", appVersion)
    outputs.dir(out)
    doLast {
        val f = out.get().file("dayla-version.txt").asFile
        f.parentFile.mkdirs()
        f.writeText(appVersion)
    }
}

kotlin {
    sourceSets["main"].kotlin.srcDir(layout.buildDirectory.dir("shared-src"))
}
sourceSets["main"].resources.srcDir(genVersion)

tasks.named("compileKotlin") { dependsOn(syncShared) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")
}

// Für `./gradlew :desktop:run` beim Entwickeln
compose.desktop {
    application {
        mainClass = "at.b05.dayla.desktop.MainKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8")
    }
}

// Alle .jar-Dateien für die Linux-Pakete (packaging/build-linux.sh).
// Die Pakete bringen keine eigene Java-Laufzeit mit, sondern nutzen die der Distribution.
val linuxLib by tasks.registering(Sync::class) {
    from(tasks.named("jar"))
    from(configurations.named("runtimeClasspath"))
    into(layout.buildDirectory.dir("linux/lib"))
}

// Funktionsskizze (docs/skizze.png) aus dem echten Dashboard-Code – läuft bei jedem Build in der CI
val renderSketch by tasks.registering(JavaExec::class) {
    group = "documentation"
    description = "Rendert die Funktionsskizze nach docs/skizze.png"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("at.b05.dayla.desktop.sketch.SketchKt")
    args(rootProject.file("docs/skizze.png").absolutePath, appVersion)
    jvmArgs("-Djava.awt.headless=true", "-Dfile.encoding=UTF-8")
}
