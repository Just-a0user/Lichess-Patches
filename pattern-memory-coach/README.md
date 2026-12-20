# ChessCoach Patches

Morphe-Patch-Bundle für die Chess.com-Android-App (`com.chess`): **Pattern Memory Coach**, eine Analyse nach der Partie, direkt in der App.

> **Status: Gerüst, nicht lauffähig.** Fingerprints, Layout-Namen und Versionsstrings sind noch Platzhalter (`FILL`). Siehe [TODO.md](TODO.md).

## Was es macht

Nach Spielende:

- Stockfish bewertet jeden Zug
- Jeder Zug wird nach Centipawn-Loss (CPL) klassifiziert
- Taktische Motive werden erkannt (hängende Figur, Gabel, Fesselung, Spieß)
- Wiederkehrende Fehler werden über viele Partien gezählt (**Pattern Memory**)

## Was es NICHT macht

- Keine Hilfe während einer laufenden Partie
- Kein Eingriff in die Zugauswahl
- Der einzige Hook ist **nach** Spielende (`gameOverFingerprint`)

Funktional vergleichbar mit Chess.coms eigener Spielanalyse.

## Architektur

| Teil | Datei | Aufgabe |
|---|---|---|
| Patch | `patches/.../coach/CoachPatch.kt` | Bytecode-Hook per Fingerprint am Spielende |
| Resource-Patch | `patches/.../coach/CoachResourcePatch.kt` | Coach-Button, Manifest-Eintrag der Activity |
| Extension | `extensions/.../CoachExtension.kt` | Einstieg `onGameEnd` / `openCoachTab` |
| Extension | `StockfishAnalyzer.kt` | UCI-Logik (noch offen) |
| Extension | `PatternMemoryDb.kt` | SQLite (noch offen) |
| Extension | `CoachReportActivity.kt` | Report-UI (noch offen) |

## Datenmodell

- `games(game_id, user_id, pgn, date, time_control, result, platform)`
- `moves(move_id, game_id, move_number, fen_before, move_san, eval_before, eval_after, cpl, classification, detected_motif, phase)`
- `user_patterns(user_id, motif_type, phase, occurrence_count, first_seen_date, last_seen_date, trend, example_game_ids)`

## Klassifikation (CPL)

| CPL | Klasse |
|---|---|
| < 10 | Best / Excellent |
| 10–50 | Good |
| 50–100 | Inaccuracy |
| 100–300 | Mistake |
| > 300 | Blunder |

Ein Zug, der in ein Matt führt, ist immer ein Blunder. Stockfish-Evals sind aus Sicht der Seite am Zug und müssen vor der CPL-Berechnung auf Weiß umgerechnet werden.

## Motiv-Erkennung

Hybrid: deterministische Geometrie- und Engine-Checks liefern die gespeicherten Zähler. Ein LLM formuliert höchstens Texte aus strukturierten Daten, nie auf dem rohen Brett.

## Technische Hinweise

- Stockfish als `libstockfish.so` in `lib/arm64-v8a`, Start aus `nativeLibraryDir`. Nicht aus `filesDir` (dort ist Ausführen auf modernem Android blockiert). Prüfen, ob das Manifest `extractNativeLibs=false` setzt.
- `CoachReportActivity` muss im Manifest registriert werden (Resource-Patch).
- Die Extension hat keinen `Context`: über `ActivityThread.currentApplication()` holen oder vom Hook übergeben.
- Morphe-API-Namen im Gerüst sind ungeprüft, gegen das aktuelle `morphe-patches-template` abgleichen.
- Stack: `chesslib` (`com.github.bhlangonijr`) für SAN/FEN, `SQLiteOpenHelper` statt Room.

## Build

Noch nicht lauffähig. Geplant: Template-Setup wie bei Morphe-Patches, `./gradlew build`, danach Patchen der selbst beschafften APK.

## Rechtliches

- Chess.coms Nutzungsbedingungen verbieten die Modifikation des Clients. Das Konto kann eingeschränkt oder gesperrt werden. Eine lokale Engine in einem modifizierten Client kann zusätzlich Fair-Play-Prüfungen auslösen.
- Fingerprints brechen mit jedem App-Update.
- Gepatchte APKs nicht verteilen.
- Der Bundle-Name enthält bewusst nicht "Morphe" (GPLv3 §7c).
- Nutzung auf eigene Verantwortung. Lizenz: noch offen.
