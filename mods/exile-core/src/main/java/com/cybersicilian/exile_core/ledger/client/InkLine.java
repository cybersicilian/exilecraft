package com.cybersicilian.exile_core.ledger.client;

import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;

/**
 * One line of the Ledger's settings, as {@link InkFlow} writes it down a page: a heading, an option in ink, Exile's
 * graphics profile, a pencilled link that does something (opens a folder, or a screen no page can hold), or one choice
 * among several, circled when it is the one in force. Sources outside the Ledger (Sodium's pages, Iris's packs, the
 * pack's client configs) hand their settings over as these, so every source is written the same way.
 */
public sealed interface InkLine {
    /** A page of lines with its name, as a Video leaf (General, Quality, Shaders, ...). */
    record Leaf(Component name, List<InkLine> lines) {}

    record Head(Component text) implements InkLine {}

    /** An option, faded and still while {@code enabled} says no (an option another one switches off). */
    record Opt(OptionInstance<?> option, BooleanSupplier enabled) implements InkLine {
        public Opt(OptionInstance<?> option) { this(option, () -> true); }
    }

    record Profile() implements InkLine {}

    record Link(Component text, Component tip, Runnable act) implements InkLine {}

    record Pick(Component text, Component tip, boolean on, Runnable act) implements InkLine {}

    static InkLine head(String key) { return new Head(LedgerCtx.tr("settings." + key)); }

    static InkLine opt(OptionInstance<?> o) { return new Opt(o); }
}
