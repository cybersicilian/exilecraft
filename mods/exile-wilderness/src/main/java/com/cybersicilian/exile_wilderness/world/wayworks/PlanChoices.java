package com.cybersicilian.exile_wilderness.world.wayworks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** A generated file is an offer until the first placement commits to it.
 * Distant generation, locate and normal generation must agree even if a late
 * worker publishes the file after the first reader took the library plan. */
final class PlanChoices {
    private final Path directory;
    private final Consumer<IOException> errors;
    private final ConcurrentHashMap<String, CompletableFuture<Boolean>> readers = new ConcurrentHashMap<>();
    private final java.util.Set<String> unsaved = ConcurrentHashMap.newKeySet();

    PlanChoices(Path directory, Consumer<IOException> errors) {
        this.directory=directory;
        this.errors=errors;
    }

    boolean library(String key) {
        return unsaved.contains(key) || Files.isRegularFile(directory.resolve(key+".library"));
    }

    boolean compiled(String key, long waitMillis, Supplier<CompletableFuture<Boolean>> offer) {
        var result=new CompletableFuture<Boolean>();
        var first=readers.putIfAbsent(key,result);
        if (first!=null) return first.join();
        boolean use=false;
        try {
            if (library(key)) return false;
            try {
                use=offer.get().get(Math.max(0,waitMillis),TimeUnit.MILLISECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (TimeoutException | ExecutionException | java.util.concurrent.CancellationException
                     | java.util.concurrent.RejectedExecutionException unavailable) {
                // Don't cancel another reader's prefetch, and don't change the chosen plan when it finishes.
            }
            if (!use) {
                try {
                    Files.createDirectories(directory);
                    Files.createFile(directory.resolve(key+".library"));
                } catch (java.nio.file.FileAlreadyExistsException alreadyChosen) {
                    // The empty marker is the entire decision.
                } catch (IOException problem) {
                    unsaved.add(key);
                    errors.accept(problem);
                }
            }
            return use;
        } finally {
            result.complete(use);
            readers.remove(key,result);
        }
    }
}
