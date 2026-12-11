package com.cybersicilian.exile_core.tongue.client;

import com.cybersicilian.exile.rules.names.Script;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.tongue.Heard;
import com.cybersicilian.exile_core.tongue.Tongues;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/** Writes a line as it was heard: what is known in plain letters, a guess with a question mark, the rest in the tongue. */
public final class TongueText {
    private TongueText() {}

    /** A line spoken: the words not understood in our letters, as they sound. */
    public static Component of(Component line, Heard heard) {
        return of(line, heard, false);
    }

    /**
     * A line read in a book or letter: the words not understood are in the tongue's own script when it has one
     * ({@link TongueScripts}), in its line font; otherwise as {@link #of}.
     */
    public static Component written(Component line, Heard heard) {
        return of(line, heard, true);
    }

    private static Component of(Component line, Heard heard, boolean written) {
        Tongue t = Tongues.get(heard.tongue()).orElse(null);
        if (t == null) return line;
        Script script = written ? TongueScripts.of(t).orElse(null) : null;
        MutableComponent out = heard.plain() ? Component.empty().append(line) : Component.empty();
        if (!heard.plain()) {
            String said = TongueLines.of(t.id(), line).orElseGet(line::getString);   // the tongue's own line, if it has one
            for (Tongue.Span s : t.hear(said, heard.known(), heard.guess())) {
                out.append(switch (s.sense()) {
                    case PLAIN -> Component.literal(s.text());
                    case GUESS -> Component.literal(s.text().stripTrailing() + "?" + " ".repeat(s.text().length() - s.text().stripTrailing().length()))
                            .withStyle(ChatFormatting.ITALIC);
                    case FOREIGN -> script == null ? Component.literal(s.text()).withStyle(ChatFormatting.ITALIC)
                            : Component.literal(script.spell(s.text()))
                                    .withStyle(st -> st.withFont(ResourceLocation.parse(script.lineFont())));
                });
            }
        }
        return heard.named() ? out.append("\n").append(Component.translatable("exile_core.tongue.named", t.name())) : out;
    }
}
