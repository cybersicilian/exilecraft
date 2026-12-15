package com.cybersicilian.exile.rules.ai;

import java.util.List;

/**
 * What any writer model is told (docs/exile-ai.md rules 2 and 3, #1656): the house rules, which never change and so
 * open the prompt as its cached prefix, and one request's sheet, brief and rewrite note, which follow them. Plain text
 * and provider-neutral; the Claude adapter in Exile Core sends it, a test reads it. The rules say what
 * {@link FactCheck} will hold the answer to, so a piece is written to pass it rather than rewritten until it does.
 */
public final class WriterPrompt {
    /** The house rules: the stable head of every request. */
    public static final String RULES = String.join("\n",
            "You write short pieces of text for a world whose history is already decided. A fact sheet holds",
            "everything that is true: the names you may use, and facts, each with an id. You add voice, not facts.",
            "",
            "Rules:",
            "1. Say only what the facts on the sheet say. Add no event, cause, motive, place, person or object.",
            "2. Use no name the sheet does not list. Never make up a name, a title or an epithet.",
            "3. Write no number and no date that is not on the sheet, and write those as the sheet writes them.",
            "4. Keep every {slot} in braces exactly as written; a slot stands for a name or a date.",
            "5. Return the text and a list of claims. Every statement in the text is one claim: the statement in",
            "   plain words, and the id of the one fact it rests on. A claim cites only an id on the sheet.",
            "6. Write in the teller's voice when one is given; otherwise as a plain chronicle. When the sheet gives",
            "   the reader's tags, you may colour the text for them, but never state that the reader has them.",
            "7. Keep to the length and form the brief asks for. No headings, no lists, no notes to the reader.");

    private WriterPrompt() {
    }

    /** One request: the sheet, the brief, and what was wrong with the last try (empty on the first). */
    public static String request(Sheet sheet, String brief, String notes) {
        StringBuilder b = new StringBuilder();
        b.append("Kind: ").append(sheet.kind()).append('\n');
        b.append("Teller: ").append(sheet.teller().orElse("the plain chronicle")).append('\n');
        b.append("Voice: ").append(sheet.voice()).append('\n');
        list(b, "Names you may use", sheet.names());
        b.append("Facts:\n");
        for (Sheet.Fact f : sheet.facts()) {
            b.append("- [").append(f.id()).append("] ").append(f.text());
            if (!f.date().isEmpty()) b.append(" (").append(f.date()).append(')');
            b.append('\n');
        }
        if (!sheet.tags().isEmpty()) list(b, "The reader's tags", sheet.tags());
        b.append("\nBrief: ").append(brief).append('\n');
        if (!notes.isBlank()) {
            b.append("\nYour last try was turned down: ").append(notes)
                    .append(". Write it again so that none of this is true of it.\n");
        }
        return b.toString();
    }

    private static void list(StringBuilder b, String title, List<String> items) {
        b.append(title).append(": ").append(items.isEmpty() ? "none" : String.join("; ", items)).append('\n');
    }
}
