package app.noam.extension.chesscom.patternmemory;

import java.util.Arrays;

/**
 * What the coach says about mistakes from real engine games. Every text here was checked against its position with
 * another chess library and Stockfish, so a changed one needs the same look before it is written down as right.
 */
public final class ExplainerCheck {
    private static int failures;

    /** The position before the opponent's move, that move, the engine's line after it, the move's number, the move, White's
        score before and after, the verdict, the line after the move; then the text for you and the one about an opponent. */
    static final String[][] GAMES = {
        {"6k1/3R4/3p1p2/3P4/1K5B/6NP/6P1/8 b - - 10 54|g8h8|g3f5 h8g8 f5h6 g8f8 h4f6 f8e8 "
            + "d7d8|108|d7d6|95.0|45.19|inaccuracy|h8g8 d6f6 g8h7 g3f5 h7h8 d5d6 h8g8 f5e3",
         "Hier gab es ein erzwungenes Matt, Turm schlägt d6 lässt es aus. Besser war Springer f5.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er hat ein Matt übersehen. Deine beste Antwort ist König "
            + "g8. Besser für ihn war Springer f5."},
        {"rnbqkb1r/pppppppp/7n/8/5P2/8/PPPPP1PP/RNBQKBNR w KQkq - 1 2|c2c4|e7e5 b1c3 e5f4 g1f3 g7g5 g2g3 f8g7 "
            + "g3f4|3|g7g6|-0.3|0.45|inaccuracy|e2e4 e7e6 b1c3 f7f5 e4e5 c7c5 g1f3 b7b6",
         "In der Eröffnung geht es um die Mitte. Ein Bauer auf e5 nimmt dem Gegner dort Felder und macht den "
            + "Weg für deine Figuren frei. Stark war Bauer e5. Im Zug danach fällt der Bauer auf f4. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf f4 gewinnen. Deine beste "
            + "Antwort ist Bauer e4. Der Zug nimmt sich Platz in der Mitte. Besser für ihn war Bauer e5."},
        {"r1b5/1p3kr1/p1p1p3/2Pp1p1p/PP1N3p/5P2/2B2K2/3R2R1 b - - 3 36|a8b8|g1g7 f7g7 f3f4 c8d7 d1g1 g7f6 "
            + "d4f3 h4h3|72|g1g2|2.41|-0.34|blunder|g7g2 f2g2 f5f4 c2b1 e6e5",
         "Der Gegner antwortet am besten mit Turm schlägt g2: Das tauscht den Turm auf g2 ab und gibt Schach. "
            + "Besser war Turm schlägt g7. Der Zug tauscht den Turm auf g7 ab und gibt Schach. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist Turm schlägt g2. Der Zug tauscht den "
            + "Turm auf g2 ab und gibt Schach. Besser für ihn war Turm schlägt g7."},
        {"8/8/8/p7/P1KP4/8/5k2/8 b - - 2 71|f2g1|d4d5 g1f2 c4b5 f2e2 b5a5 e2d3 d5d6 "
            + "d3c4|142|c4c3|36.17|7.25|inaccuracy|g1f2 c3c4 f2e3 d4d5 e3e4 d5d6 e4e5 d6d7",
         "Du hast einen Freibauern, den kein gegnerischer Bauer mehr aufhält. Jeder Schritt bindet Figuren "
            + "des Gegners, deshalb muss er laufen. Stark war Bauer d5. Zwei Züge später fällt der Bauer auf a5.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf a5 gewinnen. Deine beste "
            + "Antwort ist König f2. Der Zug bringt den König näher zur Mitte. Besser für ihn war Bauer d5."},
        {"r5r1/1b2kpbp/1p4p1/p2p4/P2Pp1Q1/4R3/BP1N1KP1/R7 w - - 0 22|d2f3|g8c8 f3e5 e7f8 g4d7 g7e5 d4e5 "
            + "b7c6|43|a8a6|5.46|7.98|inaccuracy|a1c1 g8c8 c1c8 b7c8 g4c8 a6a7 c8b8 a7d7",
         "Nach Turm a6 kommt Turm c1. Im Zug danach fällt dein Turm auf g8. Besser war Turm g8 nach c8. Der "
            + "Zug stellt den Turm auf eine offene Linie. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Turm auf g8. Deine beste Antwort "
            + "ist Turm c1. Der Zug stellt den Turm auf eine offene Linie. Besser für ihn war Turm g8 nach c8."},
        {"2r3r1/p4p2/p6p/2pp1k2/P4NPP/R5P1/1PP5/5K1R b - - 0 33|f5g4|f4d5 g8d8 d5e3 g4h5 h1h2 c5c4 h2f2 "
            + "c8b8|66|f1e2|6.05|4.63|inaccuracy|g8e8 e2f2 d5d4 a3f3 e8e3 f3e3 d4e3 f2g2",
         "Du konntest den Bauern auf d5 umsonst nehmen: Springer schlägt d5. Geh vor jedem Zug alle "
            + "Schlagzüge durch. Dein König läuft nach vorne, obwohl noch viele Figuren auf dem Brett sind. Dort "
            + "gibt ihm der Gegner Schach und gewinnt dabei Zeit. Bis zum Endspiel gehört der König hinter seine "
            + "Bauern. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf d5 gewinnen. Deine beste "
            + "Antwort ist Turm g8 nach e8. Der Zug gibt Schach. Besser für ihn war Springer schlägt d5."},
        {"r3kb1r/p2b1p2/p3pp2/7p/2Np4/1PP2PN1/1P3KPP/R6R b kq - 1 16|d4c3|b2c3 f8c5 f2e1 f6f5 a1a6 e8e7 a6a5 "
            + "c5b6|32|a1a5|-1.02|-3.21|blunder|c3b2 g3e4 d7b5 c4d6 f8d6 e4d6 e8e7 d6b5",
         "Der Gegner hat gerade auf c3 geschlagen, und du konntest zurückschlagen: b-Bauer schlägt c3. Hat "
            + "der Gegner geschlagen, schau zuerst, ob du zurückschlagen kannst. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Er konnte deinen Bauern auf c3 gewinnen. Deine beste Antwort "
            + "ist c-Bauer schlägt b2. Der Zug tauscht den Bauern auf b2 ab. Besser für ihn war b-Bauer schlägt c3."},
        {"1r2kb1r/p1p3pp/p2p1n2/4pQ2/2P1P2q/P6P/1P1P1PP1/RNB2RK1 w k - 1 11|g1h2|h4e4 f5e4 f6e4 b2b4 e4f6 "
            + "d2d3 d6d5 h2g1|21|e8f7|0.71|2.55|blunder|d2d3 g7g6 f5f3 h4h5 f3h5 f6h5 b2b4 a6a5",
         "Du konntest den Bauern auf e4 schlagen: Dame schlägt e4. Auch wenn der Gegner zurückschlägt, "
            + "bekommst du am Ende mehr, als du gibst. Wenn der König selbst zieht, darf er in dieser Partie nicht "
            + "mehr rochieren. Er bleibt in der Mitte stehen, wo sich die Linien zuerst öffnen, und deine Türme "
            + "finden schwer ins Spiel. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Er konnte deinen Bauern auf e4 gewinnen. Deine beste Antwort "
            + "ist Bauer d3. Der Zug deckt den Bauern auf e4. Besser für ihn war Dame schlägt e4."},
        {"4r3/5kp1/5p2/p7/Q6p/2N2P2/P1PP3K/3R4 w - - 2 30|a4c4|f7f8 c4h4 e8e5 h4c4 e5h5 h2g3 h5g5 "
            + "g3f2|59|f7g6|7.06|40.69|inaccuracy|d1g1 g6h7 c4h4 h7g8 h4f6 e8e7 f6e7",
         "Nach König g6 kommt Turm g1, und in den nächsten Zügen geht dein Turm auf e8 verloren. Besser war "
            + "König f8.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Turm auf e8. Deine beste Antwort "
            + "ist Turm g1. Der Zug gibt Schach. Besser für ihn war König f8."},
        {"4r3/5kp1/5p2/p7/2Q4p/2N2P2/P1PP3K/3R4 b - - 3 30|f7g6|d1g1 g6h7 c4h4 h7g8 h4f6 e8e7 "
            + "f6e7|60|h2g2|40.69|6.83|inaccuracy|e8h8 c3d5 h8h6 d5f4 g6h7 c2c3",
         "Stark war Turm g1, und in den nächsten Zügen geht der Turm auf e8 verloren.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Turm auf e8 gewinnen. Deine beste "
            + "Antwort ist Turm h8. Der Zug deckt den Bauern auf h4. Besser für ihn war Turm g1."},
        {"2b5/6pk/p1Pp3p/2n3q1/2p3P1/P4R2/3P2K1/2B4R b - - 1 30|c5a4|h1e1 g5c5 g2h2 c5c6 f3f7 "
            + "c8g4|60|c6c7|-4.44|-5.85|inaccuracy|g5g4 g2f2 a4c5 f3f8 c5d3 f2f1 d3c1",
         "Türme gehören auf Linien ohne Bauern: Von dort reichen sie bis ins Lager des Gegners. Nach Bauer c7 "
            + "kommt Dame schlägt g4, und in den nächsten Zügen geht dein Läufer auf c1 verloren. Besser war Turm "
            + "e1. Der Zug stellt den Turm auf eine offene Linie. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Läufer auf c1. Deine beste Antwort "
            + "ist Dame schlägt g4. Der Zug gewinnt den Bauern auf g4 und gibt Schach. Besser für ihn war Turm e1."},
        {"r2b4/1k1P4/7p/5p1P/4rP2/4P1p1/3K4/8 w - - 1 54|d2e1|a8a2 e1d1 e4e3 d1c1 "
            + "e3e1|107|a8a1|-96.0|-13.74|inaccuracy|e1d2 a1a2 d2c3 a2a3 c3b2 a3e3 b2b1 g3g2",
         "Hier gab es ein Matt in drei Zügen, Turm a1 lässt es aus. Besser war Turm a2.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er hat ein Matt übersehen. Deine beste Antwort ist König "
            + "d2. Der Zug deckt den Bauern auf e3. Besser für ihn war Turm a2."},
        {"rnb1kbnr/1pp1pppp/3q4/p7/4p3/1PN3P1/P1PPBP1P/R1BQK1NR w KQkq - 1 6|g3g4|e7e5 c1b2 d6g6 h2h4 h7h5 "
            + "c3b5 b8a6 g4g5|11|d6b6|-1.28|-0.47|inaccuracy|c1b2 e7e5 e2b5 c8d7 d1e2 a5a4 e2e4 g8f6",
         "Dein Bauer auf e4 war schon angegriffen, und Dame b6 hilft nicht dagegen. Der Springer auf c3 "
            + "schlägt ihn. Schau vor jedem Zug, welche deiner Figuren angegriffen sind. Die Dame kommt zu früh "
            + "heraus. Der Gegner greift sie mit kleinen Figuren an und entwickelt sich dabei, während du nur "
            + "ausweichst. Erst Springer und Läufer, dann die Dame. Besser war Bauer e5. Der Zug nimmt sich Platz "
            + "in der Mitte. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Bauern auf e4. Deine beste Antwort "
            + "ist Läufer b2. Der Zug bringt den Läufer ins Spiel. Besser für ihn war Bauer e5."},
        {"r1b1kb1r/1pp1ppp1/nq3n1p/p7/P1B1p1P1/1PN4P/2PP1P2/R1BQK1NR w KQkq - 1 10|c4b5|c8d7 b5d7 f6d7 c3e4 "
            + "a6b4 d2d3 b6c6 c2c3|19|c7c6|-1.74|-1.1|inaccuracy|b5a6 b6a6 c1b2 e7e5 d1e2 f8c5 f2f3 a6e2",
         "Auf der Grundreihe warten noch 2 deiner Springer und Läufer. Bring erst sie ins Spiel, dann kommt "
            + "der Rest. Besser war Läufer d7. Der Zug bringt den Läufer ins Spiel.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Läufer schlägt a6. Der Zug "
            + "tauscht den Läufer gegen den Springer auf a6. Besser für ihn war Läufer d7."},
        {"rn1q1rk1/4ppbp/2pp1np1/pP6/1P2P3/5Q1b/1BPPBPPP/RN2K2R w KQ - 0 11|g2h3|f6h5 b2c3 c6b5 e2b5 d8b6 "
            + "c3g7 g8g7 f3c3|21|f8e8|-0.34|0.77|mistake|e1g1 e7e5 b1c3 d6d5 b4a5 d5d4 b5b6 d4c3",
         "Turm e8 verliert nichts sofort, aber hier war klar mehr drin. Besser war Springer h5. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner einen Fehler. Deine beste Antwort ist die kurze Rochade. Der Zug bringt den "
            + "König in Sicherheit und den Turm ins Spiel. Besser für ihn war Springer h5."},
        {"rn1qr1k1/4ppbp/2pp1np1/pP6/1P2P3/2N2Q1P/1BPPBP1P/R3K2R b KQ - 2 12|b8d7|b4a5 a8a5 e1g1 c6b5 e2b5 "
            + "d8b6 a1a5 b6a5|24|c3a2|-0.17|-0.96|inaccuracy|c6b5 e1g1 d8b6 f1b1 a5b4 a2b4 a8a4 b4d5",
         "Nach Springer a2 schlägt der Bauer auf c6 deinen Bauern auf b5. Zurückschlagen hilft hier nicht: Am "
            + "Ende verlierst du mehr, als du bekommst. Am Rand hat ein Springer höchstens 4 Felder, in der Mitte "
            + "bis zu 8. Dort steht er meist abseits. Besser war b-Bauer schlägt a5. Der Zug tauscht den Bauern "
            + "auf a5 ab. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Bauern auf b5. Deine beste Antwort "
            + "ist c-Bauer schlägt b5. Der Zug tauscht den Bauern auf b5 ab. Besser für ihn war b-Bauer schlägt a5."},
        {"r1q1r1k1/3npp1p/3p1bp1/pp6/1P2P3/2N4P/1BPPBP1P/R3K2R w KQ - 0 16|e2d3|c8b7 a1a5 f6c3 a5a8 e8a8 "
            + "b2c3|31|c8c3|-6.82|-0.87|blunder|b2c3 a5b4 c3f6 d7f6 e1e2 a8a3 a1b1",
         "Dame schlägt c3 ist ein schlechter Tausch: Der Läufer auf b2 schlägt zurück. Am Ende gibst du mehr, "
            + "als du bekommst. Zähl vor dem Schlagen: Wer schlägt zurück, und was ist es wert? Besser war Dame "
            + "b7. Das macht etwa so viel aus wie ein Turm.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er die Dame auf c3. Deine beste Antwort ist "
            + "Läufer schlägt c3. Der Zug gewinnt die Dame auf c3 und deckt den Bauern auf b4. Besser für ihn war "
            + "Dame b7."},
        {"8/8/8/6RP/8/1k4B1/4KPP1/8 w - - 3 60|g5g7|b3b2 g7a7 b2b3 h5h6 b3b4 h6h7 b4b5 "
            + "h7h8q|119|b3a2|42.58|89.0|inaccuracy|h5h6 a2b3 h6h7 b3a4 h7h8q a4a3 g7g5 a3b4",
         "Hier geht in jedem Fall Material verloren, aber mit dem besten Zug stehst du danach besser. Besser "
            + "war König b2.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer h6. Der Zug bringt den "
            + "Freibauern näher zur Umwandlung. Besser für ihn war König b2."},
        {"4k3/N1rb1p2/R7/4P3/2p2p2/2P2Pn1/1P1p4/3B2K1 b - - 4 33|c7c5|g1f2 c5c7 f2g2 e8f8 b2b3 c4b3 d1b3 "
            + "c7c3|66|e5e6|-3.04|-4.42|inaccuracy|f7e6 a6b6 c5h5 b6b8 e8e7 b8b7 h5h1 g1f2",
         "Der Gegner antwortet am besten mit f-Bauer schlägt e6: Das gewinnt den Bauern auf e6. Besser war "
            + "König f2. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist f-Bauer schlägt e6. Der Zug "
            + "gewinnt den Bauern auf e6. Besser für ihn war König f2."},
        {"5b2/2r1k1p1/1r6/3B2N1/2pn2P1/2N1R2p/3P1P1P/6K1 b - - 4 28|e7f6|g5h7 f6g6 h7f8 g6g5 e3h3 c7e7 g1g2 "
            + "b6b8|56|g5f3|4.28|1.25|blunder|d4b5 g4g5 f6g6 d5e4 g6h5 c3d5 b6a6 d5f4",
         "Stark war Springer h7: Das greift gleichzeitig den König auf f6 und den Läufer auf f8 an (Gabel). "
            + "Der Gegner kann nur eins davon retten. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Er konnte deinen Läufer auf f8 gewinnen. Deine beste Antwort "
            + "ist Springer b5. Der Zug bringt den Springer in Sicherheit. Besser für ihn war Springer h7."},
        {"2b5/rp2k3/5bp1/N6p/8/4K1P1/5PBP/r7 w - - 0 32|a5b7|a7a3 e3e2 a3a2 e2e3 a1e1 e3d3 e1c1 "
            + "b7c5|63|e7e6|-90.0|-6.38|blunder|b7c5 e6e7 g2d5 a1d1 d5b3 f6d4 e3e2 c8g4",
         "Hier gab es ein erzwungenes Matt, König e6 lässt es aus. Schau bei jedem Zug zuerst alle deine "
            + "Schachs an. Besser war Turm a7 nach a3.",
         "Hier macht dein Gegner einen Patzer. Er hat ein Matt übersehen. Deine beste Antwort ist Springer "
            + "c5. Der Zug gibt Schach und bringt den Springer in Sicherheit. Besser für ihn war Turm a7 nach a3."},
        {"r3k3/1r6/2p2p1p/p5p1/P1P1nPqP/B5P1/1PN4K/R4R2 w q - 3 29|a1e1|e8c8 a3b4 a5b4 h2h1 e4g3 h1h2 g3f1 "
            + "e1f1|57|e8f7|-9.93|-5.83|inaccuracy|e1e4 g5h4 f1g1 g4g6 c2d4 g6e4",
         "Wenn der König selbst zieht, darf er in dieser Partie nicht mehr rochieren. Er bleibt in der Mitte "
            + "stehen, wo sich die Linien zuerst öffnen, und deine Türme finden schwer ins Spiel. Stark war die "
            + "lange Rochade. Im Zug danach fällt der Läufer auf a3. Das macht etwa so viel aus wie ein Turm.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Läufer auf a3 gewinnen. Deine beste "
            + "Antwort ist Turm schlägt e4. Der Zug gewinnt den Springer auf e4. Besser für ihn war die lange "
            + "Rochade."},
        {"6k1/8/3p4/8/7r/2p5/4K3/8 b - - 5 58|g8f8|e2d1 f8f7 d1c1 c3c2 c1b2 c2c1q "
            + "b2c1|116|e2f1|-7.46|-40.25|inaccuracy|c3c2 f1f2 c2c1q f2g2 h4c4",
         "Nach König f1 hältst du den Bauern auf c3 nicht mehr auf. Er wird im Zug danach zur Dame. "
            + "Freibauern musst du früh aufhalten. Besser war König d1.",
         "Hier macht dein Gegner eine Ungenauigkeit. Dein Bauer auf c3 kommt jetzt durch. Deine beste Antwort "
            + "ist Bauer c2. Der Zug bringt den Freibauern näher zur Umwandlung. Besser für ihn war König d1."},
        {"3k3n/8/2PP3p/4pp2/4b2p/7P/7K/8 w - - 0 59|c6c7|d8c8 h2g1 h8f7 g1f2 f7d6 f2e3 f5f4 "
            + "e3e2|117|d8d7|-35.2|-6.75|inaccuracy|h2g1 h8f7 g1f1 e4c6 f1f2 f7g5",
         "Stark war König c8. Zwei Züge später fällt der Bauer auf d6.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf d6 gewinnen. Deine beste "
            + "Antwort ist König g1. Besser für ihn war König c8."},
        {"rnbqkb1r/pppp1ppp/4pn2/8/8/P1N5/1PPPPPPP/1RBQKBNR b Kkq - 0 3|f8c5|d2d4 c5b6 e2e4 d7d6 g1f3 "
            + "c7c5|6|f2f3|0.64|-0.78|mistake|e6e5 e2e3 e8g8 d2d4 e5d4 e3d4 f8e8 f1e2",
         "Der f-Bauer deckt deinen König in der Mitte. Ohne ihn ist die Diagonale zu deinem König offen, zum "
            + "Beispiel für ein Schach der Dame. In der Eröffnung geht es um die Mitte. Ein Bauer auf d4 nimmt dem "
            + "Gegner dort Felder und macht den Weg für deine Figuren frei. Besser war Bauer d4. Der Zug greift "
            + "den Läufer auf c5 an. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner einen Fehler. Deine beste Antwort ist Bauer e5. Der Zug nimmt sich Platz in "
            + "der Mitte. Besser für ihn war Bauer d4."},
        {"rnbqk2r/1p1p1ppp/p1p1pn2/8/3PP3/P1N1QP2/1PP3PP/1RB1KBR1 b kq d3 0 9|d7d5|e3f2 c6c5 d4c5 d5d4 c3d1 "
            + "e6e5 g1h1 c8e6|18|e4d5|1.22|0.23|inaccuracy|c6d5 f1d3 b8c6 c3e2 e8g8 e3g5 f8e8 g5h4",
         "Der Zug öffnet die e-Linie, auf der dein König steht. Dame und Türme des Gegners schauen jetzt "
            + "direkt auf ihn. Stark war Dame f2. Im Zug danach fällt der Bauer auf c6. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf c6 gewinnen. Deine beste "
            + "Antwort ist c-Bauer schlägt d5. Der Zug schlägt auf d5 zurück. Besser für ihn war Dame f2."},
        {"8/4k3/8/4Bp2/2P2P2/8/p4K2/R7 w - - 13 64|e5c7|e7d7 a1a2 d7c7 f2e3 c7d7 a2a5 d7e6 "
            + "a5d5|127|e7f6|7.18|35.68|inaccuracy|c7e5 f6e7 e5d4 e7e8 f2e3 e8e7 a1a2 e7d8",
         "Stark war König d7: Das greift den Läufer auf c7 an, und der Gegner kann ihn nicht mehr halten.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Läufer auf c7 gewinnen. Deine beste "
            + "Antwort ist Läufer e5. Der Zug gibt Schach. Besser für ihn war König d7."},
        {"3k4/6p1/2P1b1p1/p1R1P3/1p3r2/5B2/8/6K1 w - - 2 47|c6c7|d8c8 f3e2 c8b7 e2d1 f4f8 c5a5 b7c7 "
            + "a5a7|93|d8d7|-1.45|95.0|blunder|c7c8q d7e7 c5c7 e6d7 c8d7 e7f8 c7c8",
         "Nach König d7 hältst du den Bauern auf c7 nicht mehr auf. Er wird sofort zur Dame. Freibauern musst "
            + "du früh aufhalten. Besser war König c8.",
         "Hier macht dein Gegner einen Patzer. Dein Bauer auf c7 kommt jetzt durch. Deine beste Antwort ist "
            + "Bauer c8 (wird Dame). Der Zug macht aus dem Bauern eine Dame und gibt Schach. Besser für ihn war "
            + "König c8."},
        {"k7/8/8/8/P4R1P/8/5K2/1R6 b - - 0 66|a8a7|f4f8 a7a6 f8a8|132|b1f1|97.0|40.1|inaccuracy|a7b6 h4h5 "
            + "b6c6 h5h6 c6d5 h6h7 d5e5 f1e1",
         "Hier gab es ein Matt in zwei Zügen, Turm f1 lässt es aus. Besser war Turm f8.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er hat ein Matt übersehen. Deine beste Antwort ist König "
            + "b6. Der Zug bringt den König näher zur Mitte. Besser für ihn war Turm f8."},
        {"1kr1b1nr/1pp1b1pp/p2p1p2/4p3/2P1P3/NP1PQP2/P3nKPR/R1B3N1 b - - 1 18|e2c1|e3c1 f6f5 g1e2 f5e4 "
            + "d3e4|36|f2f1|5.38|3.51|inaccuracy|c1d3 e3d3 d6d5 a3c2 d5e4 d3e4 e7c5 e4e2",
         "Der Gegner hat gerade auf c1 geschlagen, und du konntest zurückschlagen: Dame schlägt c1. Hat der "
            + "Gegner geschlagen, schau zuerst, ob du zurückschlagen kannst. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Springer auf c1 gewinnen. Deine beste "
            + "Antwort ist Springer schlägt d3. Der Zug schlägt den Bauern auf d3. Besser für ihn war Dame schlägt "
            + "c1."},
        {"2k5/6R1/r7/pR2p2p/N1p1P3/4K1P1/3P2P1/8 w - - 2 44|a4b6|c8d8 b6c4 a6c6 b5b8 c6c8 g7g8 d8e7 "
            + "g8c8|87|a6b6|12.8|93.0|inaccuracy|b5b6 c4c3 d2c3 a5a4 b6a6 c8b8 a6a4 h5h4",
         "Nach Turm schlägt b6 kann der Gegner Matt erzwingen. Er beginnt mit Turm schlägt b6. Besser war "
            + "König d8.",
         "Hier macht dein Gegner eine Ungenauigkeit. Du kannst jetzt Matt erzwingen. Deine beste Antwort ist "
            + "Turm schlägt b6. Der Zug gewinnt den Turm auf b6. Besser für ihn war König d8."},
        {"4k1r1/6p1/rNP1b3/pp2n1Pp/4p1nP/b3B2R/P1R1PP2/3K2N1 w - - 0 27|c2c1|a3c1 d1c1 e5c4 e3d4 c4b6 d4b6 "
            + "a6b6|53|b5b4|-6.5|-4.57|inaccuracy|c1c2 e8f7 c6c7 b4b3 a2b3 g4e3 h3e3 a6b6",
         "Stark war Läufer schlägt c1. Zwei Züge später fällt der Springer auf b6. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Springer auf b6 gewinnen. Deine beste "
            + "Antwort ist Turm c2. Der Zug bringt den Turm in Sicherheit und deckt den Bauern auf a2. Besser für "
            + "ihn war Läufer schlägt c1."},
        {"5r2/8/8/2p3kp/2pp1p2/8/1K6/8 b - - 3 77|g5f5|b2c1 f4f3 c1d1 d4d3 d1e1 c4c3 e1d1 "
            + "c3c2|154|b2a1|-41.54|-93.0|inaccuracy|f4f3 a1a2 f8a8 a2b2 f3f2 b2c1 f2f1q c1b2",
         "Nach König a1 hältst du den Bauern auf f4 nicht mehr auf. Er wird in vier Zügen zur Dame. "
            + "Freibauern musst du früh aufhalten. Besser war König c1.",
         "Hier macht dein Gegner eine Ungenauigkeit. Dein Bauer auf f4 kommt jetzt durch. Deine beste Antwort "
            + "ist Bauer f3. Der Zug bringt den Freibauern näher zur Umwandlung. Besser für ihn war König c1."},
        {"r1b2k1r/3p3p/3b1p1n/1pp1p3/p3P2p/P2P2PB/1PP1NP1P/R1B2RK1 b - - 0 18|h6f7|g3h4 b5b4 e2g3 f7d8 g3f5 "
            + "d6b8 a3b4 c5b4|36|f2f3|1.53|0.57|inaccuracy|h4g3 e2g3 c5c4 c1e3 f7g5 h3g4 g5e6 d3c4",
         "Du konntest den Bauern auf h4 umsonst nehmen: g-Bauer schlägt h4. Geh vor jedem Zug alle Schlagzüge "
            + "durch. Dieser Bauer gehört zum Schutz vor deinem König. Bauern können nicht zurück: Die Felder, die "
            + "er gedeckt hat, bleiben für den Gegner offen. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Bauern auf h4 gewinnen. Deine beste "
            + "Antwort ist h-Bauer schlägt g3. Der Zug tauscht den Bauern auf g3 ab. Besser für ihn war g-Bauer "
            + "schlägt h4."},
        {"8/7k/8/1p3K2/7P/8/3B4/8 w - - 36 66|f5g5|h7g7 h4h5 g7f7 d2c3 f7e7 g5g6 e7d6 "
            + "c3b4|131|b5b4|7.06|38.06|inaccuracy|d2b4 h7g7 h4h5 g7f7 h5h6 f7e8 h6h7 e8d8",
         "Nach Bauer b4 schlägt der Läufer auf d2 deinen Bauern. Du kannst nicht zurückschlagen. Schau vor "
            + "jedem Zug: Greift der Gegner das Feld an? Im Endspiel ist der König eine starke Figur. Es droht "
            + "kaum noch Matt, also soll er mitspielen: in die Mitte und zu den Bauern. Besser war König g7. Der "
            + "Zug bringt den König näher zur Mitte.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Bauern auf b4. Deine beste Antwort "
            + "ist Läufer schlägt b4. Der Zug gewinnt den Bauern auf b4. Besser für ihn war König g7."},
        {"1r2r1k1/ppn2pp1/5b2/2p4P/2P1N3/PP1P3P/5P2/1RB1KBR1 w - - 1 24|g1g6|f7g6 h5g6 b7b5 c1f4 f6e5 f4e3 "
            + "c7e6 c4b5|47|f6c3|1.52|3.61|blunder|e1d1 e8e4 d3e4 f7g6 h5g6 b8f8 c1e3 c7e6",
         "Du konntest den Turm auf g6 schlagen: f-Bauer schlägt g6. Auch wenn der Gegner zurückschlägt, "
            + "bekommst du am Ende mehr, als du gibst. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Er konnte deinen Turm auf g6 gewinnen. Deine beste Antwort ist "
            + "König d1. Besser für ihn war f-Bauer schlägt g6."},
        {"1r4k1/ppn2pp1/8/2p4P/2P1r3/PPbP3P/5P2/1RBK1BR1 b - - 1 26|e4e5|c1f4 e5e1 d1c2 e1b1 c2b1 b8e8 f4c7 "
            + "e8e1|52|f1g2|2.34|1.46|inaccuracy|c7e6 h5h6 c3d4 g2d5 d4f2 g1g2 e5e1 d1d2",
         "Stark war Läufer f4: Das ist ein Spieß. Geht der Turm auf e5 weg, fällt dahinter der Springer auf "
            + "c7. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Springer auf c7 gewinnen. Deine beste "
            + "Antwort ist Springer e6. Besser für ihn war Läufer f4."},
        {"rn2kbr1/1ppq1p1p/p2p2pn/3p4/4P3/P1B5/1PP1QPPP/RN2K1NR w KQq - 2 11|e4d5|d7e7 e2e7 f8e7 c3d2 h6f5 "
            + "b1c3 b8d7 g1f3|21|d7e6|-0.28|7.6|blunder|d5e6 f7f5 g1h3 f8e7 h3f4 b8c6",
         "Nach Dame e6 schlägt der Bauer auf d5 deine Dame. Du kannst zurückschlagen, aber eine Dame ist mehr "
            + "wert als ein Bauer. Schau vor jedem Zug: Greift der Gegner das Feld an? Besser war Dame e7. Das macht etwa so viel aus wie eine Dame.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er die Dame auf e6. Deine beste Antwort ist "
            + "d-Bauer schlägt e6. Der Zug gewinnt die Dame auf e6. Besser für ihn war Dame e7."},
        {"8/5pq1/4k3/p7/8/7K/8/8 b - - 27 80|e6f5|h3h2 g7b2 h2g3 a5a4 g3h3 a4a3 h3g3 "
            + "a3a2|160|h3h4|-43.6|-98.0|inaccuracy|g7g4",
         "Nach König h4 bist du sofort matt: Dame g4. Prüf vor jedem Zug, welche Schachs der Gegner hat. "
            + "Besser war König h2.",
         "Hier macht dein Gegner eine Ungenauigkeit. Du kannst ihn sofort mattsetzen. Deine beste Antwort ist "
            + "Dame g4. Der Zug ist matt. Besser für ihn war König h2."},
        {"6k1/2p5/2P2pp1/P7/8/2p3K1/r7/8 w - - 1 50|g3f4|c3c2 f4e4 c2c1r a5a6 c1e1 e4d3 a2a6 "
            + "d3d2|99|g6g5|-37.52|-7.84|inaccuracy|f4f5 a2a1 f5f6",
         "Dein Bauer auf c3 kommt durch: Mit Bauer c2 wird er im Zug danach zur Dame.",
         "Hier macht dein Gegner eine Ungenauigkeit. Sein Bauer auf c3 wäre durchgekommen. Deine beste "
            + "Antwort ist König f5. Der Zug greift den Bauern auf f6 an. Besser für ihn war Bauer c2."},
        {"rnbqkbnr/p1pppppp/1p6/8/3P4/4B3/PPP1PPPP/RN1QKBNR b KQkq - 1 2|h7h6|g2g3 c8b7 g1f3 e7e6 f1g2 c7c5 "
            + "e1g1 g8f6|4|d1d3|0.28|-0.49|inaccuracy|g8f6 e3f4 c8a6 d3f3 d7d5 b1c3 e7e6 e2e4",
         "Die Dame kommt zu früh heraus. Der Gegner greift sie mit kleinen Figuren an und entwickelt sich "
            + "dabei, während du nur ausweichst. Erst Springer und Läufer, dann die Dame. Besser war Bauer g3. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Springer f6. Der Zug bringt den "
            + "Springer ins Spiel. Besser für ihn war Bauer g3."},
        {"4qrk1/3p2b1/b2p4/7p/p3PppP/8/PP1B1KP1/3R3R w - - 0 32|d2c1|e8e4 h1h3 g4h3 d1d3 g7d4 c1e3 f4e3 "
            + "f2e1|63|g7d4|-17.04|-6.95|inaccuracy|d1d4 g4g3 f2g1 f8f6 d4a4",
         "Ein Schach allein bringt nichts: Der Gegner wehrt es ab, und du hast einen Zug verbraucht. Gib "
            + "Schach, wenn du damit etwas gewinnst. Stark war Dame schlägt e4. Im Zug danach fällt der Turm auf "
            + "h1. Das macht etwa so viel aus wie eine Dame.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Turm auf h1 gewinnen. Deine beste "
            + "Antwort ist Turm schlägt d4. Der Zug gewinnt den Läufer auf d4 und deckt den Bauern auf e4. Besser "
            + "für ihn war Dame schlägt e4."},
        {"8/3P2Q1/4p3/2p1p3/p3P2k/P1P5/1K6/1N5r b - - 0 43|h1d1|g7h6 h4g4 b1d2 d1a1 d7d8q a1a2 b2a2 "
            + "g4g3|86|g7g5|19.32|-4.95|blunder|h4g5 c3c4 d1d7 b1c3 d7d2 b2b1 d2d4 c3b5",
         "Dein Bauer auf d7 kommt durch: Mit Dame h6 wird er in drei Zügen zur Dame.",
         "Hier macht dein Gegner einen Patzer. Sein Bauer auf d7 wäre durchgekommen. Deine beste Antwort ist "
            + "König schlägt g5. Der Zug gewinnt die Dame auf g5. Besser für ihn war Dame h6."},
        {"8/8/8/2p1pk2/p1P5/P7/1K4r1/8 w - - 8 79|b2b1|f5f4 b1a1 g2g1 a1a2 e5e4 a2b2 f4e3 "
            + "b2c3|157|g2d2|-84.0|-8.65|mistake|b1a1 d2d1 a1b2 e5e4 b2c2 d1g1 c2d2 g1a1",
         "Im Endspiel ist der König eine starke Figur. Es droht kaum noch Matt, also soll er mitspielen: in "
            + "die Mitte und zu den Bauern. Besser war König f4.",
         "Hier macht dein Gegner einen Fehler. Deine beste Antwort ist König a1. Besser für ihn war König f4."},
        {"2rqkb1r/pppbpppp/2n5/3p4/3P2nP/P3BN2/1PPNPPP1/R2QKB1R w KQk - 1 8|e3f4|c6d4 f3d4 e7e5 f2f3 c7c5 "
            + "f3g4 e5f4 d4f3|15|g7g6|0.18|0.83|inaccuracy|e2e3 f8g7 c2c4 d5c4 d2c4 b7b5 c4e5 g4e5",
         "Bauer g6 verliert nichts sofort, aber in der Eröffnung war klar mehr drin. Besser war Springer "
            + "schlägt d4. Der Zug schlägt den Bauern auf d4.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer e3. Besser für ihn war "
            + "Springer schlägt d4."},
        {"8/7p/3N1p1k/4p3/n5P1/1p1K3P/1P6/8 b - - 3 40|a4b2|d3d2 b2a4 d6e4 h6g7 d2d3 g7f7 e4d2 "
            + "b3b2|80|d3e4|-3.2|-4.47|inaccuracy|h6g6 d6f5 b2a4 e4d3 a4c5 d3c4 b3b2",
         "König e4 verliert nichts sofort, aber im Endspiel war klar mehr drin. Besser war König d2. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist König g6. Der Zug bringt den "
            + "König näher zur Mitte. Besser für ihn war König d2."},
        {"2r1k2r/1p3p1p/4q1pb/p3Q3/3P1P2/P1P3P1/RP3P1P/4K2R w Kk - 1 20|a3a4|c8c6 e5e6 c6e6 e1d1 e8d7 h1e1 "
            + "e6e1 d1e1|39|e6e5|-1.16|-0.55|inaccuracy|f4e5 f7f6 f2f4 g6g5 f4g5 h6g5 h1f1 f6e5",
         "Dame schlägt e5 verliert nichts sofort, aber hier war klar mehr drin. Besser war Turm c6.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist f-Bauer schlägt e5. Der Zug "
            + "schlägt auf e5 zurück. Besser für ihn war Turm c6."},
        {"2r3r1/3pbk2/bB2p1pp/8/4P1P1/1p6/2P1BN1P/3RK2R w K - 0 26|e2a6|b3c2 d1c1 c8c6 b6e3 c6a6 c1c2 g8a8 "
            + "e1g1|51|c8c2|3.06|4.95|mistake|a6d3 e7b4 e1f1 g8c8 b6e3 c2b2",
         "Können mehrere Figuren schlagen, nimm meist die, die am wenigsten wert ist: Schlägt der Gegner "
            + "zurück, verlierst du weniger. Stark war b-Bauer schlägt c2. Zwei Züge später fällt der Läufer auf "
            + "a6. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Fehler. Er konnte deinen Läufer auf a6 gewinnen. Deine beste Antwort "
            + "ist Läufer d3. Der Zug greift den Turm auf c2 an. Besser für ihn war b-Bauer schlägt c2."},
        {"r5q1/1p1nk3/6b1/p1p2p2/P6p/1P1p1K1P/2P5/R7 b - - 1 39|g6e8|a1e1 e7f6 e1e6 g8e6 c2d3 e6b3 f3e3 "
            + "e8h5|78|f3f4|-11.62|-97.0|inaccuracy|g8g3 f4f5 e8g6",
         "Nach König f4 setzt dich der Gegner in zwei Zügen matt. Er beginnt mit Dame g3. Prüf vor jedem Zug, "
            + "welche Schachs er hat. Besser war Turm e1. Der Zug gibt Schach. So bist du gegen Dame g3 mit Matt "
            + "gewappnet.",
         "Hier macht dein Gegner eine Ungenauigkeit. Du kannst jetzt Matt erzwingen. Deine beste Antwort ist "
            + "Dame g3. Der Zug gibt Schach und deckt den Bauern auf d3. Besser für ihn war Turm e1."},
        {"2b1kbnr/2qQ4/1p4pp/p3p3/4p3/P4N2/1BP1BPPP/R3K2R b KQk - 0 17|e8d7|f3e5 d7e6 e2c4 e6f5 g2g4 f5f6 "
            + "f2f4 e4f3|34|b2e5|-0.55|-3.16|blunder|c7c5 e5h8 e4f3 e2f3 f8d6 e1g1 d7e7 f1d1",
         "Der Gegner antwortet am besten mit Dame c5: Das bringt die Dame in Sicherheit und greift den Bauern "
            + "auf c2 an. Besser war Springer schlägt e5. Der Zug gewinnt den Bauern auf e5 und gibt Schach. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist Dame c5. Der Zug bringt die Dame in "
            + "Sicherheit und greift den Bauern auf c2 an. Besser für ihn war Springer schlägt e5."},
        {"6k1/2p4r/r3p1p1/6P1/3Pb3/1R4p1/7N/q2BK3 b - - 3 41|a6d6|h2f3 h7h1 e1d2 g3g2 b3b8 g8h7 d2e3 "
            + "g2g1q|82|h2f1|-15.47|-93.0|inaccuracy|a1d4 b3b8 g8f7 b8f8 f7f8 f1g3 d4d1 e1f2",
         "Nach Springer f1 kommt Dame schlägt d4. Zwei Züge später fällt dein Turm auf b3. Besser war "
            + "Springer f3. Der Zug bringt den Springer in Sicherheit und deckt den Bauern auf d4.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Turm auf b3. Deine beste Antwort "
            + "ist Dame schlägt d4. Der Zug gewinnt den Bauern auf d4 und greift den Läufer auf d1 an. Besser für "
            + "ihn war Springer f3."},
        {"4k2r/1q1n1P2/4pb2/2Pp4/3P3p/R1Q1BP2/2P2P2/1N1K3R b k - 0 29|e8f7|a3b3 b7a8 e3f4 a8c8 c5c6 "
            + "c8g8|58|h1h4|6.44|0.03|blunder|b7b1 d1d2 h8h4 c3b3 b1b3 a3b3 e6e5 b3b7",
         "Turm schlägt h4 ist ein schlechter Tausch: Der Läufer auf f6 schlägt zurück. Du gibst einen Turm "
            + "und bekommst nur einen Bauern. Zähl vor dem Schlagen: Wer schlägt zurück, und was ist es wert? "
            + "Besser war Turm b3. Der Zug deckt den Springer auf b1 und greift die Dame auf b7 an. Das macht etwa so viel aus wie ein Turm.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er den Turm auf h4. Deine beste Antwort ist "
            + "Dame schlägt b1. Der Zug gewinnt den Springer auf b1 und gibt Schach. Besser für ihn war Turm b3."},
        {"7r/1q1n1k2/4pb2/2Pp4/3P3R/R1Q1BP2/2P2P2/1N1K4 b - - 0 30|b7b1|d1e2 h8h4 c3b3 b1b3 a3b3 f6d4 b3b7 "
            + "d4e3|60|e3c1|0.04|-2.32|blunder|h8h4 a3a1 h4h1 d1d2 b1b8 c5c6 d7b6 c6c7",
         "Der Gegner antwortet am besten mit Turm schlägt h4: Das gewinnt den Turm auf h4 und greift den "
            + "Bauern auf d4 an. Besser war König e2. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist Turm schlägt h4. Der Zug gewinnt den "
            + "Turm auf h4 und greift den Bauern auf d4 an. Besser für ihn war König e2."},
        {"8/8/4KP2/6k1/8/2P5/p7/4R3 w - - 2 60|f6f7|a2a1q e1a1 g5f4 f7f8q f4e3 c3c4 e3d2 "
            + "c4c5|119|g5h5|40.36|95.0|inaccuracy|f7f8q a2a1q e1a1 h5h4 a1g1 h4h3 f8h8",
         "Nach König h5 kann der Gegner Matt erzwingen. Er beginnt mit Bauer f8 (wird Dame). Besser war Bauer "
            + "a1 (wird Dame). Der Zug bringt den Freibauern näher zur Umwandlung.",
         "Hier macht dein Gegner eine Ungenauigkeit. Du kannst jetzt Matt erzwingen. Deine beste Antwort ist "
            + "Bauer f8 (wird Dame). Der Zug macht aus dem Bauern eine Dame. Besser für ihn war Bauer a1 (wird "
            + "Dame)."},
        {"r1bqkb2/ppp1pp1r/n2p1n1p/6p1/P2P2P1/2N2N1B/1PP1QP1P/R1B1K2R w KQq g6 0 9|h3f1|c8g4 h2h4 a6b4 h4g5 "
            + "h6g5 h1h7 f6h7 e2b5|17|c8e6|-1.29|0.57|blunder|e2b5 c7c6 b5b7 a6c7 b7c6 e6d7 c6c4 d7g4",
         "Nach Läufer e6 kommt Dame b5: Das greift gleichzeitig deinen König auf e8 und deinen Bauern auf b7 "
            + "an (Gabel). Du kannst nur eins davon retten. Der Läufer steht deinem eigenen e-Bauern im Weg. Der "
            + "kann nicht mehr vor, und der andere Läufer bleibt dahinter eingesperrt. Besser war Läufer schlägt "
            + "g4. Der Zug gewinnt den Bauern auf g4. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er den Bauern auf b7. Deine beste Antwort ist "
            + "Dame b5. Der Zug gibt Schach und greift den Bauern auf b7 an. Besser für ihn war Läufer schlägt g4."},
        {"r2qkb2/ppp1pp1r/n2pbn1p/6p1/P2P2P1/2N2N2/1PP1QP1P/R1B1KB1R w KQq - 2 10|h2h4|c7c6 h4g5 h6g5 h1h7 "
            + "f6h7 f3g5 h7g5 c1g5|19|f8g7|0.17|2.67|blunder|h4g5 h6g5 h1h7 f6h7 e2e4",
         "Der Gegner antwortet am besten mit h-Bauer schlägt g5: Das gewinnt den Bauern auf g5 und greift den "
            + "Springer auf f6 an. Besser war Bauer c6. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist h-Bauer schlägt g5. Der Zug gewinnt "
            + "den Bauern auf g5 und greift den Springer auf f6 an. Besser für ihn war Bauer c6."},
        {"r1bqkb1r/p1pppp1p/n4np1/1p6/4PP2/P1N2N2/1PPP2PP/R1BQKB1R b KQkq - 0 5|f8h6|f1b5 c7c6 b5e2 d7d5 d2d3 "
            + "d5e4 d3e4 d8d1|10|f3e5|1.89|0.24|mistake|h6f4 e5f3 e8g8 e4e5 f6h5",
         "Der letzte Zug des Gegners hat deinen Bauern auf f4 angegriffen, und Springer e5 hilft nicht "
            + "dagegen. Frag dich nach jedem Zug des Gegners: Was droht er? Du ziehst dieselbe Figur noch einmal, "
            + "obwohl 2 andere noch auf der Grundreihe warten. In der Eröffnung soll jeder Zug eine neue Figur ins "
            + "Spiel bringen. Besser war Läufer schlägt b5. Der Zug gewinnt den Bauern auf b5. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Fehler. Damit verliert er den Bauern auf f4. Deine beste Antwort ist "
            + "Läufer schlägt f4. Der Zug gewinnt den Bauern auf f4 und greift den Springer auf e5 an. Besser für "
            + "ihn war Läufer schlägt b5."},
        {"r1q1k1n1/1bp4r/p2p2pp/np1P1P2/7Q/P5P1/1PPN1PBP/R3K2R w KQq - 1 16|f5g6|h7e7 e1f1 c8f5 h4b4 e8c8 "
            + "b4a5 d8f8 f2f4|31|h7g7|-0.92|1.64|blunder|e1c1 g7g6 h1e1 e8f8 h4b4 a5c4 d2c4 b5c4",
         "Nach Turm g7 wird deine Stellung deutlich schlechter. Der Schaden zeigt sich erst ein paar Züge "
            + "später. Besser war Turm e7. Der Zug gibt Schach und bringt den Turm in Sicherheit. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist die lange Rochade. Der Zug bringt den "
            + "König in Sicherheit und den Turm ins Spiel. Besser für ihn war Turm e7."},
        {"6r1/4R3/k1r2P2/p1p3Pp/P1b2B2/6P1/6N1/2K5 b - - 3 43|c6b6|g2h4 b6b4 e7d7 b4a4 g5g6 g8e8 f6f7 "
            + "e8e1|86|c1c2|1.5|0.54|inaccuracy|b6b7 e7b7 a6b7 g2h4 c4f7 c2d3 b7c8 d3e4",
         "Dein König läuft nach vorne, obwohl noch viele Figuren auf dem Brett sind. Dort gibt ihm der Gegner "
            + "Schach und gewinnt dabei Zeit. Bis zum Endspiel gehört der König hinter seine Bauern. Besser war "
            + "Springer h4. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Turm b7. Besser für ihn war "
            + "Springer h4."},
        {"r3k3/1pp2p2/p3b3/4P3/P5P1/1P6/R1P2K2/1N5q b - - 1 29|h1h7|c2c4 h7h2 f2e3 h2a2 b1c3 "
            + "a2b3|58|b1a3|-7.98|-89.0|mistake|h7h2 f2f3 a8d8 a3b5 h2h3 f3f4 h3g4 f4e3",
         "Am Rand hat ein Springer höchstens 4 Felder, in der Mitte bis zu 8. Dort steht er meist abseits. "
            + "Der Gegner antwortet am besten mit Dame h2: Das gibt Schach und greift den Bauern auf e5 an. Besser "
            + "war Bauer c4. Der Zug nimmt sich Platz in der Mitte.",
         "Hier macht dein Gegner einen Fehler. Deine beste Antwort ist Dame h2. Der Zug gibt Schach und "
            + "greift den Bauern auf e5 an. Besser für ihn war Bauer c4."},
        {"r3k3/1pp2p1q/p3b3/4P3/P5P1/1P6/R1P2K2/1N6 w - - 2 30|b1a3|h7h2 f2f3 a8d8 a3b5 h2h3 f3f4 h3g4 "
            + "f4e3|59|e6g4|-89.0|-7.89|mistake|a3c4 h7h2 f2e3 a8d8 c4d6 e8e7 e3d4 h2f4",
         "Nach Läufer schlägt g4 wird deine Stellung deutlich schlechter. Der Schaden zeigt sich erst ein "
            + "paar Züge später. Besser war Dame h2. Der Zug gibt Schach und greift den Bauern auf e5 an.",
         "Hier macht dein Gegner einen Fehler. Deine beste Antwort ist Springer c4. Besser für ihn war Dame "
            + "h2."},
        {"7r/1pp1kP1q/8/p7/P1P5/NP5b/2R5/4K3 b - - 1 35|h7h4|c2f2 h4g3 e1d1 h3g4 f2e2 e7f7 d1d2 "
            + "g3b3|70|e1d1|-7.92|-43.84|inaccuracy|h4d4 d1c1 h3f5 c2e2 e7f7 a3c2 d4c3 e2e7",
         "Der Gegner antwortet am besten mit Dame d4: Das gibt Schach. Besser war Turm f2. Der Zug deckt den "
            + "Bauern auf f7.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Dame d4. Der Zug gibt Schach. "
            + "Besser für ihn war Turm f2."},
        {"r2qkb1r/1pp1p1pp/p2pb2n/4np2/2PN4/PP5P/1B1PPPP1/R2QKBNR b KQkq - 1 8|e6f7|d1c2 e7e6 d4f3 e5d7 g2g4 "
            + "f5g4 h3g4 e6e5|16|a1c1|0.41|-0.26|inaccuracy|e7e6 b3b4 f8e7 c4c5 e7f6 e2e3 e8g8 c5d6",
         "Nach diesem Turmzug darfst du auf dieser Seite nicht mehr rochieren, und dein König steht noch in "
            + "der Mitte. Besser war Dame c2.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer e6. Besser für ihn war "
            + "Dame c2."},
        {"4q3/7R/pp2kP2/4p3/8/2P3r1/1P2K3/8 b - - 0 40|e8f7|h7f7 e6f7 e2f2 g3g4 f2f3 g4f4 f3e3 "
            + "f7f6|80|e2d2|-5.87|-96.0|blunder|f7h7 d2c1 g3g2 f6f7 h7h1",
         "Nach König d2 setzt dich der Gegner in drei Zügen matt. Er beginnt mit Dame schlägt h7. Besser war "
            + "Turm schlägt f7. Der Zug gewinnt die Dame auf f7 und deckt den Bauern auf f6.",
         "Hier macht dein Gegner einen Patzer. Du kannst jetzt Matt erzwingen. Deine beste Antwort ist Dame "
            + "schlägt h7. Der Zug gewinnt den Turm auf h7. Besser für ihn war Turm schlägt f7."},
        {"rnbqkb1r/1ppp1pp1/4pn2/p6p/P2P4/5NP1/1PP1PP1P/RNBQKBR1 w Qkq - 0 6|c1f4|f8e7 e2e3 d7d6 h2h3 c8d7 "
            + "b1c3 f6d5 c3d5|11|f6g4|0.38|1.12|inaccuracy|e2e4 d7d5 e4e5 c8d7 h2h3 g4h6 c2c3 h6f5",
         "Du ziehst dieselbe Figur noch einmal, obwohl 3 andere noch auf der Grundreihe warten. In der "
            + "Eröffnung soll jeder Zug eine neue Figur ins Spiel bringen. Besser war Läufer e7. Der Zug bringt "
            + "den Läufer ins Spiel. Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer e4. Der Zug nimmt sich "
            + "Platz in der Mitte. Besser für ihn war Läufer e7."},
        {"r1bqk2r/1p1p1pp1/n3p3/pQ1p3p/P2PP1n1/2P2NP1/RP3P1P/1N2KBR1 w kq - 0 13|e4e5|e8g8 b5e2 g4h6 a2a1 "
            + "d7d6 e5d6 f7f6 b1a3|25|a8b8|0.54|1.26|inaccuracy|h2h3 g4h6 a2a1 b7b6 b1a3 a6c7 b5b3 f7f6",
         "Dein König steht noch in der Mitte. Dort öffnen sich die Linien zuerst, und er wird zum Ziel. Die "
            + "Rochade bringt ihn in Sicherheit und holt gleichzeitig den Turm ins Spiel. Nach diesem Turmzug "
            + "darfst du auf dieser Seite nicht mehr rochieren, und dein König steht noch in der Mitte. Der Gegner "
            + "antwortet am besten mit Bauer h3: Das greift den Springer auf g4 an. Besser war die kurze Rochade."
            + " Das macht etwa so viel aus wie ein Bauer.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer h3. Der Zug greift den "
            + "Springer auf g4 an. Besser für ihn war die kurze Rochade."},
        {"4B3/1R6/5bk1/6pp/1p2R2P/2P3N1/1P3P2/4K3 b - - 3 34|g6h6|g3f5|68|e4b4|98.0|41.35|inaccuracy|f6c3 "
            + "b2c3 g5h4 b4h4 h6g5 h4h5 g5g4 b7b4",
         "Hier war es matt in einem Zug: Springer f5. Schau bei jedem Zug zuerst alle deine Schachs an.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er hat ein Matt in einem Zug übersehen. Deine beste "
            + "Antwort ist Läufer schlägt c3. Der Zug schlägt den Bauern auf c3 und gibt Schach. Besser für ihn "
            + "war Springer f5."},
        {"8/8/1P5r/7B/2Pk2P1/8/1p6/7K w - - 1 50|h1g1|b2b1q g1h2 h6b6 g4g5 b6b2 h2g3 b1e1 "
            + "g3g4|99|h6h5|-39.54|-7.01|inaccuracy|b6b7 h5h8 c4c5 d4c5 b7b8q h8b8",
         "Dein Bauer auf b2 kommt durch: Mit Bauer b1 (wird Dame) wird er sofort zur Dame.",
         "Hier macht dein Gegner eine Ungenauigkeit. Sein Bauer auf b2 wäre durchgekommen. Deine beste "
            + "Antwort ist Bauer b7. Der Zug bringt den Freibauern näher zur Umwandlung. Besser für ihn war Bauer "
            + "b1 (wird Dame)."},
        {"rnbqkb1r/1p1pppp1/2p2n1p/p7/1PP1P3/5N2/P1QP1PPP/RNB1KB1R b KQkq b3 0 5|e7e5|f3e5 a5b4 d2d4 f8e7 "
            + "f1d3 d7d5 e4d5 c6d5|10|f3g1|-0.34|-2.46|blunder|a5b4 c1b2 f8c5 b2e5 e8g8 e5b2 d8b6",
         "Die Figur geht zurück auf die Grundreihe, obwohl sie niemand angreift. So verlierst du Züge, die "
            + "der Gegner für seine Figuren nutzt. Der Gegner antwortet am besten mit a-Bauer schlägt b4: Das "
            + "gewinnt den Bauern auf b4. Besser war Springer schlägt e5. Der Zug gewinnt den Bauern auf e5. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Deine beste Antwort ist a-Bauer schlägt b4. Der Zug gewinnt "
            + "den Bauern auf b4. Besser für ihn war Springer schlägt e5."},
        {"rnbqk3/1p3ppr/2p2P1p/p7/1b2P3/8/PBQP2PP/RN2KBNR b KQq - 0 12|d8b6|f6g7 h7g7 b2g7 b6e3 f1e2 e3g5 "
            + "g7d4 c6c5|24|g2g3|5.75|4.19|inaccuracy|b4c5 g1e2 c5f2 e1d1 g7g5",
         "Stark war f-Bauer schlägt g7. Im Zug danach fällt der Turm auf h7. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner eine Ungenauigkeit. Er konnte deinen Turm auf h7 gewinnen. Deine beste "
            + "Antwort ist Läufer c5. Der Zug greift den Springer auf g1 an. Besser für ihn war f-Bauer schlägt g7."},
        {"rnb1k3/1p3ppr/1qp2P1p/p7/1b2P3/8/PBQP2PP/RN2KBNR w KQq - 1 13|g2g3|b4c5 g1e2 c5f2 e1d1 "
            + "g7g5|25|a5a4|4.19|5.91|inaccuracy|f6g7 h7g7 b2g7 c8g4 f1e2 h6h5 g1f3 b8d7",
         "Ein Zug mit einer Drohung ist oft stärker als ein ruhiger: Der Gegner muss zuerst darauf antworten. "
            + "Nach Bauer a4 kommt f-Bauer schlägt g7. Im Zug danach fällt dein Turm auf h7. Besser war Läufer c5. "
            + "Der Zug greift den Springer auf g1 an. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner eine Ungenauigkeit. Damit verliert er den Turm auf h7. Deine beste Antwort "
            + "ist f-Bauer schlägt g7. Der Zug gewinnt den Bauern auf g7. Besser für ihn war Läufer c5."},
        {"r1b1kbnr/ppqppppp/2n5/1Bp5/4P2Q/2N2N1P/PPPP1PP1/R1B1K2R b KQkq - 10 7|e7e6|b5c6 b7c6 e4e5 f7f6 c3e4 "
            + "f6e5 h4h5 g7g6|14|e1g1|0.58|-0.07|inaccuracy|f8e7 h4g4 g8f6 g4g3 c7g3 f2g3 e8g8 d2d3",
         "Der Gegner antwortet am besten mit Läufer e7: Das greift die Dame auf h4 an. Besser war Läufer "
            + "schlägt c6. Der Zug tauscht den Läufer gegen den Springer auf c6.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Läufer e7. Der Zug greift die "
            + "Dame auf h4 an. Besser für ihn war Läufer schlägt c6."},
        {"8/k7/8/1p1p4/1P1b2R1/5P1P/5pP1/5K2 w - - 0 43|g4f4|d4e3 f4f6 a7b7 f6d6 d5d4 h3h4 b7c7 "
            + "d6d5|85|d4c3|3.2|5.29|mistake|f1f2 d5d4 f2e2 a7b6 f4g4 b6c6",
         "Nach Läufer c3 ist dein Bauer auf f2 nicht mehr genug gedeckt, denn dein Läufer hat ihn vorher "
            + "geschützt. Der König auf f1 schlägt ihn. Frag dich vor jedem Zug: Was deckt die Figur, die ich "
            + "ziehe? Ein Zug mit einer Drohung ist oft stärker als ein ruhiger: Der Gegner muss zuerst darauf "
            + "antworten. Besser war Läufer e3. Der Zug bringt den Läufer in Sicherheit und greift den Turm auf f4 "
            + "an. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Fehler. Damit verliert er den Bauern auf f2. Deine beste Antwort ist "
            + "König schlägt f2. Der Zug gewinnt den Bauern auf f2. Besser für ihn war Läufer e3."},
        {"1r6/1p5p/1k2p3/3p4/p6P/nP4P1/2P1R3/6KB w - - 0 33|g3g4|b6c5 e2e6 b7b5 e6a6 a3c2 b3a4 b5b4 "
            + "a6a5|65|a4b3|-0.28|0.38|inaccuracy|e2e6 b6c5 c2b3 b8g8 h1f3 a3b5 g1f2 b5d4",
         "Danach stehen zwei deiner Bauern hintereinander auf der b-Linie. Sie können sich nicht gegenseitig "
            + "decken und werden leicht zum Ziel. Der Gegner antwortet am besten mit Turm schlägt e6: Das gewinnt "
            + "den Bauern auf e6 und gibt Schach. Besser war König c5.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Turm schlägt e6. Der Zug gewinnt "
            + "den Bauern auf e6 und gibt Schach. Besser für ihn war König c5."},
        {"8/8/R7/n7/7P/8/3k1K2/8 w - - 3 64|h4h5|a5c4 a6e6 d2c1 h5h6 c1d2 h6h7 "
            + "c4a3|127|d2d1|7.07|35.71|inaccuracy|a6a5 d1c2 a5c5 c2b3 h5h6 b3b4 h6h7 b4c5",
         "Der Gegner antwortet am besten mit Turm schlägt a5: Das gewinnt den Springer auf a5. Besser war "
            + "Springer c4. Der Zug bringt den Springer in Sicherheit.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Turm schlägt a5. Der Zug gewinnt "
            + "den Springer auf a5. Besser für ihn war Springer c4."},
        {"r2qkbnr/pp1npppp/2p5/3p1b2/3P4/5N1P/PPPBPPP1/RNQ1KB1R b KQkq - 0 5|d8b8|d2f4 b8c8 e2e3 e7e6 f1e2 "
            + "a7a5 e1g1 f8e7|10|d2e3|0.2|-0.42|inaccuracy|e7e5 d4e5 d7e5 b1d2 g8f6 e3d4 e5f3 d2f3",
         "Der Läufer steht deinem eigenen e-Bauern im Weg. Der kann nicht mehr vor, und der andere Läufer "
            + "bleibt dahinter eingesperrt. Besser war Läufer f4. Der Zug greift die Dame auf b8 an.",
         "Hier macht dein Gegner eine Ungenauigkeit. Deine beste Antwort ist Bauer e5. Der Zug nimmt sich "
            + "Platz in der Mitte. Besser für ihn war Läufer f4."},
        {"rnbqkb1r/ppp1pppp/5n2/3p4/4P3/5Q2/PPPP1PPP/RNB1KBNR w KQkq - 2 3|b2b3|f6e4 c1b2 e4f6 b1c3 a7a6 d2d4 "
            + "c8g4|5|a7a6|-1.83|-0.04|blunder|e4e5 f6g4 d2d4 c7c5 h2h3 g4h6 d4c5 b8c6",
         "Ein Zug mit dem Randbauern bringt keine Figur ins Spiel und kämpft nicht um die Mitte. Der Gegner "
            + "entwickelt sich in der Zeit weiter. Nach Bauer a6 kommt Bauer e5, und in den nächsten Zügen geht "
            + "dein Bauer auf c7 verloren. Besser war Springer schlägt e4. Der Zug gewinnt den Bauern auf e4. Das macht etwa so viel aus wie zwei Bauern.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er den Bauern auf c7. Deine beste Antwort ist "
            + "Bauer e5. Der Zug bringt den Bauern in Sicherheit und greift den Springer auf f6 an. Besser für ihn "
            + "war Springer schlägt e4."},
        {"r3kb1r/ppp1p1p1/2n1p1qP/8/3Pp2p/2N5/PPP1BP1P/R1BQK2R w KQkq - 0 11|c3e4|g6e4 e1g1 e8c8 c2c3 g7h6 "
            + "e2f3 h8g8 g1h1|21|g6g2|-0.13|6.89|blunder|e2f3 g2h3 e4g5 h3f5 f3e4 e8c8 e4f5 e6f5",
         "Nach Dame g2 kommt Läufer f3: Das greift deine Dame auf g2 an, und du kannst sie nicht mehr halten. "
            + "Besser war Dame schlägt e4. Der Zug gewinnt den Springer auf e4 und greift den Turm auf h1 an. Das macht etwa so viel aus wie eine Dame.",
         "Hier macht dein Gegner einen Patzer. Damit verliert er die Dame auf g2. Deine beste Antwort ist "
            + "Läufer f3. Der Zug deckt den Springer auf e4 und greift die Dame auf g2 an. Besser für ihn war Dame "
            + "schlägt e4."},
        {"8/4k3/p3P1pp/PbpP3P/2P5/P1K5/6B1/4r3 w - - 3 44|c4b5|a6b5 h5g6 e1e3 c3d2 e3a3 g2e4 c5c4 "
            + "g6g7|87|e1g1|0.9|3.61|blunder|b5a6 g1g2 a6a7 e7d6 a7a8r g2g3 c3d2 d6d5",
         "Nach Turm g1 hältst du den Bauern auf b5 nicht mehr auf. Er wird in drei Zügen zur Dame. Freibauern "
            + "musst du früh aufhalten. Besser war a-Bauer schlägt b5. Der Zug schlägt auf b5 zurück. Das macht etwa so viel aus wie ein Springer oder Läufer.",
         "Hier macht dein Gegner einen Patzer. Dein Bauer auf b5 kommt jetzt durch. Deine beste Antwort ist "
            + "b-Bauer schlägt a6. Der Zug gewinnt den Bauern auf a6. Besser für ihn war a-Bauer schlägt b5."},
    };

    public static void main(String[] args) {
        for (String[] game : GAMES) {
            CoachPly ply = ply(game);
            check(ply.fenBefore + " " + ply.uci, game[1], Explainer.comment(ply, true));
            check(ply.fenBefore + " " + ply.uci + " of the opponent", game[2], Explainer.comment(ply, false));
        }
        tricky();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    /** A tricky move names the one right reply, for both sides, also in the short form. */
    private static void tricky() {
        CoachPly ply = ply(GAMES[1]);
        ply.judgment = null;
        ply.tricky = true;
        for (boolean mine : new boolean[]{true, false}) {
            String text = Explainer.comment(ply, mine);
            check("tricky, mine " + mine, "true", String.valueOf(text.contains("trickreicher Zug")
                && text.contains("ist nur Bauer e4.") && Explainer.bubble(ply, mine).contains("ist nur Bauer e4.")));
        }
    }

    /** One of the games' moves, with the one before it. */
    static CoachPly ply(String[] game) {
        String[] f = game[0].split("\\|", -1);
        CoachPly before = new CoachPly(), ply = new CoachPly();
        before.fenBefore = f[0];
        before.uci = f[1];
        before.lineAfter.addAll(Arrays.asList(f[2].split(" ")));
        before.index = Integer.parseInt(f[3]) - 1;
        ply.fenBefore = Repertoire.after(f[0], f[1]);
        ply.white = ply.fenBefore.contains(" w ");
        before.white = !ply.white;
        ply.index = before.index + 1;
        ply.uci = f[4];
        ply.bestMove = before.lineAfter.get(0);
        ply.scoreBefore = Float.parseFloat(f[5]);
        ply.scoreAfter = Float.parseFloat(f[6]);
        ply.judgment = f[7];
        if (!f[8].isEmpty()) ply.lineAfter.addAll(Arrays.asList(f[8].split(" ")));
        ply.before = before;
        return ply;
    }

    private static void check(String name, String expected, String text) {
        boolean ok = expected.equals(text);
        System.out.println((ok ? "ok    " : "FAIL  ") + name + (ok ? "" : "\n  want " + expected + "\n  got  " + text));
        if (!ok) failures++;
    }
}
