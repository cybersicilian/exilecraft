package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a body has installed (Design tab: Body, movement and implants): implant ids per part, in slot order, and
 * whether the implant frame is fitted. Pure state and validity; the game side turns it into attribute modifiers.
 * Removing an implant closes the gap, so slot numbers always run 0..n-1.
 */
public final class ImplantLoadout {
    /** Why an implant can or cannot go into a part. */
    public enum Fit { OK, WRONG_PART, FULL }

    /** Where an implant goes first: head and torso, then right before left, arms before legs. */
    private static final List<BodyPart> ORDER = List.of(BodyPart.HEAD, BodyPart.TORSO, BodyPart.RIGHT_ARM,
            BodyPart.LEFT_ARM, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG);

    private final Map<BodyPart, List<String>> installed = new EnumMap<>(BodyPart.class);
    private boolean frame;

    public boolean frame() { return frame; }

    /** Fits the implant frame; false if it is already fitted (it can only be fitted once). */
    public boolean fitFrame() {
        if (frame) return false;
        frame = true;
        return true;
    }

    /** Restores the frame flag when loading. */
    public void setFrame(boolean fitted) { frame = fitted; }

    /** The implants in {@code part}, in slot order. */
    public List<String> at(BodyPart part) { return List.copyOf(installed.getOrDefault(part, List.of())); }

    public int count(BodyPart part) { return installed.getOrDefault(part, List.of()).size(); }

    public boolean isEmpty() { return installed.values().stream().allMatch(List::isEmpty); }

    public Fit canInstall(BodyPart part, ImplantSpec spec, ImplantConfig cfg) {
        if (!spec.accepts(part)) return Fit.WRONG_PART;
        return count(part) >= cfg.slots(frame) ? Fit.FULL : Fit.OK;
    }

    /** Puts the implant in the part's next free slot. Returns the verdict; installs only on {@link Fit#OK}. */
    public Fit install(BodyPart part, ImplantSpec spec, ImplantConfig cfg) {
        Fit fit = canInstall(part, spec, cfg);
        if (fit == Fit.OK) installed.computeIfAbsent(part, p -> new ArrayList<>()).add(spec.item());
        return fit;
    }

    /** Restores one implant when loading, ignoring slot limits (a config that shrank must not delete implants). */
    public void restore(BodyPart part, String item) {
        installed.computeIfAbsent(part, p -> new ArrayList<>()).add(item);
    }

    /** Takes the implant out of slot {@code slot} (0-based) of {@code part}, returning its item id. */
    public Optional<String> remove(BodyPart part, int slot) {
        List<String> list = installed.get(part);
        if (list == null || slot < 0 || slot >= list.size()) return Optional.empty();
        return Optional.of(list.remove(slot));
    }

    /**
     * The part an implant goes into when the player just uses it: of the parts that accept it and have a free slot,
     * the emptiest, ties broken by {@link #ORDER} (so two servos fill the right arm then the left, not one arm twice).
     */
    public Optional<BodyPart> placement(ImplantSpec spec, ImplantConfig cfg) {
        return placement(spec,cfg,LimbState.WHOLE);
    }

    public Optional<BodyPart> placement(ImplantSpec spec, ImplantConfig cfg, LimbState limbs) {
        return ORDER.stream().filter(p -> limbs.at(p)!=LimbState.Kind.MISSING && canInstall(p, spec, cfg) == Fit.OK)
                .min(Comparator.comparingInt(this::count).thenComparingInt(ORDER::indexOf));
    }
}
