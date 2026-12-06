# Transcriber

Android-App, die WhatsApp-Sprachnachrichten über die Teilen-Funktion entgegennimmt und
**vollständig offline** auf dem Gerät transkribiert (whisper.cpp). Keine Cloud, kein
Tracking, kein Netzwerk außer dem einmaligen Modelldownload und der Update-Prüfung über
GitHub.

## Funktionen

- Teilen-Ziel für `audio/*`: schlankes Bottom-Sheet-Overlay, eine Nachricht pro Vorgang
- Transkription on-device mit zwei Engines: whisper.cpp (*small* als Standard, *base* als
  Schnell-Option, *large-v3-turbo* als Genauigkeits-Option für Deutsch) und NVIDIA
  Parakeet TDT 0.6B v3 für Tempo und Genauigkeit; im Onboarding wahlweise *small* oder
  *Parakeet V3* als Startmodell, *base* zusätzlich, *large-v3-turbo* in den Einstellungen;
  Spracherkennung automatisch oder Deutsch (Parakeet erkennt die Sprache selbst)
- Live-Vorschau: bei Whisper wächst das Transkript in überlappenden 10-Sekunden-Fenstern
  mit, der fertige Text entsteht aus denselben Fenstern, springt am Ende nicht um und
  bereinigt doppelte Wörter und falsche Satzzeichen an den Fenstergrenzen; Parakeet rechnet
  in 30-Sekunden-Fenstern mit 2 s Überlappung (ohne Whispers festes 30-s-Padding) und meldet
  nach jedem Fenster Fortschritt und den gewachsenen Text
- Modell je Nachricht in der Detailansicht wählbar – ein fehlendes Modell wird dort direkt
  heruntergeladen, danach startet die Transkription von selbst
- Inkognito-Player für die lokale Audiodatei (WhatsApp erhält keine Wiedergabe-Info)
- Verlauf mit Volltextsuche (FTS), Labels, Kopieren, Teilen, Löschen
- Aufbewahrungsfristen für Audio und Transkript, tägliche Bereinigung
- Benachrichtigungen für Download- und Transkriptionsfortschritt; ein eigener
  Onboarding-Schritt erklärt vor der Systemabfrage, wofür sie gebraucht werden und dass die
  App auch ohne sie funktioniert
- In-App-Update über GitHub: stiller Check beim Start (höchstens täglich), Dialog mit
  Versionshinweis, Download in der App und Übergabe an den Android-Installer
- Dunkles Theme als Standard, helles Theme optional
- Optionale App-Sperre (Biometrie; Ein- und Ausschalten bestätigen, nach jeder Rückkehr aus
  dem Hintergrund erneut entsperren) und Bildschirmfoto-Schutz

## Tech-Stack

Kotlin · Jetpack Compose (Material 3) · Room (FTS4) · Hilt · DataStore · Media3
(ExoPlayer) · WorkManager · whisper.cpp über JNI (Whisper- und Parakeet-API) · minSdk 26, targetSdk 37,
Release-ABI `arm64-v8a` (Debug zusätzlich `x86_64` für Emulator-Tests).

## Architektur

```
app/src/main/java/dev/fynnjs/transcriber/
├── data/         Room, DataStore, Repositories, Download-Worker, Cleanup-Worker
├── domain/       Modelle, Repository-Schnittstellen, Use Cases
├── audio/        Opus→PCM-Decoder, Resampling, Player-Controller
├── whisper/      Kotlin-Wrapper um die Whisper-JNI-Brücke
├── parakeet/     Kotlin-Wrapper um die Parakeet-JNI-Brücke
├── speech/       Engine-Auswahl, gemeinsame Typen, Fensterplanung und Text-Merge
├── service/      Foreground-Service und Transkriptions-Warteschlange
├── ui/           Theme, Komponenten, Screens (Verlauf, Detail, Einstellungen, Overlay)
└── di/           Hilt-Module
app/src/main/cpp/ CMake + JNI-Brücke zu third_party/whisper.cpp
```

Ablauf: `ShareReceiverActivity` kopiert den Stream in den app-privaten Speicher, berechnet
den SHA-256 (Duplikaterkennung), legt einen `HistoryEntry` an und startet den
`TranscriptionService`. Der Service dekodiert nach 16 kHz mono Float-PCM und übergibt es an
die Engine des gewählten Modells: Whisper rechnet in überlappenden Fenstern (kurze Nachrichten
in einem Durchgang) mit whisper.cpp' eigenem 30-s-Encoder-Kontext, Parakeet rechnet in
30-s-Fenstern mit 2 s Überlappung ohne festes Padding. Fortschritt, Live-Vorschau und Ergebnis landen in Room, das
Overlay beobachtet den Eintrag. Beim Wechsel zwischen den Engines wird das jeweils andere
Modell entladen, damit nie zwei große Modelle gleichzeitig im Speicher liegen.

Details zu Farben, Typografie und Komponenten: [docs/Design_System.md](docs/Design_System.md).

## Build

Voraussetzungen: JDK 17+, Android SDK 37, NDK 28.2, CMake 3.22. Gradle 9.8.0 kommt
über den Wrapper, muss also nicht separat installiert werden.

```bash
git submodule update --init --recursive
./gradlew :app:assembleDebug          # Debug (arm64-v8a + x86_64)
./gradlew :app:assembleRelease        # Release (arm64-v8a, R8)
./gradlew :app:assembleRelease -PversionName=1.2.3   # Version wie im Release
./gradlew test                        # Unit-Tests
./gradlew connectedDebugAndroidTest   # Instrumented-Tests (Gerät/Emulator)
```

`SpeechModelComparisonTest` transkribiert eine deutsche Testansage mit allen installierten
Modellen, schreibt Laufzeit und Text je Modell nach `adb logcat -s WhisperCompare` und in
`model-comparison.txt` im externen App-Ordner; fehlt ein Modell, wird der Lauf übersprungen.
Die Laufzeiten eines Emulators sind kein Geräte-Benchmark.

Der arm64-Build nutzt die Android-CPU-Backends von ggml: Statt die App auf eine
`-march`-Baseline festzulegen, entsteht pro ARM-Feature-Level eine eigene
Backend-Bibliothek (armv8.0 bis armv9.2 mit dotprod, fp16, i8mm, SVE/SME), und
`whisper_jni.cpp` lädt beim ersten Modell-Load die passende Variante. Aktuelle Geräte
profitieren so von den SIMD-Pfaden, ohne dass ältere arm64-Geräte eine höhere Baseline
brauchen. Die Backends werden per Pfad geöffnet, deshalb muss
`jniLibs.useLegacyPackaging` aktiv bleiben; die x86_64-Debug-ABI bleibt statisch.

`local.properties` mit `sdk.dir` wird nicht eingecheckt. Auch
`gradle/gradle-daemon-jvm.properties` bleibt lokal (ignoriert); der Gradle-Daemon nutzt die
installierte JDK ≥ 17. Der Release-Keystore liegt ausschließlich lokal bzw. in sicheren
CI-Secrets.

## Modelle

Die quantisierten ggml-Modelle werden beim ersten Start aus den offiziellen
Hugging-Face-Repositories von whisper.cpp bzw. ggml-org geladen und per SHA-256 geprüft:

| Modell | Datei | Größe | SHA-256 |
| --- | --- | --- | --- |
| base | `ggml-base-q5_1.bin` | 59.707.625 B | `422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898` |
| small | `ggml-small-q5_1.bin` | 190.085.487 B | `ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb` |
| large-v3-turbo | `ggml-large-v3-turbo-q5_0.bin` | 574.041.195 B | `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2` |
| parakeet-v3 | `ggml-parakeet-tdt-0.6b-v3-q8_0.bin` | 668.757.119 B | `4d64e9e96c2792186d072fde0034df0ad670cf680a2f53069052ead827fd600e` |

Vor jedem Download prüft der Worker den freien Speicher und meldet fehlenden Platz als eigenen
Fehler; gleichzeitig gestartete Downloads (etwa *small* und *base* im Onboarding) legen den
Modellordner kollisionsfrei an.

*large-v3-turbo* ist eine optionale Zusatzvariante im selben Download- und Auswahl-Fluss:
multilinguales large-v3 mit destilliertem 4-Schichten-Decoder, deutlich genaueres Deutsch als
*small*, aber rund dreimal so groß und spürbar rechenintensiver. Der Standard bleibt *small*,
damit niemand ungefragt 548 MB lädt; *large-v3-turbo* wird nur nach ausdrücklichem Tippen in
den Einstellungen geladen.

*Parakeet V3* ist die zweite Engine: NVIDIA Parakeet TDT 0.6B v3, als GGUF vom
ggml-org-Projekt konvertiert und mit derselben sha256-Prüfung geladen. Das Modell deckt 25
europäische Sprachen inklusive Deutsch ab, erkennt die Sprache selbst, liefert Interpunktion
und Großschreibung. Statt Whispers festem 30-s-Padding enkodiert es nur die tatsächlich
übergebene Fensterlänge, weshalb die 30-s-Fenster mit 2 s Überlappung kaum Zusatzkosten haben.
Es ist damit der Kompromiss aus Tempo und Genauigkeit, braucht aber
mit 638 MB den meisten Speicher. Wie *large-v3-turbo* wird es nur nach ausdrücklichem Tippen
geladen; die Sprachwahl in den Einstellungen gilt nur für Whisper. Die Gewichte stehen unter
CC BY 4.0, die Namensnennung zeigt die App in den Einstellungen.

**Encoder-Kontext bleibt bei whisper.cpp' Standard (`audio_ctx = 0`, volle 30 s).** Das gilt
für die Whisper-Modelle; Parakeet skaliert seinen Kontext mit der Eingabe. Eine frühere
Tempo-Optimierung kürzte den Encoder-Kontext auf die Länge der jeweiligen Datei. Auf
whisper.cpp 1.9.5 liefert das lückenhafte oder halluzinierte Transkripte („… - The - …“,
leere sehr kurze Nachrichten), sobald sich der Encoder-Kontext zwischen zwei Aufrufen auf
derselben Modell-Instanz ändert – und das tun sowohl die Spracherkennung als auch die
überlappenden Fenster. Die Optimierung ist deshalb zurückgenommen: Jede Kombination aus Modell
(*small*, *base*, *large-v3-turbo*) und Spracheinstellung (Auto, Deutsch) läuft mit dem vollen
Kontext. Kurze Nachrichten zahlen damit die Encoder-Rechnung von 30 s Audio; eine sichere
Verkürzung bräuchte einen eigenen Kontext pro Kontextwert oder einen Fix in whisper.cpp.

Ob ein Modell bereit ist, entscheidet die Datei auf dem Gerät – nicht der letzte
WorkManager-Eintrag. WorkManager behält die Einträge abgelöster Downloads, deshalb werden alte
Fehlschläge ignoriert, sobald eine spätere Version des Downloads erfolgreich war. Das Onboarding
erscheint nur noch, wenn **kein** Modell bereit ist; ein gelöschtes Standardmodell schickt
bestehende Nutzer nicht mehr zurück auf den Einführungsbildschirm.

Modelle gehören nie ins Repository (`*.bin` ist ignoriert).

## Releases und Updates

Releases entstehen lokal – ein Tag-Push startet keinen Workflow mehr:

```bash
./gradlew :app:assembleRelease -PversionName=X.Y.Z
cp app/build/outputs/apk/release/app-release.apk transcriber-X.Y.Z-arm64-v8a.apk
gh release create vX.Y.Z transcriber-X.Y.Z-arm64-v8a.apk \
  --title "Transcriber X.Y.Z" --generate-notes
```

Die Version bestimmt `versionName` und `versionCode` (`1.2.3` → 10203).

Alternativ lässt sich `.github/workflows/release.yml` manuell starten (Actions → Release →
Run workflow, Branch `main`, Versionseingabe): Er prüft das Versionsformat, läuft die
Unit-Tests, baut die signierte APK und veröffentlicht sie am ausgewählten Commit.

Der Workflow braucht die Repository-Secrets `RELEASE_KEYSTORE_BASE64`,
`RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` und `RELEASE_KEY_PASSWORD`. Fehlt eines, bricht
der Job ab, statt eine unsignierte APK zu veröffentlichen; die Signing-Dateien werden im
Anschluss wieder gelöscht.

Die App prüft beim Start höchstens einmal pro Tag
`api.github.com/repos/FynnJS/Transcriber/releases/latest` und bietet eine neuere Version als
Dialog an. Nach Bestätigung lädt sie die APK in den Cache, prüft Paketname und Signatur gegen
die installierte App und übergibt sie an den Android-Installer. „Später“ blendet die
tägliche Erinnerung für diese Version aus; die manuelle Suche in den Einstellungen ignoriert
das Tagesintervall und bietet sie weiterhin an. Updates greifen nur in der Release-Variante,
weil Debug-Builds eine eigene Application-ID haben.

## Branch-Workflow

- `develop` ist der Standard-Branch, `main` ist geschützt (nur Pull Requests).
- Feature-Branches `feature/<name>` von `develop`, Merge per PR nach `develop`.
- Release: PR von `develop` nach `main`, Tag `vX.Y.Z` und lokaler Release-Build.
- Commit-Nachrichten: Conventional Commits, **auf Englisch**, Stichpunkte im Body,
  z. B. `feat(settings): Add audio retention selection`.
- Commits nur nach ausdrücklicher Bestätigung von FynnJS oder wenn Tests die Änderung und
  ihre Funktionalität vollständig bestätigen.
- Nur als FynnJS, ohne Co-Author-Zeilen oder „Generated with …“-Fußzeilen.
- Änderungen sinnvoll gesplittet committen: ein Commit pro eigenständiger Änderung.

## Dokumentation

`README.md`, `AGENTS.md` und alle Dateien in `docs/` beschreiben immer den aktuellen Stand
von `develop` und werden bei jeder Änderung im selben Commit mitgepflegt. Die
Doku-Pflege ist Pflicht, nicht optional.

## Datenschutz

Alle Audiodaten und Transkripte bleiben im app-privaten Speicher. `INTERNET` wird nur für
den Modelldownload und den Update-Check samt APK-Download von den eigenen GitHub-Releases
verwendet. Keine Analyse-, Werbe- oder Crash-SDKs. `allowBackup` ist deaktiviert, Datenbank
und Audioordner sind von Backup und Geräteübertragung ausgeschlossen.

Die optionale App-Sperre schützt ausschließlich den Verlauf samt Detailansicht und
Einstellungen. Das Teilen-Overlay (`ShareReceiverActivity`) bleibt bewusst ungeschützt,
damit eine geteilte Nachricht ohne zusätzliche Hürde transkribiert werden kann.
