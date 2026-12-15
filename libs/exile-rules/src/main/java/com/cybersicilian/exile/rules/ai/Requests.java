package com.cybersicilian.exile.rules.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * A request's hash (docs/exile-ai.md rule 5: written once, kept). The answer store keys on it, so the same sheet and
 * brief from the same model never ask twice, and a changed fact, name or brief asks afresh. Every field is written with
 * its length, so no two requests run together into one string.
 */
public final class Requests {
    private Requests() {
    }

    public static String hash(String model, Sheet sheet, String brief) {
        StringBuilder b = new StringBuilder();
        add(b, model);
        add(b, sheet.kind());
        add(b, brief);
        add(b, sheet.teller().orElse(""));
        add(b, sheet.voice());
        b.append(sheet.names().size()).append('|');
        for (String n : sheet.names()) add(b, n);
        b.append(sheet.facts().size()).append('|');
        for (Sheet.Fact f : sheet.facts()) {
            add(b, f.id());
            add(b, f.text());
            add(b, f.date());
        }
        b.append(sheet.tags().size()).append('|');
        for (String t : sheet.tags()) add(b, t);
        try {
            byte[] sum = MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(sum);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void add(StringBuilder b, String field) {
        b.append(field.length()).append(':').append(field).append('|');
    }
}
