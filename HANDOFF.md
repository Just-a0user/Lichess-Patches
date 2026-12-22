# Session-Handoff: Pattern Memory Coach (Chess.com Morphe-Patch)

Stand: 22.12.2026 · Repo-Stand: `main` @ `83f88d5`.

## Nutzer
- Schreibt lockeres Deutsch auf dem Handy: kurze Antworten, keine Textwände, auf Deutsch antworten.
- ~550 Elo auf Chess.com. Will einen Coach IN der gepatchten Chess.com-App.
- Wurde 2x vor ToS-/Ban-Risiko gewarnt, will es trotzdem. NICHT erneut diskutieren. Disclaimer bleibt im README (Fair-Play-Abschnitt).

## Projekt
- Repo: `Just-a0user/Lichess-Patches` (Kopie von quwi26/Quwis-Patches, GPL-3.0), Morphe-Patch-Bundle für Chess.com Android (`com.chess`). Branch `main`.
- Fertiges Bundle: https://github.com/Just-a0user/Lichess-Patches/releases/download/latest-build/ChessCoach-Patches.mpp (GitHub Actions baut bei jedem Push auf main; Bundle-Name darf nicht "Morphe" enthalten).
- Regeln: Coach nur NACH der Partie, nie Live-Hilfe, kein Hook während einer laufenden Partie.

## Fertig (auf main, CI grün)
- Eigener Patch "Pattern Memory Coach", abhängig von Settings-, Stockfish-, Lichess-Puzzles-Patch.
- Auto-Analyse nicht analysierter Partien mit Stockfish (Handy oder PC), Partien über Chess.com-PubAPI, lokal gespeichert (`pattern_memory_games.json`).
- Volle Einstellungsseite (Partienanzahl per Eingabe 1–500, Zeitkontrollen, gewertet, Engine, Tiefe, Threads, Hash, Strenge, Bericht, Puzzle-Anzahl, Trendfenster, WLAN/Laden, Daten löschen).
- Coach-Puzzles als Kachel "Meine Fehler-Puzzles" im Taktikaufgaben-Menü, lösbar auf Chess.com's echtem Brett.
- Stimme nach Coach-Puzzles (Android `TextToSpeech`, Deutsch), wählbar welche Zugarten erklärt werden.
- README aufgeräumt. Lokaler Check `PatternMemoryCheck` ALL OK.

## Offen
1. **Open-Source-TTS (aktuelle Anfrage, noch KEIN Code).** Plan:
   - sherpa-onnx (Apache-2.0) + Piper-Stimme Deutsch (z. B. `vits-piper-de_DE-thorsten-medium`, ~63 MB, MIT).
   - Native Libs (`libsherpa-onnx-jni.so`, `libonnxruntime.so`) beim Patchen nach `lib/<abi>/` legen, wie `patches/.../stockfish/StockfishPatch.kt` (Download, Cache, sha256, Mirror, ABI-Erkennung).
   - Java-Binding im Paket `com.k2fsa.sherpa.onnx` (Extension-Modul ist Java, kein Kotlin): `Tts.kt` der zur Lib passenden Version nach Java portieren. Klassen- und Feldnamen müssen zur JNI-Lib passen.
   - Modell zur Laufzeit laden (Fortschritt in den Coach-Einstellungen), Wiedergabe über `AudioTrack` aus Float-PCM, Fallback auf Handy-TTS. Einbau in `CoachVoice.java`.
   - Stolperstein: Modelle und Android-Libs liegen als `.tar.bz2` (Android hat kein bz2). Idee: eigener CI-Workflow, der Libs und Modell (inkl. `espeak-ng-data`) einmal lädt und als Einzeldateien/zip in ein eigenes Release (z. B. `tts-assets`) hochlädt. Echte Dateinamen und Größen vorher im sherpa-onnx-Release prüfen. espeak-ng-data ist GPL, passt zum GPL-3.0-Repo.
   - Zuletzt ging `gh api repos/k2-fsa/sherpa-onnx/...` nicht (403, Repo nicht freigeschaltet): vorher `add_repo` (read) oder Web nutzen. Bash hatte kein freies Netz; `gh api` (REST) geht, `gh release` (GraphQL) nicht.
   - Dem Nutzer ehrlich sagen: Laufzeit nicht testbar. Vorher kurz ankündigen: ca. +20 MB Libs in der App, ~60 MB Stimme einmalig.
   - Danach: README, push, CI abwarten, neues `.mpp` schicken.
2. **Coach-Eintrag im "Anschauen"-Tab:** blockiert ohne den Chess.com-APK-Code. Nur angehen, wenn der Nutzer die APK schickt.
3. **Stimme in Chess.com's eigener Partieanalyse (Katzen-Sprechblasen):** blind nicht machbar (Compose-UI, kein Hook für den aktuellen Zug).

## Bekannte Grenzen
- Auf dem Gerät nicht von mir geprüft: Puzzle-Kachel, Coach-Session, Stimme, echtes Partien-Laden.
- Coach-Puzzles haben genau eine Lösung (Setup-Zug + bester Zug); gleichwertige Alternativzüge zählen als falsch.
- Toast "Loading explanation engine…" kommt aus dem bestehenden Quwi-Patch (`LocalAnalysisFlow.java:443`), nicht vom Coach.

## Wichtige Dateien (`E` = `extensions/chesscom/src/main/java/app/noam/extension/chesscom`)
- Patch: `patches/src/main/kotlin/app/noam/patches/chesscom/patternmemory/PatternMemoryPatch.kt`
- `E/patternmemory/` (CoachSettings, CoachStore, GameFetcher, PatternMiner, PatternMemoryScreen, CoachVoice)
- `E/gamereview/CoachAnalyzer.java`, `CoachBridge.java`, `LichessMath.java`
- `E/lichesspuzzle/CoachPuzzleQueue.java`, `LichessPuzzles.java`
- `E/settings/SettingsScreen.java` (`renderPatternMemory()`), `E/Features.java`
- Test: `extensions/chesscom/src/test/java/.../patternmemory/PatternMemoryCheck.java`
- CI: `.github/workflows/build.yml`

## Nächster Schritt
TTS umsetzen (Punkt 1), dann README, push, CI abwarten, neues `.mpp` schicken.
