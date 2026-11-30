package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The shell rule (#447): one grammar for every mod's multiblock shell, so the player learns it once (Tinkers' drains
 * and ducts at Act 1, Oritech's port cores at Act 7). A shell is the casing around a machine; some of its blocks are
 * ports, each with one {@link Role}, so a belt, pipe or interface on a port feeds or drains the right slots without
 * filters. This class reads ports by role and checks a shell against its {@link Spec}, and reads a furnace shell's heat
 * as the best of its fuel and its coil ring ({@link #heat}, #448). Adapters (the Oritech fork, Exile Core for Tinkers and Immersive Engineering) turn
 * the blocks they find into {@link Part}s; the block tag for a role is {@link Role#tagPath()}. Blocks with a fixed role
 * carry it as that tag (Exile Core's {@code #exile_core:ports/*}: Tinkers' chutes take items in, its drains and ducts
 * move fluid both ways, IE's wire connectors and wall feedthrough carry power; IE's kept multiblocks fix their IO
 * by template, so they have no port blocks); an Oritech port core keeps the role its wrench set in its block entity ({@code PortRole}).
 */
public final class Shell {
    private Shell() {}

    /** A port's one job. */
    public enum Role {
        ITEM_IN, ITEM_OUT, FLUID_IN, FLUID_OUT, POWER;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** The block tag path under the shell rule's namespace: {@code ports/item_in}. */
        public String tagPath() { return "ports/" + id(); }

        /** Does a port of this role take things in (as opposed to giving them out)? Power goes either way. */
        public boolean takesIn() { return this == ITEM_IN || this == FLUID_IN || this == POWER; }

        public boolean givesOut() { return this == ITEM_OUT || this == FLUID_OUT || this == POWER; }

        public Role next() { return values()[(ordinal() + 1) % values().length]; }

        public static Optional<Role> of(String id) {
            for (Role r : values()) if (r.id().equals(id)) return Optional.of(r);
            return Optional.empty();
        }
    }

    /** One block of a shell as found: where it is, and its port role (empty for plain casing). */
    public record Part(Pos pos, Optional<Role> role) {
        public static Part casing(Pos pos) { return new Part(pos, Optional.empty()); }

        public static Part port(Pos pos, Role role) { return new Part(pos, Optional.of(role)); }
    }

    /**
     * @param minParts fewest shell blocks (ports included)
     * @param maxParts most shell blocks
     * @param required roles the machine needs at least one port of (a foundry: item in and item out)
     */
    public record Spec(int minParts, int maxParts, Set<Role> required) {
        public Spec {
            required = Set.copyOf(required);
        }
    }

    /**
     * @param failure empty when the shell is valid, else why not: {@code too_small}, {@code too_large} or
     *                {@code missing_port:<role>}
     * @param size    shell blocks found
     * @param ports   port positions by role, in the order found
     */
    public record Result(Optional<String> failure, int size, Map<Role, List<Pos>> ports) {
        public boolean valid() { return failure.isEmpty(); }

        public List<Pos> ports(Role role) { return ports.getOrDefault(role, List.of()); }
    }

    /**
     * A furnace shell's heat rung (#448): the best of what it burns and its coils. Coils heat only as a ring, so a rung
     * counts when at least {@code ring} of the shell's coils give that rung or better; a broken ring falls back to the
     * fuel. The coil block tags are {@code coils/<rung>} under the shell rule's namespace ({@link #coilTagPath}); a
     * Pyrrhium coil carries both {@code coils/blazing} and {@code coils/starfire}, so its ring holds Starfire with an
     * empty fuel input.
     *
     * @param fuel  the rung the shell's fuel gives now, empty when nothing burns
     * @param coils the best rung of each coil block found in the shell
     * @param ring  coil blocks a ring needs (at least 1)
     */
    public static Optional<HeatLevel> heat(Optional<HeatLevel> fuel, List<HeatLevel> coils, int ring) {
        int need = Math.max(1, ring);
        HeatLevel best = fuel.orElse(null);
        for (HeatLevel rung : HeatLevel.values()) {
            if (best != null && !rung.reaches(best)) continue;
            long held = coils.stream().filter(c -> c.reaches(rung)).count();
            if (held >= need) best = rung;
        }
        return Optional.ofNullable(best);
    }

    /** The block tag path for coils of one rung: {@code coils/starfire}. */
    public static String coilTagPath(HeatLevel rung) {
        return "coils/" + rung.id();
    }

    public static Result read(Spec spec, List<Part> parts) {
        Map<Role, List<Pos>> ports = new EnumMap<>(Role.class);
        for (Part p : parts) p.role().ifPresent(r -> ports.computeIfAbsent(r, k -> new ArrayList<>()).add(p.pos()));
        ports.replaceAll((r, l) -> List.copyOf(l));
        String failure = null;
        if (parts.size() < spec.minParts()) failure = "too_small";
        else if (parts.size() > spec.maxParts()) failure = "too_large";
        else {
            for (Role r : Role.values()) {
                if (spec.required().contains(r) && !ports.containsKey(r)) {
                    failure = "missing_port:" + r.id();
                    break;
                }
            }
        }
        return new Result(Optional.ofNullable(failure), parts.size(), Collections.unmodifiableMap(ports));
    }
}
