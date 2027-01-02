# Session-Handoff: Pattern Memory Coach (Chess.com Morphe-Patch)

Stand: 02.01.2027 · Version 1.31.0 auf `main`.

## Nutzer
- Schreibt lockeres Deutsch auf dem Handy: kurze Antworten, keine Textwände, auf Deutsch antworten.
- ~550 Elo auf Chess.com. Will einen Coach IN der gepatchten Chess.com-App.
- Wurde 2x vor ToS-/Ban-Risiko gewarnt, will es trotzdem. NICHT erneut diskutieren. Disclaimer bleibt im README (Fair-Play-Abschnitt).

## Projekt
- Repo: `Just-a0user/Lichess-Patches` (Kopie von quwi26/Quwis-Patches, GPL-3.0), Morphe-Patch-Bundle für Chess.com Android (`com.chess`). Branch `main`.
- Fertiges Bundle: https://github.com/Just-a0user/Lichess-Patches/releases/download/latest-build/ChessCoach-Patches.mpp (GitHub Actions baut bei jedem Push auf main; Bundle-Name darf nicht "Morphe" enthalten).
- Als Quelle in Morphe Manager: https://morphe.software/add-source?github=Just-a0user/Lichess-Patches. `tools/release.py` und `build.yml` machen bei jeder Änderung an `patches/` oder `extensions/` auf main ein Release `vX.Y.Z` und schreiben `patches-bundle.json`. Ist die Version schon vergeben, zählt der Build sie selbst hoch und committet das auf main: vor der Arbeit also `git fetch` und main einmergen.
- Regeln: Coach nur NACH der Partie, nie Live-Hilfe, kein Hook während einer laufenden Partie.

## Fertig (auf main, CI grün)
- Eigener Patch "Pattern Memory Coach", abhängig von Settings-, Stockfish-, Lichess-Puzzles- und Arrows-in-reviews-Patch.
- Auto-Analyse nicht analysierter Partien mit Stockfish (Handy oder PC), Partien über Chess.com-PubAPI, lokal gespeichert (`pattern_memory_games/`, eine Datei pro Partie; die alte `pattern_memory_games.json` wird beim ersten Laden aufgeteilt).
- Volle Einstellungsseite (Partienanzahl per Eingabe 1–500, Zeitkontrollen, gewertet, Engine, Tiefe, Threads, Hash, Strenge, Bericht, Puzzle-Anzahl, Trendfenster, WLAN/Laden, Daten löschen).
- Coach-Puzzles als Kachel "Meine Fehler-Puzzles" im Taktikaufgaben-Menü, lösbar auf Chess.com's echtem Brett.
- Stimme nach Coach-Puzzles, wählbar welche Zugarten erklärt werden.
- Open-Source-TTS (20.12.): Patch "Coach voice (Piper)" (`CoachVoicePatch.kt`) mit sherpa-onnx v2.0.4 + Piper Thorsten (medium), Java-Binding in `com/k2fsa/sherpa/onnx`, `PiperVoice.java`, Fallback auf Handy-TTS, Einstellungen für Engine und Tempo. Paket `coach-voice.zip` (130 MB) liegt im Release `voice-assets` (Workflow `voice-package.yml`, Skript `tools/build_voice_zip.py`, SHA-256 im Patch gepinnt).
- Eröffnungs-Repertoire im Bericht und Trainer-Wahl (Alles / Eröffnungen / Fehler).
- 1.18.0 (22.12.): Nacht-Analyse ohne Limit (`Overnight*`, `HeatGuard`), DVD-Bildschirmschoner (`Bounce`), eigenes Brett (`BoardView`, `PuzzleScreen`), Puzzle-Raster (`PuzzleGridScreen`), Wiederholung 1/3/7 Tage, "Deine Partien" mit Genauigkeit (`GamesScreen`), Name aus der App (`CoachUser`), strategische Gründe (`Strategy`, `Explainer`), "Warum?" in der Partieanalyse (`ReviewCoach`, `ExplainScreen`), Genauigkeit im Spielverlauf (`Accuracies`, `Printed`), Einstellungen im Chess.com-Stil (`CoachStyle`, `German`).
- README aufgeräumt. Lokaler Check `PatternMemoryCheck` ALL OK.

- 1.19.0 (22.12.): Tagesplan (`DayPlan`, `Practice`, `DayScreen`, `DayReminder`), Drohungen (`Threats`), Weiterspielen (`WonGames`, `PlayOnScreen`), Eröffnungs-Trainer (`Repertoire`, `OpeningScreen`), Wochenbericht und Gegner-Muster (`Week`, `Habits`, `InsightScreen`), Sicherung (`Backup`), Züge in Worten (`Texts.move`), Stimme satzweise.
- 1.20.0 (22.12.): Filter "nur wiederholte Fehler" je Zeitkontrolle (`Repeated`), "Warum?" analysiert unbekannte Partien sofort (`GameReviewExtension.noteReview` → `CoachBridge.requestedGame` → `ReviewCoach`), Diagnose für die Genauigkeit (`Accuracies.diagnosis`).

- 1.20.1 (22.12.): Umbenannt von "Quwi's Patches" in "Sigma Patches". Autorennennung, altes Changelog und die Klon-Paketendung `com.chess.quwi` bleiben absichtlich.
- 1.21.0 (23.12.): Bericht mit Tabs (`ReportScreen`, `CoachUi.tabs`), kurze Erklärungen mit "Mehr dazu" (`Explainer.brief`, `CoachUi.shorten`), Matt-Training (`Mates`, `Puzzle.mate`), "Ist alles gedeckt?" (`Loose`, `LooseScreen`), Endspiele (`Endgames` über `PlayOnScreen`; feste Stellungen mit Stockfish auf Gewinn geprüft), Fortschritt (`Progress`, `LineChart`).
- 1.22.0 (23.12.): Piper durch Supertonic 3 ersetzt (`OwnVoice`, `VoiceModel`, Paket `coach-voice-2.zip`; `coach-voice.zip` bleibt für alte Versionen liegen). Piper lief nie: sherpa-onnx ab 2.0 hat kein espeak-ng mehr. Felder werden für die Stimme ausgeschrieben (`CoachSpeech.squares`). Genauigkeit im Spielverlauf: vom Nutzer als funktionierend bestätigt.
- 1.23.0 (23.12.): Patch "Diagnostics" (standardmäßig aus, `diagnostics/`, `DiagnosticsPatch.kt`), Bericht über eigenes App-Icon "Sigma Diagnose".
- 1.23.1 (23.12.): Patch "Fix posts from notifications" (`PostLinks`, `PostLinksPatch.kt`). Ursache laut Diagnose-Bericht: `NotificationsActivity$openAlert` reicht `/member/…/activity/…` ohne Host an `FeatureWebViewActivity`/`WebViewFragment` weiter. Vom Nutzer bestätigt: Beiträge öffnen sich wieder.
- 1.24.0 (23.12.): Fazit nach der Partie (`Recap`, `RecapScreen`; Angebot durch `AfterGame`, erst wenn der Partie-Bildschirm `RealGameActivity` verlassen ist), "Rate den Zug" (`GuessScreen`), Abzeichen (`Badges`, `BadgesScreen`). Vorlesen: Der Nutzer meldete, dass es plötzlich stumm blieb. Aus dem Code abgeleitete Ursache, auf dem Gerät nicht nachgestellt: `AudioTrack.write` blockierte auf einer pausierten Spur und hielt damit alle späteren Texte auf. Jetzt nicht blockierend, mit Zeitlimits, neuem Versuch bei jedem Tippen auf Vorlesen und "Stimme:"-Zeilen im Diagnose-Bericht.
- 1.25.0 (23.12.): Erklärungen des Coaches stehen in Chess.coms eigener Sprechblase und im Explain-Bereich (`CeeExplanations.say`, `Explainer.bubble`; nur bei deutschem Handy und lokalen Analysen). "Warum?" liest nur noch vor; bei einer Analyse von Chess.com startet es die Seite neu mit Stockfish (`GameReview.reviewLocally`). Stimme wird beim Laden der Analyse vorbereitet (`CoachVoice.prepare`) und stoppt beim Verlassen der App (`Utils.ActivityTracker`). Genauigkeit nach manueller Analyse: Partienummer aus der Konfiguration oder über die Züge (`numberedLink`, `CoachBridge.recordUnlinked`), Startseite wird einmal neu aufgebaut (`Accuracies.refresh`). Auf dem Gerät ungeprüft.
- 1.26.0 (23.12.): Große Durchsicht mit vier Agenten. Neue Einrichtung und Einstellungen (`SetupPages`, `SettingsPages`, `SettingsViews`, `German`, `News`, `CoachDialog`, `CoachIcon`, `CoachStyle`), Lernplan (`LearnPlan`, `LearnScreen`), Selbsttest (`SelfTest`, `SelfTestScreen`, Nachweise in `Proof`), mehrere Stockfish nebeneinander mit je einem Thread (`EnginePool`, `EngineSetup`, `Cores`, `EngineTest`), Erklärungen aus der Engine-Zugfolge (`Line`, `Exchange`, `Motifs`, `Texts`), Tipps, Merken, Notizen, Teilen (`Hints`, `Kept`, `Sharing`, `Pgn`). CI führt jetzt alle `*Check.java` aus. GPU: bewusst nicht, Stockfish rechnet nur auf dem Prozessor. Auf dem Gerät ungeprüft.
- 1.27.0 (24.12.): Frage nach dem Analysierer kommt vor jeder Analyse (`ReviewChooser`; `review_always` ist nur noch der Favorit), Knopf "Wechseln" in der offenen Analyse. Das Brett spielt die Züge zum Vorlesen (`Walk` ordnet jedem Satz die Züge zu, `Narrator` hört auf den Satzanfang der Stimme, `BoardStage`; in der Partieanalyse `ReviewCoach.ReviewStage` auf dem dortigen Brett). Chess.coms eigenes Brett auf den Coach-Seiten (`AppBoard`, Stellungen aus `AppPositions`, Farben und Figuren über einen Haken in `ArrowsCorePatch.kt`); klappt es nicht, bleibt `BoardView`. Der Selbsttest-Bericht nennt dann den Grund und den Aufbau der Brett-Klassen. Nur mit einer Attrappe getestet, auf dem Gerät ungeprüft. Der Nutzer will ausdrücklich das echte Brett, kein nachgebautes.
- 1.28.0 (29.12.): Umbau nach einem Vergleich mit Lernstudien (nur aus Such-Auszügen, Zahlen unbestätigt). Vergleiche nur noch pro Zug und mit Zufallsprüfung (`Rates`), ein Tagesthema aus dem Lernplan (`CoachSettings.theme`, `DayPlan.THEME`), Denkroutine und ruhige Stellungen (`Think`, `Calm`, `PuzzleScreen.today`), eigene Züge nachfragen (`AskScreen`) und unbekannte Züge prüfen (`MoveCheck`, eigene Engine), Fehlerfamilien (`Family`), leichte Lichess-Puzzles (`Easy`, `EasyPuzzles`), Tipps zum Spielen (`PlayAdvice`), Wiederholung 1/3/7/21/60. Chess.com 4.10.40 experimentell: `Port.kt` lässt unpassende Patches weg, `Features.leftOut()` nennt sie im Selbsttest. Ohne APK gebaut, auf dem Gerät ungeprüft.
- 1.29.0 (30.12.): Lektionen (`Lessons`, `LessonScreen`; alle Züge mit Stockfish geprüft), Film (`Film`, `FilmScreen`), ab dem Fehler weiterspielen (`Replays`, `WeakPlay`, `PlayOnScreen`), Widget (`CoachWidget`, `Daily`; Layout und Empfänger legt `PatternMemoryPatch.kt` an, Tipp öffnet `MorpheSettingsActivity` mit `EXTRA_DAILY`), Gegner-Rückblick (`Rivals`, `RivalScreen`), Felder finden (`SquareDrill`, `SquareScreen`). Auf dem Gerät ungeprüft.
- 1.30.0 (02.01.): Knöpfe tun, was draufsteht. `PatternMemoryScreen.show` analysiert nicht mehr; `look` sucht neue Partien (`GameFetcher.fetch` mit `since`), `analyse(…, older, page)` rechnet erst auf Tippen. `CoachSettings.autoAnalyze()` heißt jetzt "Nach neuen Partien schauen". "Üben" aufgeräumt, Runden mit 10, kurze Runde mit 3, Lernplan im Fazit (`LearnPlan.Step.after`), `PuzzleScreen.turn` gegen das klemmende Brett, `Overnight.open` zeigt erst die Seite (`begin` startet). Brillant und Tricky: `MoveMarks`, `LocalAnalysisFlow.Offers` (Stockfish spielt das Schlagen mit Tiefe 13 durch). Chess.coms Regel für Tricky ist nicht bekannt; fehlt der App das Zeichen, steht es nur im Text des Coaches. Chess.com 4.10.40 weiter nur experimentell, ohne APK nicht geprüft. Auf dem Gerät ungeprüft.
- 1.30.1 (02.01.): Erster Gerätebericht von 4.10.40 (S25 FE, geklont als `com.chess.test`). Es passten nicht: AMOLED (`bgSurface` fehlt), Lichess Puzzles ("Solve Puzzles' screen"), Home (8 von 9 Abschnitten), Bottom Bar, Unlimited Game Review (Gast-Prüfung; damit fehlte die Auswahl des Analysierers). `Port.kt` hat jetzt `part` (Schritt darf einzeln fehlen) und `Needed` (sammelt alle unverzichtbaren Schritte in einer Meldung). Lichess Puzzles ist noch nicht portiert, die Meldung nennt jetzt die gefundenen Konstruktoren. Absturz beim Teilen im Klon: `CloneProvider`. Auf dem Gerät ungeprüft.
- 1.30.2 (02.01.): Zweiter Bericht von 4.10.40: AMOLED und Bottom Bar passen, Home bis auf einen Abschnitt, der Partieanalyse fehlte nur noch `GameReviewV2V0JFingerprint` (jetzt `part`, nach Form gesucht). `LocalAnalysisFlow.Played` liest die Partie notfalls selbst (PgnMoves, San, FenReplay). Laufzeitfehler der Analyse stehen über `Proof.failed` im Selbsttest. Lichess Puzzles: `NavigationDirections$j2(PathPuzzlesMode, int)`, die nächsten Schritte dort sind auf 4.10.40 noch nicht geprüft. Auf dem Gerät ungeprüft.
- 1.31.0 (02.01.): Opfer wieder brillant (Figur für zwei Bauern, Falle), Liste „Besondere Züge“ (`SpecialScreen`, `Marks`, `Highlights`), bekannte Partien werden nicht noch mal analysiert (auch nicht in der Partieanalyse bis „Standard“), Brett und Puzzle-Knopf für 4.10.40. Brett und Puzzles auf 4.10.40 ungeprüft.
- Offen: grauer Screen "Verification" auf dem Honor Magic 7 Lite, noch ohne Diagnose-Bericht (Nutzer kommt gerade nicht an die Logs). Keine Verifizierung umgehen.

## Offen
1. **1.29.0 auf dem Handy testen (Nutzer):** lässt es sich patchen, erscheint das Widget und öffnet es das Puzzle, laufen im Film Stimme und Züge zusammen, ist "Sehr leicht" leicht genug (`WeakPlay.SLACK`)?
1. **1.28.0 auf dem Handy testen (Nutzer):** Tagesplan, "Warum nicht …?", und ob 4.10.40 sich patchen lässt (Selbsttest: "Diese Chess.com-Version").
1. **Aus 1.27.0:** Zeigen die Coach-Seiten das echte Brett (sonst Selbsttest-Ergebnis schicken lassen), laufen die Züge passend zur Stimme, geht "Wechseln"?
1. **Älteres, noch ungeprüft:** zuerst den Selbsttest (Einstellungen → Hilfe) und den Stockfish-Test (Engine und Tiefe) laufen lassen und das Ergebnis schicken lassen. Dann vor allem Name aus der App, "Warum?" in der Leiste der Partieanalyse, Genauigkeit im Spielverlauf der Startseite, Nacht-Analyse im Hintergrund, Vorlesen nach dem Fix in 1.24.0, Fazit-Leiste nach einer Partie, Coach-Text in der Sprechblase, Genauigkeit nach manueller Analyse.
2. **Genauigkeit im Spielverlauf:** blind gebaut. In 1.18.0 und 1.19.0 ohne Wirkung auf dem Gerät. Ab 1.19.0 füllt `hookAccuracyModels` die Datenklassen der App; im Patch-Log steht "the accuracy goes into …", im App-Protokoll "Accuracy model: …". Zeigt die Liste nichts, im App-Protokoll nach "Game history entry:" suchen; dort stehen die echten Feldnamen für `Accuracies.fill`.
3. **Coach-Eintrag im "Anschauen"-Tab:** blockiert ohne den Chess.com-APK-Code. Nur angehen, wenn der Nutzer die APK schickt.

## Bekannte Grenzen
- Die Seiten liefen in Robolectric (Android 15), nicht auf einem echten Gerät. Hooks in Chess.coms Code sind ungetestet.
- Auf Chess.coms Brett hat ein Coach-Puzzle genau eine Lösung; Puzzles mit mehreren guten Zügen gibt es nur auf dem eigenen Brett.
- "Alle Partien ansehen" (volle Liste) bekommt keine lokale Genauigkeit, nur die Startseite und "Deine Partien".
- Toast "Loading explanation engine…" kommt aus dem übernommenen Patch von quwi26 (`LocalAnalysisFlow.java`), nicht vom Coach.

## Wichtige Dateien (`E` = `extensions/chesscom/src/main/java/app/noam/extension/chesscom`)
- Patch: `patches/src/main/kotlin/app/noam/patches/chesscom/patternmemory/PatternMemoryPatch.kt`
- `E/patternmemory/` (CoachSettings, CoachStore, GameFetcher, PatternMiner, PatternMemoryScreen, CoachVoice)
- `E/gamereview/CoachAnalyzer.java`, `CoachBridge.java`, `LichessMath.java`
- `E/lichesspuzzle/CoachPuzzleQueue.java`, `LichessPuzzles.java`
- `E/settings/` (SettingsScreen, SettingsPages, SetupPages), `E/Features.java`; `E/stockfish/` (EnginePool, EngineTest)
- Tests: `extensions/chesscom/src/test/java/**/*Check.java` (ohne Android, laufen in CI), Schachregeln gegen python-chess: `tools/chess_oracle.py`
- CI: `.github/workflows/build.yml`

## Nächster Schritt
Rückmeldung vom Gerätetest abwarten und Fehler fixen. Anschauen-Tab nur, falls der Nutzer die APK liefert.

## Umgebung
Kein Android SDK, Bash ohne freies Netz; gebaut wird in GitHub Actions. `gh api` (REST) geht, `gh release` (GraphQL) nicht. Vor Arbeitsbeginn immer `git fetch`, es arbeiten auch andere Sessions am Repo.
