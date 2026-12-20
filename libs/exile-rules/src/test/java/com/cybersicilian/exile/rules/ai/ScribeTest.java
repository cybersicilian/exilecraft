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
import java.util.Map;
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

    @Test
    void callerCancellationDoesNotAbandonAnAlreadyPaidCheck() {
        var draft = new CompletableFuture<Optional<Piece>>();
        var pending = new ArrayList<CompletableFuture<?>>();
        Answers answers = new Answers() {
            final Answers kept = Answers.inMemory();
            public Optional<String> get(String hash) { return kept.get(hash); }
            public void put(String hash, String text) { kept.put(hash, text); }
            public void pending(String hash, String template, CompletableFuture<?> result) {
                assertEquals(TEMPLATE, template);
                pending.add(result);
            }
        };
        var s = scribe((sheet, brief, notes) -> draft, YES, budget(1, 1), answers);
        var caller = s.write(SHEET, "one line", TEMPLATE);
        caller.cancel(false);
        assertEquals(1, pending.size());
        assertFalse(pending.getFirst().isDone());
        assertEquals(Source.TEMPLATE_OFF, s.write(SHEET, "over budget", TEMPLATE).join().source());
        draft.complete(Optional.of(TRUE));
        assertTrue(pending.getFirst().isDone());
        assertEquals(TRUE.text(), s.write(SHEET, "one line", TEMPLATE).join().text());
        assertEquals(1, pending.size());
    }

    @Test
    void cancelledBatchOwnerCannotCancelOtherReadersOrTheCheck() {
        var gate = new CompletableFuture<Map<String, Optional<Piece>>>();
        var money = budget(6, 6);
        var store = Answers.inMemory();
        var s = scribe(new Fake(), YES, money, store);
        var a = new Scribe.Request(SHEET, "same", TEMPLATE);
        var batch = s.writeLater(List.of(a, a), work -> gate, true);
        assertTrue(batch.getFirst().cancel(false));
        var ordinary = s.write(SHEET, "same", "other");
        var later = s.writeLater(List.of(a), work -> { throw new AssertionError("second batch"); }).getFirst();
        assertFalse(ordinary.isDone(), "a live reader waits for the checked text");
        assertEquals(Source.STORED, scribe(new Fake(), YES, money, store).write(SHEET, "same", TEMPLATE).join().source());
        gate.complete(Map.of(Requests.hash("claude-opus-5-5", SHEET, "same"), Optional.of(TRUE)));
        for (var reader : List.of(batch.getLast(), ordinary, later)) {
            assertEquals(Source.WRITTEN, reader.join().source());
            assertEquals(TRUE.text(), reader.join().text());
        }
        assertEquals(TRUE.text(), s.write(SHEET, "same", TEMPLATE).join().text());
        assertEquals(1, money.usedInWorld());
    }

    @Test
    void overlappingOrdinaryCallsShareTheDebitButNotTheFallbackAndCanRetry() {
        var gate = new CompletableFuture<Optional<Piece>>();
        var money = budget(4, 4);
        var s = scribe((sheet, brief, notes) -> money.usedInWorld() == 1
                ? gate : CompletableFuture.completedFuture(Optional.of(TRUE)), YES, money, Answers.inMemory());
        var owner = s.write(SHEET, "same", "first");
        var other = s.write(SHEET, "same", "second");
        var batch = s.writeLater(List.of(new Scribe.Request(SHEET, "same", "third")),
                work -> { throw new AssertionError("unexpected batch"); }).getFirst();
        assertEquals(1, money.usedInWorld());
        owner.cancel(false);
        gate.complete(Optional.empty());
        assertEquals("second", other.join().text());
        assertEquals("third", batch.join().text());
        assertEquals(Source.WRITTEN, s.write(SHEET, "same", TEMPLATE).join().source());
        assertEquals(2, money.usedInWorld());
    }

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
    void noCheckMeansNoDraftAndASilentJudgeGetsNoRewrite() {
        Answers store = Answers.inMemory();
        Budget budget = budget(5, 5);
        Fake writer = new Fake(TRUE, TRUE);
        Scribe off = scribe(writer, ClaimJudge.NONE, budget, store);
        assertEquals(Source.TEMPLATE_OFF, off.write(SHEET, "off", TEMPLATE).join().source());
        assertEquals(0, budget.usedInWorld());
        ClaimJudge silent = (s, p) -> CompletableFuture.completedFuture(List.of());
        var first = scribe(writer, silent, budget, store).write(SHEET, "try", TEMPLATE).join();
        assertEquals(Source.TEMPLATE_OFF, first.source());
        assertEquals(1, writer.notes.size());
        assertEquals(1, budget.usedInWorld());
    }

    private static ClaimJudge oneCheck() {
        return new ClaimJudge() {
            @Override public int checksRemaining() { return 1; }
            @Override public CompletableFuture<List<Verdict>> judge(Sheet sheet, Piece piece) {
                return YES.judge(sheet, piece);
            }
        };
    }

    @Test
    void pendingDraftReservesTheLastCheckAcrossBatchesAndUrgentCalls() {
        var gate = new CompletableFuture<Map<String, Optional<Piece>>>();
        var money = budget(6, 6);
        var store = Answers.inMemory();
        var s = scribe(new Fake(TRUE), oneCheck(), money, store);
        var a = new Scribe.Request(SHEET, "a", TEMPLATE);
        var b = new Scribe.Request(SHEET, "b", TEMPLATE);
        var waiting = s.writeLater(List.of(a), work -> gate, true);
        var other = s.writeLater(List.of(b), work -> { throw new AssertionError("second paid batch"); }, true);
        assertEquals(Source.TEMPLATE_OFF, other.getFirst().join().source());
        assertEquals(Source.TEMPLATE_OFF, s.write(SHEET, "urgent", TEMPLATE).join().source());
        assertTrue(store.get(Requests.hash("claude-opus-5-5", SHEET, "b")).isEmpty());
        assertEquals(1, money.usedInWorld());
        gate.completeExceptionally(new IllegalStateException());
        assertEquals(Source.TEMPLATE_OFF, waiting.getFirst().join().source());
        assertEquals(Source.WRITTEN, s.write(SHEET, "urgent", TEMPLATE).join().source());
        assertEquals(2, money.usedInWorld());
    }

    @Test
    void failedWriterAndRejectedFactsReleaseTheirCheckBeforeRetry() {
        var money = budget(4, 4);
        var fake = new Fake(INVENTED_DATE, TRUE);
        Writer throwsOnce = (sheet, brief, notes) -> {
            if (brief.equals("throw")) throw new IllegalStateException();
            if (brief.equals("fail")) return CompletableFuture.failedFuture(new IllegalStateException());
            return fake.write(sheet, brief, notes);
        };
        var s = scribe(throwsOnce, oneCheck(), money, Answers.inMemory());
        assertEquals(Source.TEMPLATE_OFF, s.write(SHEET, "throw", TEMPLATE).join().source());
        assertEquals(Source.TEMPLATE_OFF, s.write(SHEET, "fail", TEMPLATE).join().source());
        assertEquals(Source.REWRITTEN, s.write(SHEET, "retry", TEMPLATE).join().source());
        assertEquals(4, money.usedInWorld());
    }

    @Test
    void checkCapacityAppliesOnlyToNewDistinctDrafts() {
        ClaimJudge one = oneCheck();
        Answers store = Answers.inMemory();
        Budget budget = budget(5, 5);
        var a = new Scribe.Request(SHEET, "a", TEMPLATE);
        var b = new Scribe.Request(SHEET, "b", TEMPLATE);
        var results = scribe(new Fake(), one, budget, store).writeLater(List.of(a, a, b), batch -> {
            assertEquals(1, batch.size());
            return CompletableFuture.completedFuture(Map.of(batch.getFirst().id(), Optional.of(TRUE)));
        }, true);
        assertEquals(Source.WRITTEN, results.get(1).join().source());
        assertEquals(Source.TEMPLATE_OFF, results.getLast().join().source());
        assertTrue(store.get(Requests.hash("claude-opus-5-5", SHEET, "b")).isEmpty());
        var replay = scribe(new Fake(), ClaimJudge.NONE, budget, store).writeLater(List.of(a, b),
                batch -> { throw new AssertionError("uncheckable batch"); });
        assertEquals(Source.STORED, replay.getFirst().join().source());
        assertEquals(Source.TEMPLATE_OFF, replay.getLast().join().source());
        assertEquals(1, budget.usedInWorld());
    }

    @Test
    void batchMapsResultsByHashAndFallsBackForMissingAnswers() {
        Budget budget = budget(2, 2);
        Answers store = Answers.inMemory();
        Scribe s = scribe(new Fake(), YES, budget, store);
        CompletableFuture<Map<String, Optional<Piece>>> response = new CompletableFuture<>();
        List<BatchWriter.Request> submitted = new ArrayList<>();
        List<Scribe.Request> requests = List.of(new Scribe.Request(SHEET, "one", TEMPLATE),
                new Scribe.Request(SHEET, "two", TEMPLATE), new Scribe.Request(SHEET, "three", TEMPLATE));
        List<CompletableFuture<Written>> results = s.writeLater(requests, batch -> {
            submitted.addAll(batch);
            return response;
        }, true);
        assertEquals(2, submitted.size());
        assertFalse(results.get(0).isDone());
        Budget restarted = new Budget(2, 4, budget.snapshot(), () -> 0L);
        assertFalse(restarted.tryTake());
        Scribe reopened = scribe(new Fake(), YES, budget(5, 5), store);
        var restored = reopened.writeLater(requests.subList(0, 2), batch -> {
            throw new AssertionError("submitted paid drafts twice");
        }, true);
        assertEquals(TEMPLATE, restored.getFirst().join().text());
        assertEquals(Source.STORED, restored.getLast().join().source());
        Budget tomorrow = new Budget(2, 3, budget.snapshot(), () -> 86_400_000L);
        assertTrue(tomorrow.tryTake());
        assertFalse(tomorrow.tryTake());
        assertEquals(Source.TEMPLATE_OFF, results.get(2).join().source());
        response.complete(Map.of(submitted.get(1).id(), Optional.of(TRUE)));
        assertEquals(Source.TEMPLATE_OFF, results.get(0).join().source());
        assertEquals(TRUE.text(), results.get(1).join().text());
        assertEquals(2, budget.usedInWorld());
        assertEquals(Source.STORED, s.write(SHEET, "two", TEMPLATE).join().source());
    }

    @Test
    void duplicateDraftsShareOneRewriteAndKeepTheirOwnFallback() {
        Fake writer = new Fake(INVENTED_DATE);
        Budget budget = budget(4, 4);
        Scribe s = scribe(writer, YES, budget, Answers.inMemory());
        var requests = List.of(new Scribe.Request(SHEET, "same", "one"), new Scribe.Request(SHEET, "same", "two"));
        var results = s.writeLater(requests, batch -> {
            assertEquals(1, batch.size());
            return CompletableFuture.completedFuture(Map.of(batch.getFirst().id(), Optional.of(INVENTED_DATE)));
        });
        assertEquals("one", results.getFirst().join().text());
        assertEquals("two", results.getLast().join().text());
        assertEquals(Source.TEMPLATE_FAILED, results.getLast().join().source());
        assertEquals(1, writer.notes.size());
        assertEquals(2, budget.usedInWorld());
    }

    @Test
    void failedBatchCompletesEveryRequest() {
        Scribe s = scribe(new Fake(), YES, budget(3, 3), Answers.inMemory());
        var requests = List.of(new Scribe.Request(SHEET, "first", "one"), new Scribe.Request(SHEET, "second", "two"));
        var failed = s.writeLater(requests, batch -> CompletableFuture.failedFuture(new IllegalStateException()));
        assertEquals("one", failed.getFirst().join().text());
        assertEquals("two", failed.getLast().join().text());
        var thrown = s.writeLater(requests, batch -> { throw new IllegalStateException(); });
        assertEquals(Source.TEMPLATE_OFF, thrown.getFirst().join().source());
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
