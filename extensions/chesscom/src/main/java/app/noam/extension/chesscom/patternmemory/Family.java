package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The few kinds of mistakes that decide beginners' games; each stands for several of {@link Motif}. Plain Java. */
enum Family {
    LOST("Figur eingestellt"), THREAT("Drohung übersehen"), GIFT("Geschenk liegen gelassen"), MATE("Matt übersehen"),
    OTHER("Ungenaue Züge");

    static final class Group {
        final Family family;
        int count, recent, earlier;
        String trend = "";
        /** The costliest first. */
        final List<Puzzle> examples = new ArrayList<>();

        Group(Family family) {
            this.family = family;
        }
    }

    final String label;

    Family(String label) {
        this.label = label;
    }

    static Family of(Motif motif) {
        switch (motif) {
            case HANGING_PIECE: case BAD_TRADE: return LOST;
            case IGNORED_THREAT: case ALLOWED_ATTACK: case ALLOWED_FORK: case ALLOWED_PIN: case ALLOWED_SKEWER: return THREAT;
            case MISSED_CAPTURE: case MISSED_TACTIC: return GIFT;
            case MISSED_MATE: case ALLOWED_MATE: return MATE;
            default: return OTHER;
        }
    }

    /** The report's mistakes by family, the most frequent first and the rest at the end. */
    static List<Group> of(PatternMiner.Report report) {
        Group[] groups = new Group[values().length];
        for (PatternMiner.Pattern pattern : report.patterns) {
            int at = of(pattern.motif).ordinal();
            if (groups[at] == null) groups[at] = new Group(values()[at]);
            groups[at].count += pattern.count;
            groups[at].recent += pattern.recent;
            groups[at].earlier += pattern.earlier;
            groups[at].examples.addAll(pattern.examples);
        }
        List<Group> found = new ArrayList<>();
        for (Group group : groups) {
            if (group == null) continue;
            group.trend = Texts.trend(group.recent, report.recentMoves, group.earlier, report.moves - report.recentMoves);
            Collections.sort(group.examples, (a, b) -> Float.compare(b.loss, a.loss));
            found.add(group);
        }
        Collections.sort(found, (a, b) -> (a.family == OTHER) != (b.family == OTHER) ? a.family == OTHER ? 1 : -1
            : Integer.compare(b.count, a.count));
        return found;
    }
}
