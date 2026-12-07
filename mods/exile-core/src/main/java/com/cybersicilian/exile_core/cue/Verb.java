package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.work.Step;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The next thing to do at a block, as a steel mark beside its dial (docs/diegetic-tells.md, layer 2). Steel says "do
 * this"; brass ({@link Why}) says "it won't". The ghost beside the mark names the thing: what to put in, the tool to
 * work it with, what to take out.
 */
public enum Verb {
    /** Put something in; the ghosts show what. */
    ADD,
    /** Feed it fuel. */
    FUEL,
    /** Work it: a stroke, a pump, a turn of the crank; the ghost is the tool, none for bare hands. */
    WORK,
    /** Take what it made. */
    TAKE,
    /** Leave it be; it is working on its own. */
    WAIT;

    static final Verb[] ALL = values();

    public ResourceLocation sprite() {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "textures/cue/verb/" + name().toLowerCase(Locale.ROOT) + ".png");
    }

    static Verb of(int ordinal) { return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : null; }

    /** The mark for a station's step; null for one it can't do as built (shown as a {@link Why} instead). */
    @Nullable
    static Verb of(Step step) {
        return switch (step) {
            case Step.Load l -> "fuel".equals(l.what()) ? FUEL : ADD;
            case Step.Stroke s -> WORK;
            case Step.Take t -> TAKE;
            case Step.Wait w -> WAIT;
            case Step.Blocked b -> null;
        };
    }
}
