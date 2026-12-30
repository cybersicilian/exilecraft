package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FieldSociety.host;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.Buildings;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;

public final class FieldNews {
    private FieldNews() {}

    static boolean alibi(PerkAction c) {
        if (!c.mob.hasLineOfSight(c.p) || c.mob.isSleeping()
                || !Buildings.interior(c.p, "tavern").filter(inside -> inside.test(c.mob.blockPosition())).isPresent())
            return false;
        FeatKit.pin(c.p, "alibi", c.p.blockPosition());
        c.data.putUUID("alibiWitness", c.mob.getUUID());
        c.mob.getLookControl().setLookAt(c.p);
        return c.buff("alibi", 1000);
    }

    static boolean elsewhere(ServerPlayer p, Entity witness) {
        if (!active(p, "alibi") || !state(p).hasUUID("alibiWitness")
                || witness.getUUID().equals(state(p).getUUID("alibiWitness"))) return false;
        var at = FeatKit.pin(p, "alibi");
        return at == null || Buildings.interior(p, "tavern").filter(inside -> inside.test(at)).isEmpty();
    }

    private static String offering(PerkAction c) {
        if (c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME)) {
            var line = label(c.h).trim();
            return line.substring(0, Math.min(line.length(), 120));
        }
        return active(c.p, "retell") ? c.data.getString("myNews") : "";
    }

    private static void remember(PerkAction c, String story, long remaining) {
        c.data.putString("myNews", story);
        start(c.p, "retell", remaining);
        tell(c.p, c.mob, story);
    }

    /** Only a completed purchase at this counter earns the order dialogue. */
    public static void ordered(ServerPlayer player, net.minecraft.world.inventory.MerchantMenu menu) {
        if (!(menu instanceof StallTrial.Counter counter) || !has(player, "bribery.leave_a_tip")) return;
        var trader = counter.exile$trader();
        var server = trader instanceof StallTrial.Keeper bridge ? bridge.exile$keeper() : trader instanceof Mob m ? m : null;
        if (server == null) return;
        state(player).putUUID("orderFrom", server.getUUID());
        state(player).putLong("orderDay", FeatKit.day(player));
    }

    static boolean tip(PerkAction c) {
        if (!c.data.hasUUID("orderFrom") || !c.data.getUUID("orderFrom").equals(c.mob.getUUID())
                || c.data.getLong("orderDay") != FeatKit.day(c.p) || c.mob.isSleeping() || !c.mob.hasLineOfSight(c.p)) return false;
        var news = host.story(c.p, c.mob, "news");
        if (news.isBlank()) return false;
        for (var pos : BlockPos.withinManhattan(c.p.blockPosition(), 3, 1, 3)) {
            if (!c.mob.blockPosition().closerThan(pos, 4)) continue;
            var block = name(c.l.getBlockState(pos));
            if (!(block.endsWith("counter") || block.endsWith("table") || block.endsWith("barrel"))) continue;
            if (!Purse.pay(c.p, 1)) return false;
            c.data.remove("orderFrom");
            Cue.mark(c.p, pos);
            remember(c, news, 24000);
            return true;
        }
        return false;
    }

    static boolean exchange(PerkAction c) {
        String offered = offering(c);
        if (offered.isBlank() || active(c.p, "news")) return false;
        var resident = state(c.mob);
        String old = active(c.mob, "telling") ? resident.getString("heard") : "";
        long remaining = resident.getLong("telling") - c.now;
        if (old.isBlank() || offered.equals(old)) {
            old = host.story(c.p, c.mob, "news");
            remaining = 24000;
        }
        if (old.isBlank() || offered.equals(old)) return false;
        resident.putString("heard", offered);
        start(c.mob, "telling", FeatTown.rumourLife(c.l, offered));
        remember(c, old, remaining);
        host.favour(c.p, c.mob, 1);
        return c.buff("news", 1200);
    }

    static boolean round(PerkAction c) {
        String line = offering(c);
        if (line.isBlank() || active(c.p, "round")) return false;
        var inside = Buildings.interior(c.p, "tavern").orElse(null);
        if (inside == null || !inside.test(c.mob.blockPosition())) return false;
        var patrons = new ArrayList<Mob>();
        for (var mob : near(c.p, Mob.class, 48))
            if (town(mob) && inside.test(mob.blockPosition())) patrons.add(mob);
        var guests = c.l.players().stream().filter(p -> p != c.p && !p.isSpectator() && inside.test(p.blockPosition())).toList();
        if (patrons.isEmpty() || !Purse.pay(c.p, 2L * (patrons.size() + guests.size()))) return false;
        long duration = FeatTown.rumourLife(c.l, line);
        for (var patron : patrons) {
            state(patron).putString("heard", line);
            start(patron, "telling", duration);
        }
        for (var guest : guests) tell(guest, c.p, line);
        c.say(line);
        return c.buff("round", 24000);
    }
}
