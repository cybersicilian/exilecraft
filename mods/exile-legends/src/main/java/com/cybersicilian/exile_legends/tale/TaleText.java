package com.cybersicilian.exile_legends.tale;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The words for {@link Tale}s: every line names what happened and to whom, from the tale itself. */
public final class TaleText {
    private static final String KEY = "exile_legends.tale.";
    /** Beats neighbours talk of; the rest end a tale quietly. */
    private static final List<String> TOLD = List.of("opened", "sides", "quarrel", "mended", "joined", "raid", "brokered",
            "paid", "paid_for", "forgiven", "kept", "helped", "wake");

    private TaleText() {}

    /** The Chronicle's kind for a beat: a feud's opening says why. */
    static String chronicleKind(Tale t, String what) {
        return "tale_" + t.kind.id() + "_" + what + (t.kind == Tale.Kind.FEUD && what.equals("opened") ? "_" + t.cause : "");
    }

    /** Why it is so, as a clause: "over an unpaid debt". */
    static MutableComponent why(Tale t) {
        return Component.translatable(KEY + "why." + t.cause, t.detail);
    }

    /** What a neighbour says of it: the last thing that happened, or empty when that is nothing to tell. */
    public static Optional<MutableComponent> news(Tale t) {
        String what = t.beats.isEmpty() ? "opened" : t.beats.get(t.beats.size() - 1).what();
        if (!TOLD.contains(what)) return Optional.empty();
        return Optional.of(Component.translatable(KEY + "news." + t.kind.id() + "." + what, t.aName, t.bName, why(t)));
    }

    /** What one of the two says to the other when they meet in the street ({@code reply}: what they hear back). */
    static MutableComponent said(Tale t, UUID speaker, boolean reply) {
        String side = t.kind == Tale.Kind.FEUD ? t.cause : t.a.equals(speaker) ? "a" : "b";
        return Component.translatable(KEY + "chat." + t.kind.id() + "." + side + (reply ? ".reply" : ""),
                t.otherName(speaker), t.detail);
    }
}
