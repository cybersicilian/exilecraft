package com.cybersicilian.exile_core.tongue.client;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.tongue.Heard;
import com.cybersicilian.exile_core.tongue.Tongues;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Writes a line as it was heard: what is known in plain letters, a guess with a question mark, the rest in the tongue. */
public final class TongueText {
    private TongueText() {}

    public static Component of(Component line, Heard heard) {
        Tongue t = Tongues.get(heard.tongue()).orElse(null);
        if (t == null) return line;
        MutableComponent out = heard.plain() ? Component.empty().append(line) : Component.empty();
        if (!heard.plain()) {
            for (Tongue.Span s : t.hear(line.getString(), heard.known(), heard.guess())) {
                out.append(switch (s.sense()) {
                    case PLAIN -> Component.literal(s.text());
                    case GUESS -> Component.literal(s.text().stripTrailing() + "?" + " ".repeat(s.text().length() - s.text().stripTrailing().length()))
                            .withStyle(ChatFormatting.ITALIC);
                    case FOREIGN -> Component.literal(s.text()).withStyle(ChatFormatting.ITALIC);
                });
            }
        }
        return heard.named() ? out.append("\n").append(Component.translatable("exile_core.tongue.named", t.name())) : out;
    }
}
