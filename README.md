<h1 align="center">Sigma Patches</h1>

<p align="center">
  A fork of <a href="https://github.com/ImNoammm/Noams-Morphe-Patches">Noam's Morphe Patches</a> for chess.com only,<br>
  with Game Review on your own computer, Great/Brilliant marks, and Discord Rich Presence.
</p>

<p align="center">
  <a href="https://github.com/Just-a0user/Lichess-Patches/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Just-a0user/Lichess-Patches?label=release"></a>
  <a href="https://github.com/Just-a0user/Lichess-Patches/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Just-a0user/Lichess-Patches/total"></a>
  <a href="https://github.com/Just-a0user/Lichess-Patches/commits/main"><img alt="Last commit" src="https://img.shields.io/github/last-commit/Just-a0user/Lichess-Patches"></a>
</p>

<p align="center">
  <img alt="Morphe patches" src="https://img.shields.io/badge/Morphe-patches-3DDC84?logo=android&logoColor=white">
  <a href="LICENSE"><img alt="GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-lightgrey"></a>
</p>

<p align="center"><sub>Copy of <a href="https://github.com/quwi26/Quwis-Patches">quwi26/Quwis-Patches</a> (GPL-3.0, itself a fork of <a href="https://github.com/ImNoammm/Noams-Morphe-Patches">Noam's Morphe Patches</a>). Original authors: ImNoammm, quwi26.</sub></p>

> New in this repo: the **Pattern Memory Coach**, a seventh patch that finds the mistakes you keep making in your own finished games. See [Pattern Memory Coach](#pattern-memory-coach).

<p align="center"><sub>If you found this project helpful, please consider giving it a ⭐ on GitHub!</sub></p>

## Install

1. On your phone, tap the button and Morphe Manager adds this repository as a patch source. It then finds new versions
   by itself.

   <a href="https://morphe.software/add-source?github=Just-a0user/Lichess-Patches"><img alt="Add to Morphe" src="docs/add-to-morphe.svg" width="200"></a>

   By hand: in [Morphe](https://morphe.software) Manager open the patch sources, tap **+**, keep **Remote** and enter
   `https://github.com/Just-a0user/Lichess-Patches`. If you imported the `.mpp` as a file before, remove that source, or
   every patch is listed twice. An update of the patches reaches chess.com once you patch it again.

   The bare file is still there too:
   [ChessCoach-Patches.mpp](https://github.com/Just-a0user/Lichess-Patches/releases/download/latest-build/ChessCoach-Patches.mpp).

2. Patch chess.com **4.10.40** (experimental, not tried on a phone yet), **4.10.33**, **4.10.31**, **4.10.29**, **4.10.28** or **4.10.27**. **Unlimited Game Review** and its
   two add-ons are selected by default; uncheck the add-ons for a plain Unlimited Game Review.

3. Sign in with an email and a password, not with Google - see
   [Signing in after patching](#signing-in-after-patching).

A **root mount** works too: Android keeps the stock app's manifest, so the settings screen opens in a dialog there
instead of a screen of its own, and the Lichess login page does the same. The app log screen, the crash screen,
the Discord login and Lichess's review in the app's own browser are separate screens and need a normally
installed patched app.

## What this fork adds

Seven patches, all for chess.com:

- **Great and Brilliant moves analysis** - marks chess.com's “!” and “!!” in a review by Local Stockfish or by
  Stockfish on your computer. Great is the engine's own best move when it was also the only one that kept the
  game good (PrathxmOp's `greatFind` rule, on the second-best line's expected points); Brilliant is a best or
  nearly best move that offers material for good: Stockfish plays the capture out, and the mark is only given
  when the material stays gone or it ends in mate. Tricky is a move that is not the best but leaves a single
  good reply (this fork's own rule; chess.com's is not public). Great and Tricky need two lines from the
  engine, so they have a switch in the settings; Lichess's own reviews stay as Lichess sends them. The settings list the brilliant moves the saved reviews found -
  chess.com counts its own Insights on its servers, and only for Diamond.

- **Unlimited Game Review** - the base. Game Review asks who reviews the game: chess.com, Lichess's servers
  (with your Lichess account) or, with Stockfish analysis, Stockfish on your phone, offline and without the
  daily limit. The phone and Lichess judge moves the Lichess way (?! ? ??, accuracy and centipawn loss) in
  chess.com's own review screen, and the phone marks the rest Best, Excellent or Good, as chess.com does.
  Reviews are saved, so a game opens straight away the next time. On chess.com 4.10.33 the coach also
  explains the moves in local reviews, with chess.com's own explanation engine reading the phone's
  Stockfish evaluations; the marks stay the phone's.

- **Game Review on your computer** - adds the fourth reviewer, “Stockfish on your computer”: instead of
  searching on the phone, the review is searched by [`sf-bridge`](#stockfish-on-your-computer) on your
  computer over the local network, with the same Stockfish 19 and the same Lichess-style marks. A review that
  took a minute on the phone takes seconds. It has its own depth (Fast 100k, Standard 300k, Deep 1M, Maximum
  5M nodes a move) and thread count, and a benchmark in the settings.

- **Pattern Memory Coach** - loads your recent games, analyses the ones chess.com has no review for with Stockfish
  on your phone or computer, and shows which mistakes you keep making, with puzzles from them
  ([details](#pattern-memory-coach)).

- **Arrows in reviews** - Arrows and Clear in Game Review's own bottom bar and on the Analysis boards, so arrows
  and marked squares can be drawn while analysing a game. Noam's **Arrows in games** stays separate.

- **Global Crash Handler** - if the app crashes, a screen of its own shows what went wrong, with the details
  ready to copy into a report. Turn it off for chess.com's usual crash dialog.

- **Discord Rich Presence** - shows what you are doing on chess.com in Discord: a game, a review, a puzzle
  or just browsing, plus how long you have been on. The account is connected once on Discord's own page
  in the browser, so no password is typed into chess.com and no computer is involved. Discord shows the
  activity under this bundle's own Discord application name, not chess.com, and while the phone is
  connected the status picked in the settings stays on every device. Switch it off under Sigma Patches.

> **The two add-ons** work only with **Unlimited Game Review from this bundle**: select it too. Two Unlimited
> Game Review patches, one from this bundle and one from Noam's or hyzor's, cannot be applied to the same app -
> they hook the same methods and share the same extension, so the second one fails.

The patches for other apps (Block Blast, Gboard, Geocaching) are **not** in this bundle.

The rest of the patches are Noam's work, kept here and brought up to chess.com 4.10.33, 4.10.31, 4.10.29,
4.10.28 and 4.10.27 by this fork:

- arrows in games
- board and accent colours, AMOLED black
- the website's Arcade animations
- custom Home and bottom bar
- time controls under a minute
- offline Stockfish analysis on the phone
- Lichess reviews and offline Lichess puzzles
- every bot unlocked
- no daily Play Coach limit, Premium content, no ads or rating prompts

All of it is switched on and off under **More → Sigma Patches**.

## Pattern Memory Coach

Der Coach sucht die Fehler, die du immer wieder machst, erklärt sie und macht Puzzles daraus. Er arbeitet nur mit
**fertigen** Partien.

![Puzzle-Raster, erklärter Fehler, Partien mit Genauigkeit und Bildschirmschoner](docs/coach.png)

**[In Morphe Manager hinzufügen](https://morphe.software/add-source?github=Just-a0user/Lichess-Patches)**, dann findet er
neue Versionen selbst. Danach Chess.com neu patchen. Ohne Quelle geht auch die
[Datei (.mpp)](https://github.com/Just-a0user/Lichess-Patches/releases/download/latest-build/ChessCoach-Patches.mpp).

### So geht's

1. Öffne **More → Sigma Patches**. Beim ersten Mal führt dich die Einrichtung durch Name, Partien, Stimme, Nacht-Analyse
   und Aussehen; jeden Schritt kannst du überspringen. Danach steht oben dein Coach. Deinen Chess.com-Namen holt er sich aus der App; findet
   er ihn nicht, fragt er einmal danach.
2. Er lädt deine letzten Partien von Chess.com (die öffentliche Schnittstelle, gesendet wird nur dein Name) und
   analysiert die neuen mit Stockfish auf dem Handy oder deinem Computer. Jede Partie wird auf dem Handy gespeichert.
   Partien aus dem Game Review zählen auch.
3. Der Bericht zeigt oben, was heute dran ist, und darunter drei Tabs: **Üben**, **Auswertung** und **Partien**. Er
   kennt deine häufigsten Fehler, den Trend, deine Eröffnungen und ob du dich in Zeitnot, bei sofort gespielten oder bei ruhigen Zügen vertust.
4. Klappt etwas nicht? Der **Selbsttest** unter **Hilfe** prüft jeden Teil auf deinem Handy und macht daraus einen Text zum
   Verschicken, ohne deinen Namen und deine Partien.

**Nur wiederholte Fehler:** Unter **Welche Partien** stellst du für jede Zeitkontrolle ein, ob einmalige Ausrutscher
wegfallen (bei Bullet ist das an). Wiederholt heißt: die gleiche Fehlerart in mindestens 3 deiner letzten 30 Partien
(einstellbar) oder der gleiche Fehler in genau der gleichen Stellung.

### Warum war der Zug schlecht?

- Der Coach nennt nicht nur die Taktik (Figur eingestellt, Gabel, Fesselung, Spieß, Matt), sondern auch den Grund
  dahinter: König in der Mitte, Rochade verpasst oder verspielt, Dame zu früh draußen, Bauernschutz geöffnet, eigene
  Figuren blockiert, Springer am Rand, König im Endspiel nicht benutzt und mehr. Danach sagt er, was der Gegner jetzt
  spielt und was der bessere Zug bringt.
- Ob ein Tausch, eine Gabel oder eine Fesselung wirklich etwas kostet, rechnet er an der Zugfolge von Stockfish nach.
- Zuerst steht nur ein kurzer Satz da, **Mehr dazu** zeigt den Rest.
- Die Gründe sind feste Regeln im Code, kein Sprachmodell. Passt keine Regel, sagt er das, statt etwas zu erfinden.
- In der Partieanalyse steht die Erklärung in Chess.coms eigener Sprechblase, ausführlich hinter **Erklären**. Der Knopf
  **Warum?** unten in der Leiste liest sie vor. Hat Chess.com die Partie analysiert, startet er dort eine Analyse mit
  Stockfish. Das Handy muss auf Deutsch gestellt sein.
- Beim Erklären spielt das Brett die Züge mit, über die der Coach gerade spricht: deinen Zug, die Antwort des Gegners und
  den besseren Zug. In der Partieanalyse geschieht das auf dem Brett, das dort offen ist.
- Wer eine Partie analysiert, fragt die App vor jeder Analyse. Stockfish und Chess.com sind immer dabei, dein Favorit
  steht oben. **Wechseln** unten in der Leiste ändert es in einer offenen Analyse.
- Mit dem Patch **Coach voice** sprechen eigene Offline-Stimmen: fünf Frauen und fünf Männer, wählbar unter
  **Puzzles und Stimme**. Ohne ihn spricht die deutsche Sprachausgabe des Handys. Die Stimmen sind
  [Supertonic 3](https://github.com/supertone-inc/supertonic) von Supertone (Modell unter OpenRAIL-M), abgespielt mit
  [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0).

### Fehler-Puzzles

- Die Kachel **Meine Fehler-Puzzles** im Tab **Taktikaufgaben** öffnet ein Raster mit kleinen Brettern, sortiert nach
  „heute wieder dran“ und „neu“ und filterbar nach Fehlerart.
- Du spielst sie auf den Seiten des Coaches, dort zählt jeder gleich gute Zug, oder auf Chess.coms Puzzle-Seite. Der Coach
  nutzt das Brett von Chess.com; lässt es sich nicht laden, nimmt er sein eigenes.
- Tipps kommen in drei Stufen: die Idee, die Figur, das Feld. Mit der Idee allein zählt das Puzzle noch als gelöst.
- Die Auswahl richtet sich danach, was dich am meisten kostet, und nach deinem Niveau (leicht, mittel, schwer).
- **Merken** hebt eine Stellung mit einer Notiz auf, **Teilen** gibt sie als FEN oder PGN weiter.
- Falsch gelöste kommen nach 1, 3, 7, 21 und 60 Tagen wieder, richtig gelöste einmal nach einer Woche. Dein Lichess-Rating ändert sich nicht.

### Nach der Partie

- **Fazit:** Hast du eine Partie beendet und verlassen, analysiert der Coach sie kurz und bietet dir unten in der App dein
  Fazit an: was gut war, dein teuerster Fehler und was du mitnimmst. Mit einem Tipp übst du genau diese Stellung.
  Abschaltbar unter **In der App**. Für ältere Partien steht es unter **Deine Partien**, mit Suche, Filtern und Notizen.
- **Rate den Zug:** An bis zu 5 wichtigen Stellen deiner Partie suchst du selbst den besten Zug, mit einem Versuch.
- **Abzeichen:** Acht Ziele in Bronze, Silber und Gold, zum Beispiel 5 Partien in Folge ohne eingestellte Dame.

### Tagesplan und Trainer

- **Lernplan:** sieben Stufen von „Nichts mehr einstellen“ bis „Sicheres Endspiel“. Weiter kommst du nur mit deinen echten
  Partien, zum Beispiel wenn du in 7 von 10 höchstens eine Figur eingestellt hast. Eine bestimmte Wertung verspricht er nicht.
- **Lektionen:** drei vorgemachte Beispiele zu jeder Stufe. Das erste zeigt dir der Coach, beim zweiten machst du den letzten
  Zug, das dritte löst du allein.
- **Partie als Film:** deine Partie in etwa zwei Minuten, mit Stimme und Stopps, an denen du den Zug selbst suchst.
- **Ab dem Fehler weiterspielen:** Du spielst ab der Stellung vor deinem teuersten Fehler neu, auf Wunsch gegen einen Gegner, der
  selbst Fehler macht.
- **Tagesplan:** etwa 10 Minuten: fällige Wiederholungen, neue Puzzles, das Thema deiner Stufe und eine Partie zum Raten. Alles
  gemischt, mit ruhigen Stellungen dazwischen. Vor jedem Zug sagst du erst, was los ist: etwas gewinnen, etwas retten oder
  normaler Zug (abschaltbar). Mit Serie und auf Wunsch einer täglichen Erinnerung; ab und zu darf ein Tag fehlen.
- **Warum nicht …?** Spiel bei einer Erklärung einen eigenen Zug, und der Coach zeigt mit Stockfish, was danach passiert.
- **Matt-Training:** Matts in einem und zwei Zügen, die du in deinen eigenen Partien verpasst hast.
- **Was ist zu holen?** Du tippst in Stellungen aus deinen Partien an, was man mit Gewinn schlagen kann, bei dir und beim Gegner.
- **Einfache Endspiele:** Matt mit zwei Türmen, Dame oder Turm und Bauernendspiele, gegen Stockfish mit voller Stärke.
- **Was droht der Gegner?** Du siehst die Stellung nach deinem Fehler und spielst die beste Antwort des Gegners.
- **Gewonnene Stellungen zu Ende spielen:** Partien, in denen du klar vorne warst und nicht gewonnen hast, spielst du gegen
  Stockfish weiter, in vier Stärken.
- **Eröffnungen:** Du spielst deine eigenen Eröffnungen Zug für Zug nach; die Antworten kommen aus deinen Partien.
- **Widget:** jeden Tag ein Puzzle aus deinen Partien auf dem Startbildschirm, mit deiner Serie.
- **Felder finden:** Der Coach nennt ein Feld, du tippst es an. So kannst du ihm beim Vorlesen besser folgen.
- **Gegner-Rückblick:** wie es gegen Leute lief, gegen die du öfter gespielt hast, und woran es lag.
- **Fortschritt:** Fehler pro Partie und Genauigkeit über die letzten 12 Wochen als Kurve.
- **Wochenbericht und Gegner-Muster:** was besser und schlechter wurde, ein Ziel für die nächste Woche, und gegen welche
  Eröffnungen und zu welcher Uhrzeit du am wenigsten holst.

### Sicherung

Unter **Sicherung** in den Coach-Einstellungen speicherst du Einstellungen, Übungsstand und analysierte Partien in eine
Datei und liest sie wieder ein. Partien kommen nur dazu, wenn du darin mitspielst; gibt es eine schon, bleibt die tiefere
Analyse. Zugangsdaten stehen nicht in der Datei.

### Genauigkeit

**Deine Partien** im Bericht zeigt jede analysierte Partie mit ihrer Genauigkeit. Hat Chess.com die Partie selbst
analysiert, gilt der Wert von Chess.com. Im Spielverlauf der Startseite trägt der Coach seinen Wert dort ein, wo Chess.com
keinen hat. Das hängt am Aufbau der App-Version; passt er nicht, bleibt die Liste, wie sie war.
**Genauigkeit fehlt? Diagnose kopieren** in den Coach-Einstellungen sammelt dann, was für die Reparatur fehlt.

### Stockfish auf dem Handy

Auf jedem schnellen Kern läuft ein eigenes Stockfish, jedes an einer anderen Stellung. Bei fester Tiefe ist das schneller
als eines mit vielen Threads. Am Tag bleibt ein Kern für die App frei. Der **Stockfish-Test** unter **Engine und Tiefe** misst
in etwa zehn Sekunden, wie viele auf deinem Handy am besten laufen; **Auto** richtet sich danach. Stockfish rechnet nur auf
dem Prozessor, nicht auf der GPU.

### Nacht-Analyse

Für alle Partien auf einmal, ohne Limit: tiefer als sonst, mit allen schnellen Kernen des Handys. Sie nimmt zuerst neue Partien und
rechnet dann ältere gründlicher nach. Was in einer Nacht nicht fertig wird, kommt in der nächsten dran.

- **Temperatur:** Vor jeder Stellung schaut sie auf die Akku-Temperatur und Androids eigene Hitzewarnung. Kurz vor deiner
  Grenze (36 bis 42 °C, Standard 40) rechnet sie mit halber Kraft, ab der Grenze macht sie Pause, bis es 4 Grad kühler ist.
- **Akku:** Standardmäßig läuft sie nur am Ladekabel. Bei wenig Akku macht sie Pause.
- **Im Hintergrund:** Eine Benachrichtigung zeigt Fortschritt, Temperatur und Restzeit und hat einen Knopf zum Beenden.
  Am Ende kommt das Ergebnis, ohne Ton. Bei einer Root-Installation (Mount) läuft sie nur bei offener App.
- **Im Vordergrund:** Uhr und Fortschritt fliegen wie das DVD-Logo über einen fast schwarzen Bildschirm, damit nichts
  einbrennt. Bewegst du das Handy, werden sie langsam, damit du sie lesen kannst. Abschaltbar.
- Jede fertige Partie wird sofort gespeichert. Während einer Live-Partie gegen einen Menschen macht sie Pause.

Der Coach braucht **Stockfish analysis**, **Lichess Puzzles** und **Arrows in reviews** aus diesem Bundle; sie kommen
automatisch mit. Er läuft nie während einer Partie gegen einen Menschen. Die Kernlogik hat einen Selbsttest, der bei jedem
Build läuft. Die Seiten wurden in einer Android-Testumgebung geöffnet, aber nicht auf jedem Gerät geprüft.

## Fair play

This bundle is for analysing games that are already over: Game Review, the analysis boards, the game explorer and
finished games. It adds no engine help during a live game. The Stockfish features are gated to those screens, and a
fair-play gate stops the analysis flow while a game against a person is on screen. The engine itself stays on your
phone or on your computer - no position is sent to a third-party analysis service.

The GPL-3.0 licence lets anyone fork this code. That does not mean I support what a fork does with it. I do not
support, endorse or help with forks and derivatives that add in-game engine hints, best-move arrows during live
games, or any other form of engine assistance, whether on chess.com or anywhere else. A fork like that is its
author's work, not this project, and I will not merge such changes here.

**Risk of patching at all:** chess.com's terms forbid modifying its app, so an account that uses a patched app can be
restricted or closed, whatever the patch does. Everything in this bundle is used at your own risk, and patched APKs
should not be shared.

A reminder for anyone tempted: chess.com's fair-play detection is well trained against cheaters. It does not look
for a patched APK - it looks at the moves, the timing and the history of an account, and it has years of data on
engine-assisted play. Accounts get closed, ratings and titles get removed, and a patched app does not hide that.
Engine help in a rated or live game is cheating, and it is against chess.com's rules.

## Signing in after patching

**Sign in with Google** does not work in a patched app, and neither do Log In With Facebook or Sign in with
Apple. A patched app is signed with a different certificate, and Google uses the package name and the SHA-1 of
that certificate to check that the sign-in comes from chess.com's own app. The check runs on Google's side,
against chess.com's project, so nothing on the phone can fix it: a different Google account, Google Play services
and MicroG all end at the same refusal (a normally installed MicroG cannot serve Sign in with Google at all -
only a system install gets that far - and even then the certificate would not match). **Clone Chess.com** adds
one more mismatch, because it changes the package name as well.

To get in, add a password to the account once and then use it in the app:

1. open [chess.com](https://www.chess.com) in a browser and sign in the way you always do
   (Google, Facebook or Apple);
2. go to **Settings → All Settings → Account** and add an email and a password for future sign-ins;
3. in the patched app, log in with that email (or username) and password.

If the account already has a password, the usual **Forgot password?** email works as well.

## Discord Rich Presence

**More → Sigma Patches → Discord Rich Presence → Connect Discord** opens Discord's own page in the browser.
After **Authorize**, the app comes back connected and friends see what you are doing on your profile:

- the screen you are on - a game, a review, a puzzle, a lesson or just browsing - and how long you have been on;
- the card reads **Playing Chess.com**, under this bundle's own Discord application;
- while the phone is connected, the status picked in the settings (Online, Idle or Do Not Disturb) stays on every
  device you use. **Invisible** is not offered, because it would hide the activity too.

No password is typed into chess.com and no computer is involved: the page is Discord's own, and the app keeps the
token Discord gives it. Only the line above is sent - not the moves, the opponent or the result, and no chess.com
account is linked. The connection can be removed at any time with **Disconnect** in the same settings page, or in
Discord under **Settings → Authorized Apps**.

The phone needs a working route to Discord, the same as the Discord app itself. The activity disappears when
chess.com is closed, because the session lives only while the app does.

## Stockfish on your computer

The computer runs `sf-bridge`, which starts a Stockfish per connection and passes UCI through a plain TCP socket:

```
server: sf-bridge 1 cores 12
client: auth <token>
server: auth ok
... plain UCI from there
```

Patch your app with **Unlimited Game Review** and **Game Review on your computer** from this bundle, then in the app:
**More → Sigma Patches → Game Review on your computer**, and fill in

- **Computer address** - `192.168.1.10:7892` (the computer's address on the same Wi-Fi), or press **Find on the network** and let the app fill it in;
- **Token** - the one sf-bridge prints when it starts (`token.txt` next to it);
- **Find on the network** - from the patch of the same name: sweeps this Wi-Fi on the bridge's port and fills the address in, so it never has to be read off ipconfig; addresses that worked are kept and tried first next time;
- **Computer Stockfish depth** - its own budget, apart from the phone's;
- **Computer Stockfish threads** - Auto uses every core the computer reports, with 32 MB of hash each.

Press **Test the connection**; it should answer “The computer answered: its Stockfish is ready.”
**Benchmark your computer** then runs 100k, 300k, 1M and 5M nodes on one position each, over one engine,
with the start-up time kept separate — on an i5-12450H that is 0.55 s to start and 0.08 / 0.12 / 0.28 /
1.16 s for the four budgets. The review chooser offers **Stockfish on your computer** next to chess.com,
Local Stockfish and Lichess.

### The bridge itself

It is in [`bridge/`](bridge/README.md) of this repository: one `server.js` with no dependencies, plus
`test-tcp.mjs` and `bench-tcp.mjs` to check it from a terminal. In short:

1. Install [Node.js](https://nodejs.org) and download [Stockfish](https://stockfishchess.org/download/);
2. put `server.js` and `stockfish.exe` in one folder and run `node server.js`;
3. allow TCP 7892 through the firewall (the exact command is in [bridge/README.md](bridge/README.md));
4. type the address and the token it prints into the app, and press **Test the connection**.

Nothing is sent anywhere else: the bridge only waits for your phone on your own network, and the
phone talks to your computer on that network only.

## Credits

Most patches are [Noam's](https://github.com/ImNoammm/Noams-Morphe-Patches) (GPL-3.0), which itself builds on
PrathxmOp's work. Without Noam's Morphe Patches this project would not exist: the patch tree and extension
started as his work, and this fork adds the features listed above, including the computer reviewer, Arrows
in reviews, Discord Rich Presence and the chess.com 4.10.33, 4.10.31, 4.10.29, 4.10.28 and 4.10.27
updates. The chess.com 4.10.27 support follows
[hyzor's port](https://github.com/hyzor/hyzor-morphe-patches) (GPL-3.0) of the same patches. The crash screen
is [PrathxmOp's crash handler](https://github.com/PrathxmOp/Prathxm-Patches) (GPL-3.0), renamed so Morphe sees
it as the same patch when both bundles are added. The pieces on the coach's board are the cburnett set by Colin M.L.
Burnett (GPLv2+), taken from [chessground](https://github.com/lichess-org/chessground). The icons in
the settings and the coach are [Material Symbols](https://github.com/google/material-design-icons) (Apache-2.0). Discord Rich Presence follows the OAuth2 and gateway recipe of
[ArchiveTune](https://github.com/rukamori/ArchiveTune) (GPL-3.0), rewritten for this extension. If you want the
patches for other apps too, use Noam's own source.

## Building

```
./gradlew :patches:generatePatchesList   # patch list, then...
./gradlew :patches:buildAndroid          # ...the bundle with classes.dex (assemble alone has no dex)
```

The bundle lands in `patches/build/libs/patches-<version>.mpp`. Building needs JDK 21+, the Android SDK
(`ANDROID_HOME`), and GitHub Packages credentials for the Morphe plugin (`gpr.user` / `gpr.key` in
`~/.gradle/gradle.properties`).

Without a local setup, the **Build patches** workflow (`.github/workflows/build.yml`) does all of it on every push to
`main` and publishes `ChessCoach-Patches.mpp` under the `latest-build` release. When the patches changed, it also makes a
versioned release and updates `patches-bundle.json`, which Morphe Manager reads (`tools/release.py`).
