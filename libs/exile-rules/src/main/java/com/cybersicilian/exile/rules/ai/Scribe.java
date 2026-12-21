package com.cybersicilian.exile.rules.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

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
    private final Map<String, CompletableFuture<Written>> writing = new ConcurrentHashMap<>();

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
        return share(hash, template, () -> {
            var result = attempt(sheet, brief, "").thenCompose(first -> finish(hash, sheet, brief, template, first))
                    .exceptionally(e -> new Written(template, Source.TEMPLATE_OFF, List.of()));
            if (!result.isDone()) answers.pending(hash, template, result);
            return result;
        });
    }

    /** Claim before spending. A live check takes precedence over its saved restart fallback.
     * Only dependent futures escape, so cancellation never stops another reader or the check. */
    private CompletableFuture<Written> share(String hash, String template, Supplier<CompletableFuture<Written>> start) {
        var owner = new CompletableFuture<Written>();
        var existing = writing.putIfAbsent(hash, owner);
        if (existing != null) {
            return existing.thenApply(w -> w.template() ? new Written(template, w.source(), w.rejected()) : w);
        }
        try {
            Optional<String> stored = answers.get(hash);
            var work = stored.isPresent() ? done(stored.get(), Source.STORED, List.of()) : start.get();
            work.whenComplete((value, failure) -> {
                writing.remove(hash, owner);
                if (failure == null) owner.complete(value);
                else owner.completeExceptionally(failure);
            });
        } catch (RuntimeException failure) {
            writing.remove(hash, owner);
            owner.completeExceptionally(failure);
            throw failure;
        }
        return owner.copy();
    }

    /** One request for a batch. Results preserve input order, including duplicate requests. */
    public record Request(Sheet sheet, String brief, String template) {}

    /** Submit uncached, budgeted first drafts together; rewrites use the ordinary writer. */
    public List<CompletableFuture<Written>> writeLater(List<Request> requests, BatchWriter batch) {
        return writeLater(requests, batch, false);
    }

    /** Saved-world batches reserve templates so a host restarting while polling cannot pay twice. */
    public List<CompletableFuture<Written>> writeLater(List<Request> requests, BatchWriter batch, boolean reserveTemplates) {
        Map<String, String> reserved = new LinkedHashMap<>();
        Map<String, BatchWriter.Request> pending = new LinkedHashMap<>();
        Map<String, CompletableFuture<Optional<Piece>>> drafts = new LinkedHashMap<>();
        List<CompletableFuture<Written>> results = new ArrayList<>();
        for (Request request : requests) {
            String hash = Requests.hash(model, request.sheet(), request.brief());
            results.add(share(hash, request.template(), () -> {
                if (!admit()) return done(request.template(), Source.TEMPLATE_OFF, List.of());
                CompletableFuture<Optional<Piece>> draft = new CompletableFuture<>();
                if (reserveTemplates) reserved.put(hash, request.template());
                drafts.put(hash, draft);
                pending.put(hash, new BatchWriter.Request(hash, request.sheet(), request.brief()));
                return checked(request.sheet(), draft)
                        .thenCompose(first -> finish(hash, request.sheet(), request.brief(), request.template(), first))
                        .exceptionally(e -> new Written(request.template(), Source.TEMPLATE_OFF, List.of()));
            }));
        }
        // Reserve the fallback before a billable submission. A saved world must not submit the
        // same draft again if it closes during polling. Passing prose replaces this in keep().
        reserved.forEach(answers::put);
        if (!pending.isEmpty()) {
            try {
                batch.write(List.copyOf(pending.values())).whenComplete((pieces, error) -> drafts.forEach((id, future) ->
                        future.complete(error == null && pieces != null ? pieces.getOrDefault(id, Optional.empty()) : Optional.empty())));
            } catch (RuntimeException e) {
                drafts.values().forEach(future -> future.complete(Optional.empty()));
            }
        }
        return List.copyOf(results);
    }

    private CompletableFuture<Written> finish(String hash, Sheet sheet, String brief, String template, Try first) {
        if (first.off()) return done(template, Source.TEMPLATE_OFF, List.of());
        if (first.problems().isEmpty()) return keep(hash, first.text(), Source.WRITTEN, List.of());
        return attempt(sheet, brief, String.join("; ", first.problems())).thenCompose(second -> {
            if (!second.off() && second.problems().isEmpty()) return keep(hash, second.text(), Source.REWRITTEN, first.problems());
            List<String> all = new ArrayList<>(first.problems());
            all.addAll(second.problems());
            return keep(hash, template, Source.TEMPLATE_FAILED, all);
        });
    }

    /** One try: off when no call was made or none came back; else the text and what the check found. */
    private record Try(boolean off, String text, List<String> problems) {
    }

    private CompletableFuture<Try> attempt(Sheet sheet, String brief, String notes) {
        if (writer == Writer.NONE || !admit()) return off();
        try {
            return checked(sheet, writer.write(sheet, brief, notes));
        } catch (RuntimeException unavailable) {
            release();
            return off();
        }
    }

    // All paths on a world share this scribe. Allow for drafts still awaiting a check, even across batches.
    private int awaitingCheck;

    private synchronized boolean admit() {
        if (awaitingCheck >= judge.checksRemaining() || !budget.tryTake()) return false;
        awaitingCheck++;
        return true;
    }

    private synchronized void release() {
        awaitingCheck--;
    }

    private static CompletableFuture<Try> off() {
        return CompletableFuture.completedFuture(new Try(true, "", List.of()));
    }

    private CompletableFuture<Try> checked(Sheet sheet, CompletableFuture<Optional<Piece>> draft) {
        return draft.handle((piece, error) -> {
            try {
                return error == null ? check(sheet, piece) : off();
            } finally {
                // Jev debits synchronously at submission. A rejected draft can now use its slot to rewrite.
                release();
            }
        }).thenCompose(result -> result);
    }

    private CompletableFuture<Try> check(Sheet sheet, Optional<Piece> answer) {
        if (answer.isEmpty()) return CompletableFuture.completedFuture(new Try(true, "", List.of()));
        Piece piece = answer.get();
        List<String> problems = FactCheck.problems(sheet, piece);
        if (!problems.isEmpty()) return CompletableFuture.completedFuture(new Try(false, piece.text(), problems));
        return judge.judge(sheet, piece).thenApply(verdicts -> {
            if (verdicts.isEmpty()) return new Try(true, "", List.of());
            return FactCheck.kept(piece, verdicts)
                    ? new Try(false, piece.text(), List.of())
                    : new Try(false, piece.text(), List.of("the judge did not find every claim backed by its fact"));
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
