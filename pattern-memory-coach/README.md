# Pattern Memory Coach

Analyse **nach** der Partie. Keine Hilfe in laufenden Partien, kein Eingriff in die Zugauswahl.

## Stand

Der Coach ist jetzt in die übernommenen Patches eingebaut und nutzt deren Game Review. Das alte Gerüst in diesem Ordner (`patches/`, `extension/`) ist überholt und bleibt nur als Notiz. Es braucht keine eigenen Fingerprints und keinen eigenen Stockfish, weil die gespeicherten Reviews schon alles enthalten.

Code: `extensions/chesscom/src/main/java/app/noam/extension/chesscom/patternmemory/`

| Datei | Aufgabe |
|---|---|
| `Motifs.java` | Warum war der Zug schlecht? Matt verpasst/zugelassen, Figur eingestellt, Drohung ignoriert, Gewinn verpasst, Gabel, Fesselung, Spieß, sonst Phase |
| `PatternMiner.java` | Muster über alle Partien (Motiv × Phase, Trend letzte 10 Partien), Eröffnungsstatistik, Puzzles |
| `FenReplay.java` | Stellung vor jedem Zug aus der Zugliste |
| `Texts.java` | Erklärtexte (Deutsch), gefüllt aus den gefundenen Fakten |
| `PatternMemoryScreen.java` | Dialog: Report und Puzzles |
| `gamereview/CoachBridge.java` | liest gespeicherte Reviews als einfache Daten |

Aufruf: Einstellungen → Game Review → **Pattern Memory Coach**.

## So funktioniert es

1. Du lässt Partien im Game Review mit Stockfish analysieren (Handy oder Computer). Die Reviews werden gespeichert.
2. Der Coach liest alle gespeicherten Reviews. Dein Name ist der, der in den meisten Partien vorkommt.
3. Jeder Fehler (Ungenauigkeit, Fehler, Patzer laut Review) wird mit Brettgeometrie und statischem Abtausch einem Motiv zugeordnet. Kein Sprachmodell, nur Regeln.
4. Aus Fehlern und Patzern mit bekanntem besten Zug werden Puzzles: Stellung vor dem Fehler, Lösung ist der Engine-Zug, dazu eine Erklärung.

## Getestet / nicht getestet

- Getestet (reines Java, `extensions/chesscom/src/test/.../PatternMemoryCheck.java`): Motiv-Erkennung auf Teststellungen, FEN-Nachspielen, Muster, Puzzles, Eröffnungsstatistik.
- **Nicht getestet:** Android-Teile (`PatternMemoryScreen`, `CoachBridge`, Einbau in `SettingsScreen`), weil hier kein Android SDK zum Kompilieren da war. Noch nicht auf einem Gerät gelaufen.
- Annahmen: Partien starten aus der Standardstellung; die gespeicherten Züge (`sans`) sind Koordinaten-Züge wie `e2e4`.

## Offen

- Kompilieren und auf dem Gerät ausprobieren.
- Alte Partien per Chess.com-PubAPI laden und analysieren lassen (heute zählen nur Partien mit gespeichertem Review).
- Puzzles auf einem echten Brett lösen statt Text-Brett.
- Motiv-Regeln gegen echte Partien feintunen.
