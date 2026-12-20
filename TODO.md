# TODO

In Reihenfolge:

1. [x] GitHub-Schreibzugriff
2. [ ] **Fingerprints**: APK holen (APKMirror oder vom Gerät), `apktool d`, smali nach `game_over` / `GameOver` / `pgn` durchsuchen, Opcode-Muster und String-Anker extrahieren. Alle `FILL`-Marker ersetzen: Fingerprints, Layout-Dateiname, Insert-Point-Anker, Versionsstring in `@CompatiblePackage`, PGN-Feldname.
3. [ ] `StockfishAnalyzer.analyzeGame()`: PGN → SAN-Liste → FEN pro Ply → UCI `position fen` / `go depth N` → `score cp/mate` parsen → CPL → Klassifikation (Hintergrund-Thread). Evals auf Weiß-Sicht umrechnen.
4. [ ] `PatternMemoryDb` (SQLiteOpenHelper)
5. [ ] `CoachReportActivity` (UI) plus Manifest-Eintrag
6. [ ] Geometrie-Checks: Gabel, Fesselung, Spieß, hängende Figur
7. [ ] Morphe-API-Namen gegen aktuelles `morphe-patches-template` prüfen
8. [ ] Lizenz festlegen
9. [ ] Optional: externe PubAPI-Version als Fallback, falls der Patch pro Update bricht
