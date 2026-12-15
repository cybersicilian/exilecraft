package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.ai.ClaimJudge.Stance;
import com.cybersicilian.exile.rules.ai.ClaimJudge.Verdict;
import com.cybersicilian.exile.rules.ai.Scribe.Source;
import com.cybersicilian.exile.rules.ai.Scribe.Written;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class ScribeTest {
    private static final String TEMPLATE = "A house lost its sword.";
    private static final Sheet SHEET = new Sheet("questline", List.of("Maren Holt", "House Holt", "Greywater"),
            List.of(new Sheet.Fact("event:412", "Maren Holt lost the sword of House Holt at Greywater with 40 dead.", "the 3rd of Thaw, 212"),
                    new Sheet.Fact("event:9", "House Holt holds Greywater.", "")),
            Optional.of("Maren Holt"), "dry", List.of());

    private static final Piece TRUE = new Piece("The sword of House Holt was lost at Greywater in 212, and 40 fell with it.",
            List.of(new Piece.Claim("the sword was lost at Greywater", "event:412")));
    private static final Piece INVENTED_NAME = new Piece("The sword was lost at Greywater by old Tobren.",
            List.of(new Piece.Claim("the sword was lost at Greywater", "event:412")));
    private static final Piece INVENTED_DATE = new Piece("The sword was lost at Greywater in 213.",
            List.of(new Piece.Claim("the sword was lost at Greywater", "event:412")));

    private static final ClaimJudge YES = (s, p) -> CompletableFuture.completedFuture(
            p.claims().stream().map(c -> new Verdict(Stance.SUPPORTS, 0.9)).toList());
    private static final ClaimJudge UNSURE = (s, p) -> CompletableFuture.completedFuture(
            p.claims().stream().map(c -> new Verdict(Stance.SUPPORTS, 0.6)).toList());

    /** A writer that hands out its pieces in order and keeps the notes it was given. */
    private static final class Fake implements Writer {
        final List<Piece> pieces;
        final List<String> notes = new ArrayList<>();

        Fake(Piece... pieces) {
            this.pieces = new ArrayList<>(List.of(pieces));
        }

        @Override
        public CompletableFuture<Optional<Piece>> write(Sheet sheet, String brief, String note) {
            notes.add(note);
            return CompletableFuture.completedFuture(pieces.isEmpty() ? Optional.empty() : Optional.of(pieces.remove(0)));
        }
    }

    private static Scribe scribe(Writer w, ClaimJudge j, Budget b, Answers a) {
        return new Scribe("claude-opus-5-5", w, j, b, a);
    }

    private static Budget budget(int day, int world) {
        return new Budget(day, world, 0, () -> 0L);
    }

    @Test
    void theCodePassNamesAnInventedNameNumberAndFact() {
        assertTrue(FactCheck.problems(SHEET, TRUE).isEmpty(), FactCheck.problems(SHEET, TRUE).toString());
        assertEquals(List.of("the name Tobren is not on the sheet"), FactCheck.problems(SHEET, INVENTED_NAME));
        assertEquals(List.of("the number 213 is not on the sheet"), FactCheck.problems(SHEET, INVENTED_DATE));
        Piece noFact = new Piece("The sword was lost.", List.of(new Piece.Claim("the sword was lost", "event:77")));
        assertEquals(1, FactCheck.problems(SHEET, noFact).size());
        assertFalse(FactCheck.problems(SHEET, new Piece("The sword was lost.", List.of())).isEmpty(), "a claim list is owed");
    }

    @Test
    void aPossessiveAndASentenceOpenerAreNotInventedNames() {
        Piece p = new Piece("Greywater's dead were counted. Nobody found the sword of Holt.",
                List.of(new Piece.Claim("the sword was lost", "event:412")));
        assertTrue(FactCheck.problems(SHEET, p).isEmpty(), FactCheck.problems(SHEET, p).toString());
    }

    @Test
    void aTruePieceIsWrittenKeptAndNeverAskedAgain() {
        Fake fake = new Fake(TRUE);
        Answers store = Answers.inMemory();
        Budget budget = budget(5, 5);
        Scribe s = scribe(fake, YES, budget, store);
        Written first = s.write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.WRITTEN, first.source());
        assertEquals(TRUE.text(), first.text());
        Written again = s.write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.STORED, again.source());
        assertEquals(TRUE.text(), again.text());
        assertEquals(1, budget.usedInWorld(), "the stored answer spends nothing");
        assertEquals(1, fake.notes.size());
    }

    @Test
    void anInventedNameIsRewrittenOnceWithWhatWasWrong() {
        Fake fake = new Fake(INVENTED_NAME, TRUE);
        Written w = scribe(fake, YES, budget(5, 5), Answers.inMemory()).write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.REWRITTEN, w.source());
        assertEquals(TRUE.text(), w.text());
        assertEquals(List.of("", "the name Tobren is not on the sheet"), fake.notes);
    }

    @Test
    void twoFailuresShowTheTemplateAndKeepIt() {
        Fake fake = new Fake(INVENTED_NAME, INVENTED_DATE, TRUE);
        Answers store = Answers.inMemory();
        Scribe s = scribe(fake, YES, budget(5, 5), store);
        Written w = s.write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.TEMPLATE_FAILED, w.source());
        assertEquals(TEMPLATE, w.text());
        assertEquals(2, w.rejected().size());
        assertEquals(Source.STORED, s.write(SHEET, "one line", TEMPLATE).join().source(), "it is not asked a third time");
        assertEquals(2, fake.notes.size());
    }

    @Test
    void aClaimTheJudgeIsUnsureOfFailsThePiece() {
        Written w = scribe(new Fake(TRUE, TRUE), UNSURE, budget(5, 5), Answers.inMemory()).write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.TEMPLATE_FAILED, w.source());
        assertFalse(FactCheck.kept(TRUE, List.of(new Verdict(Stance.CONTRADICTS, 1.0))));
        assertFalse(FactCheck.kept(TRUE, List.of()), "a silent judge keeps nothing");
        assertTrue(FactCheck.kept(TRUE, List.of(new Verdict(Stance.SUPPORTS, FactCheck.KEEP))));
    }

    @Test
    void noWriterOrNoBudgetMeansTheTemplateAndNothingKept() {
        Answers store = Answers.inMemory();
        Written off = scribe(Writer.NONE, YES, budget(5, 5), store).write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.TEMPLATE_OFF, off.source());
        assertTrue(off.template());
        Fake fake = new Fake(TRUE);
        Written broke = scribe(fake, YES, budget(0, 5), store).write(SHEET, "one line", TEMPLATE).join();
        assertEquals(Source.TEMPLATE_OFF, broke.source());
        assertTrue(fake.notes.isEmpty(), "no call past the cap");
        assertTrue(store.get(Requests.hash("claude-opus-5-5", SHEET, "one line")).isEmpty(), "it can be written another day");
    }

    @Test
    void theBudgetHoldsADayCapAndAWorldCap() {
        long[] now = {0L};
        Budget b = new Budget(2, 3, 0, () -> now[0]);
        assertTrue(b.tryTake());
        assertTrue(b.tryTake());
        assertFalse(b.tryTake(), "the day is spent");
        now[0] = 86_400_000L;
        assertTrue(b.tryTake(), "a new day");
        assertFalse(b.tryTake(), "the world is spent");
        assertEquals(3, b.usedInWorld());
    }

    @Test
    void theHashChangesWithAnyFactBriefOrModel() {
        String h = Requests.hash("m", SHEET, "one line");
        assertEquals(h, Requests.hash("m", SHEET, "one line"));
        assertNotEquals(h, Requests.hash("m2", SHEET, "one line"));
        assertNotEquals(h, Requests.hash("m", SHEET, "two lines"));
        Sheet other = new Sheet(SHEET.kind(), SHEET.names(), SHEET.facts().subList(0, 1), SHEET.teller(), SHEET.voice(), SHEET.tags());
        assertNotEquals(h, Requests.hash("m", other, "one line"));
    }
}
