package com.cybersicilian.exile.rules.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * One written piece, start to finish (docs/exile-ai.md rules 2, 4 and 5; #1656): read the store; else spend the
 * budget, ask the writer, run the code pass and then the judge; a failing piece is rewritten once with what was wrong;
 * if that fails too, the template is used. No writer, no budget, a failed call or a silent judge all end in the
 * template. A checked answer is kept, and so is a template that stood in for a piece that failed twice; a template
 * shown because the service was off or out of budget is not, so the piece can be written on a later day.
 */
public final class Scribe {
    private final String model;
    private final Writer writer;
    private final ClaimJudge judge;
    private final Budget budget;
    private final Answers answers;

    public Scribe(String model, Writer writer, ClaimJudge judge, Budget budget, Answers answers) {
        this.model = model;
        this.writer = writer;
        this.judge = judge;
        this.budget = budget;
        this.answers = answers;
    }

    /** How a text came to be. */
    public enum Source { STORED, WRITTEN, REWRITTEN, TEMPLATE_FAILED, TEMPLATE_OFF }

    public record Written(String text, Source source, List<String> rejected) {
        public Written {
            rejected = List.copyOf(rejected);
        }

        public boolean template() {
            return source == Source.TEMPLATE_FAILED || source == Source.TEMPLATE_OFF;
        }
    }

    /** The text for this sheet and brief; {@code template} is what stands when nothing better passes the check. */
    public CompletableFuture<Written> write(Sheet sheet, String brief, String template) {
        String hash = Requests.hash(model, sheet, brief);
        Optional<String> stored = answers.get(hash);
        if (stored.isPresent()) return CompletableFuture.completedFuture(new Written(stored.get(), Source.STORED, List.of()));
        return attempt(sheet, brief, "").<Written>thenCompose(first -> {
            if (first.off()) return done(template, Source.TEMPLATE_OFF, List.of());
            if (first.problems().isEmpty()) return keep(hash, first.text(), Source.WRITTEN, List.of());
            return attempt(sheet, brief, String.join("; ", first.problems())).<Written>thenCompose(second -> {
                if (!second.off() && second.problems().isEmpty()) return keep(hash, second.text(), Source.REWRITTEN, first.problems());
                List<String> all = new ArrayList<>(first.problems());
                all.addAll(second.problems());
                return keep(hash, template, Source.TEMPLATE_FAILED, all);
            });
        }).exceptionally(e -> new Written(template, Source.TEMPLATE_OFF, List.of()));
    }

    /** One try: off when no call was made or none came back; else the text and what the check found. */
    private record Try(boolean off, String text, List<String> problems) {
    }

    private CompletableFuture<Try> attempt(Sheet sheet, String brief, String notes) {
        if (writer == Writer.NONE || !budget.tryTake()) return CompletableFuture.completedFuture(new Try(true, "", List.of()));
        return writer.write(sheet, brief, notes).thenCompose(answer -> {
            if (answer.isEmpty()) return CompletableFuture.completedFuture(new Try(true, "", List.of()));
            Piece piece = answer.get();
            List<String> problems = FactCheck.problems(sheet, piece);
            if (!problems.isEmpty()) return CompletableFuture.completedFuture(new Try(false, piece.text(), problems));
            return judge.judge(sheet, piece).thenApply(verdicts -> FactCheck.kept(piece, verdicts)
                    ? new Try(false, piece.text(), List.of())
                    : new Try(false, piece.text(), List.of("the judge did not find every claim backed by its fact")));
        });
    }

    private CompletableFuture<Written> keep(String hash, String text, Source source, List<String> rejected) {
        answers.put(hash, text);
        return done(text, source, rejected);
    }

    private static CompletableFuture<Written> done(String text, Source source, List<String> rejected) {
        return CompletableFuture.completedFuture(new Written(text, source, rejected));
    }
}
