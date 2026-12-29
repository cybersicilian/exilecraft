package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import net.minecraft.nbt.CompoundTag;

/** Tests charted sharing and first-visit eligibility against the production record operations. */
public final class DiscoveryCheck {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        CompoundTag source = new CompoundTag();
        source.putString("name", "Test place");
        source.putString("dim", "minecraft:the_nether");
        check(PartyDiscoveries.eligible("village@1", source, true), "personal discovery eligible");
        check(!PartyDiscoveries.eligible("private", source, false), "unregistered private pin refused");
        check(!PartyDiscoveries.eligible("exile_core:home", source, true), "home key refused");
        source.putBoolean("home", true);
        check(!PartyDiscoveries.eligible("other", source, true), "home flag refused");
        source.remove("home");
        CompoundTag target = new CompoundTag();
        check(PartyDiscoveries.share(target, "village@1", source), "new entry copied");
        check(!LandmarkDiscovery.found(target, "village@1"), "charted entry retains first visit");
        check(target.getCompound("village@1").getString("dim").equals("minecraft:the_nether"), "dimension retained");
        check(!source.getBoolean("charted"), "source unchanged");
        check(!PartyDiscoveries.eligible("village@1", target.getCompound("village@1"), true), "charted copy not rebroadcast");
        target.getCompound("village@1").remove("charted");
        check(LandmarkDiscovery.found(target, "village@1"), "personal find recognized");
        check(!PartyDiscoveries.share(target, "village@1", source), "personal find not overwritten");
        System.out.println("Party discovery: 11 record and privacy checks passed");
    }
}
