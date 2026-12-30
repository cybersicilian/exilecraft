package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The resident and the report are resolved on the server at selection time. */
public final class TownGossip {
    public interface Reports {
        boolean reeve(ServerPlayer p, Mob speaker);
        boolean request(ServerPlayer p, Mob speaker);
        boolean onWatch(ServerPlayer p, Mob speaker);
        boolean alert(ServerPlayer p, Mob speaker);
    }
    private static Reports reports;
    public static void register(Reports service) { reports = service; }
    private TownGossip() {}

    private static boolean trophy(ItemStack item) {
        return item.is(Items.NETHER_STAR) || item.is(Items.DRAGON_EGG) || item.is(Items.DRAGON_HEAD);
    }

    public static void scout(ServerPlayer p,java.util.UUID leader) {
        if (ExileSkills.has(p,"gossip.snitch")) PerkAction.state(p).putUUID("scoutedLeader",leader);
    }

    public static java.util.UUID camp(ServerPlayer p) {
        var data = PerkAction.state(p);
        return data.hasUUID("scoutedLeader") ? data.getUUID("scoutedLeader") : null;
    }

    public static void reported(ServerPlayer p) { PerkAction.state(p).remove("scoutedLeader"); }

    static void init() {
        PerkAction.add("gossip.tall_tales", "a reeve and a nether star, dragon egg or dragon head in hand",
                "Show proof to post one extra supply request for a real town need. Once a day.",
                c -> c.mob != null && reports != null && trophy(c.h) && reports.reeve(c.p,c.mob)
                        && !PerkAction.active(c.p,"gossip.tall_tales"),
                c -> award(c,"tall_tales",24000,reports.request(c.p,c.mob)));
        PerkAction.add("gossip.snitch", "an idle guard of a town whose raider camp you scouted",
                "Approach a built camp within 24 blocks. Report it to send up to three guards. Travel with them to keep the route loaded. Without a report, point out a visible raider.",
                c -> c.mob != null && reports != null && reports.onWatch(c.p,c.mob)
                        && !PerkAction.active(c.p,"gossip.snitch"),
                c -> award(c,"snitch",200,reports.alert(c.p,c.mob)));
    }

    private static boolean award(PerkAction c, String action, long delay, boolean done) {
        if (!done) return false;
        PerkAction.start(c.p,"gossip." + action,delay);
        ExileXp.awardFirst(c.p,Skill.require("gossip"),4.0,action);
        return true;
    }

    /** An empty report never spends the character's weekly opportunity. */
    public static boolean spin(ServerPlayer p, long ticks) {
        return ExileSkills.has(p,"gossip.spin_doctor") && PerkAction.ready(p,"gossip.spin_doctor",ticks);
    }
}
