package com.cybersicilian.exile.compat;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;

/**
 * One compatibility patch: the mixin of ours that carries it, the third-party mixin it replaces (if any) and the mods it
 * touches. A patch applies only when every one of those mods is loaded, so the compat jar is safe in a pack that drops
 * either side.
 */
public enum CompatPatch {
    /** Immersive Portals' cross-portal collision, run inside Sable's sub-level collision (issue #107). */
    SABLE_PORTAL_COLLISION("SableCollidePortalMixin", null, Mods.SABLE, Mods.IMMERSIVE_PORTALS),
    /** Sable's sub-level entity tracking, moved into Immersive Portals' tracker (issue #107). */
    SABLE_PORTAL_TRACKING("SableTrackingPortalMixin", "dev.ryanhcode.sable.mixin.entity.entity_tracking.TrackedEntityMixin",
            Mods.SABLE, Mods.IMMERSIVE_PORTALS),
    /** Sable's stand-up check (no standing up into a ship), re-applied inside Immersive Portals' overwrite (#107). */
    SABLE_PORTAL_STANDUP("SableStandupPortalMixin", "dev.ryanhcode.sable.mixin.player_standup.PlayerMixin",
            Mods.SABLE, Mods.IMMERSIVE_PORTALS),
    /** Sable's physics step skipped in a dimension with nothing to simulate: the idle tick lag of #203. */
    SABLE_IDLE_PHYSICS("SableIdlePhysicsMixin", null, Mods.SABLE);

    private final String mixin;
    private final Optional<String> replaces;
    private final Set<String> requiredMods;

    CompatPatch(String mixin, String replaces, String... requiredMods) {
        this.mixin = mixin;
        this.replaces = Optional.ofNullable(replaces);
        this.requiredMods = Set.of(requiredMods);
    }

    /** The third-party mixin (fully qualified) this patch cancels and does the job of instead. */
    public Optional<String> replaces() {
        return replaces;
    }

    public boolean active() {
        LoadingModList mods = LoadingModList.get();
        return mods != null && requiredMods.stream().allMatch(id -> mods.getModFileById(id) != null);
    }

    /** The patch carried by a mixin of ours, by its simple class name. */
    public static Optional<CompatPatch> forMixin(String mixinClassName) {
        String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        return Arrays.stream(values()).filter(p -> p.mixin.equals(simple)).findFirst();
    }

    /** Mod ids, as each mod's neoforge.mods.toml declares them. */
    public static final class Mods {
        public static final String SABLE = "sable";
        public static final String IMMERSIVE_PORTALS = "immersive_portals_core";

        private Mods() {
        }
    }
}
