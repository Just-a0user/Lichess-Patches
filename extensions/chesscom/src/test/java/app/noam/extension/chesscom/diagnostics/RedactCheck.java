package app.noam.extension.chesscom.diagnostics;

/** What a report may show about someone: nothing. Without a test framework. */
public final class RedactCheck {
    private static int failures;

    public static void main(String[] args) {
        link("https://www.chess.com/member/Some_Body", "https://www.chess.com/member/<name>");
        link("https://www.chess.com/stats/live/rapid/somebody/0", "https://www.chess.com/stats/live/rapid/<name>/0");
        link("https://www.chess.com/games/archive/somebody?page=2", "https://www.chess.com/games/archive/<name>?page=…");
        link("https://www.chess.com/messages/compose/somebody", "https://www.chess.com/messages/compose/<name>");
        link("https://lichess.org/@/Somebody/all#2", "https://lichess.org/@/<name>/all#…");
        link("https://name:secret@host.example/a", "https://…@host.example/a");
        link("https://a.example/b?code=abc&state=de&x", "https://a.example/b?code=…&state=…&x");
        link("https://a.example/cb#access_token=abc;y=2", "https://a.example/cb#access_token=…;y=…");
        link("https://a.example/mail/a.b+c%40example.org", "https://a.example/mail/<mail>");
        link("https://a.example/game/123e4567-e89b-12d3-a456-426614174000", "https://a.example/game/123e4567-e89b-12d3-a456-426614174000");
        link("https://www.chess.com/game/live/123456789012", "https://www.chess.com/game/live/123456789012");
        link("data:text/plain;base64,QUJD", "data:… (27 Zeichen)");
        link("javascript:alert(1)", "javascript:… (19 Zeichen)");
        link(null, "null");
        check("is a link", Redact.isLink("https://a.example") && Redact.isLink("/a") && !Redact.isLink("a b://c") && !Redact.isLink("ab")
            && !Redact.isLink(null));

        trace("java.io.IOException: no answer from https://api.chess.com/pub/player/somebody/games/archives?token=abc",
            "java.io.IOException: no answer from https://api.chess.com/pub/player/<name>/games/archives?token=…");
        trace("Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N", "Bearer <87 Zeichen>");
        trace("key QxTzRmNpLkJhGfDsWqEyUiOp and 0123456789abcdef0123456789abcdef", "key <24 Zeichen> and <32 Zeichen>");
        trace("mail to some.body@example.co.uk, twice", "mail to <mail>, twice");
        for (String kept : new String[]{"", "\tat com.chess.features.a1b2c3d4e5f6g7h8i9j0k1l2m3.b(SourceFile:12)",
                "12-22 10:00:01.123  1  2 E AndroidRuntime: \tat com.chess.ChessboardV2PositionFactoryImpl.a(X:1)",
                "kotlinx.coroutines.JobCancellationException: Parent job is Cancelling; job=StandaloneCoroutine{Cancelling}@1f",
                "Caused by: java.lang.IndexOutOfBoundsException: Index 3 out of bounds for length 3",
                "GAME_REVIEW_READY_TO_BE_OPENED", "--------- beginning of crash and a line of ------------------------------",
                "Lichess answered 503", "two\nlines\n"}) {
            trace(kept, kept);
        }
        long start = System.nanoTime();
        StringBuilder dashes = new StringBuilder();
        for (int i = 0; i < 40_000; i++) dashes.append("aB-");
        Redact.trace(dashes + "1");
        check("a long line takes no time", System.nanoTime() - start < 2_000_000_000L);
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static void link(String link, String expected) {
        String got = Redact.link(link);
        check(link + " -> " + got, got.equals(expected));
    }

    private static void trace(String text, String expected) {
        String got = Redact.trace(text);
        check(text + " -> " + got, got.equals(expected));
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name.replace("\n", "\\n"));
        if (!ok) failures++;
    }
}
