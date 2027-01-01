package com.cybersicilian.exile.rules.matter;

import java.util.*;

/** A witness at any observation closes the leak. Sight and local law stay with the world.
 * Only a continuously attended trial can produce notes, and only once. */
public final class TrialWatch {
    private final Set<UUID> witnesses=new LinkedHashSet<>();
    private boolean live=true;
    public boolean observe(boolean present,Collection<UUID> seenBy) {
        live=live && present;
        if (live) witnesses.addAll(seenBy);
        return live;
    }
    public record Result(List<UUID> witnesses,String notes) {
        public boolean caught() { return !witnesses.isEmpty(); }
    }
    public Optional<Result> finish(Laboratory.Run run) {
        if (!live) return Optional.empty();
        live=false;
        String clue=witnesses.isEmpty()?"Field Notes · "+run.charge()+" · "+run.setup().method()+" · "+run.setup().seconds()+" s":"";
        return Optional.of(new Result(List.copyOf(witnesses),clue));
    }
}
