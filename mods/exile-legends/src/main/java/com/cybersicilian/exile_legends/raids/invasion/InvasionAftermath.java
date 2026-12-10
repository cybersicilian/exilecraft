package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.Trick;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * What an invasion leaves and what it learns (docs/invasions-and-defense.md rules 4 to 6, #1909): its record at the
 * town (a repeat after a win comes a step bigger with a {@link Trick}), the standard-bearer of its last wave who drops
 * its war banner ({@link WarBanners}), and how its invaders died. The sack is {@code ReliefHooks.sacked}'s.
 */
public final class InvasionAftermath {
    private InvasionAftermath() {
    }

    /** An invasion begins at a town: it comes as big as its record there says, with the trick it learnt. */
    static void begun(InvasionData data, InvasionData.Active a) {
        InvasionRecord r = data.record(a.id, a.town);
        a.steps = r.steps;
        a.trick = r.trick;
    }

    /** The roles its herald names, with the role its trick brings (the honest herald, rule 3). */
    static List<RaidRole> named(InvasionData data, String invasion, UUID town, List<RaidRole> roles) {
        InvasionRecord r = data.records.get(InvasionRecord.key(invasion, town));
        Optional<RaidRole> extra = r == null ? Optional.empty() : InvasionRecord.role(r.trick);
        if (extra.isEmpty() || roles.contains(extra.get())) return roles;
        List<RaidRole> out = new ArrayList<>(roles);
        out.add(extra.get());
        return List.copyOf(out);
    }

    /** What the trick does to an invader as it comes: a fire-warded force walks through fire; shields bear shields. */
    static void ward(Mob m, Trick trick, RaidRole role) {
        if (trick == Trick.FIRE_WARD) {
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        }
        if (role == RaidRole.SHIELD && m.getOffhandItem().isEmpty()) m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
    }

    /** {@code m} carries the invasion's standard: a black banner over its head, seen from afar, and it glows. */
    static void bear(InvasionData.Active a, Mob m) {
        a.bearer = m.getUUID();
        m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.BLACK_BANNER));
        m.setDropChance(EquipmentSlot.HEAD, 0F);
        m.setGlowingTag(true);
    }

    /**
     * A night that stops at dawn knows its last wave only then: if no bearer has come, one invader of the wave on the
     * field takes up the standard (not its leader; a breacher only if the wave is all breachers).
     */
    static void bearerAtStop(ServerLevel level, InvasionData.Active a) {
        if (a.bearer != null) return;
        Mob pick = null;
        for (Map.Entry<UUID, InvasionData.Member> e : a.alive.entrySet()) {
            if (e.getValue().wave != a.wavesSent - 1 || e.getKey().equals(a.leader)) continue;
            if (!(level.getEntity(e.getKey()) instanceof Mob m) || !m.isAlive()) continue;
            if (!e.getValue().breacher) {
                bear(a, m);
                return;
            }
            if (pick == null) pick = m; // a wave of breachers only: one of them bears it
        }
        if (pick != null) bear(a, pick);
    }

    /** One of its invaders fell: how it died is counted, and the standard-bearer drops the war banner. */
    static void fell(LivingDeathEvent event, InvasionData.Active a, Optional<InvasionDefinition> def) {
        a.losses.merge(RaidManager.cause(event.getSource()), 1, Integer::sum);
        Entity e = event.getEntity();
        if (e.getUUID().equals(a.bearer)) def.ifPresent(d -> e.spawnAtLocation(WarBanners.stack(d)));
    }

    /** It ended: a win makes the next one bigger and wiser, a loss leaves it as it was, a fade changes nothing. */
    static void ended(InvasionData data, InvasionData.Active a, InvasionPlan.Step how) {
        InvasionRecord r = data.record(a.id, a.town);
        switch (how) {
            case WON -> r.beaten(a.losses);
            case LOST -> r.sacked();
            default -> {
            }
        }
        data.setDirty();
    }
}
