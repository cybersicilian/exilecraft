package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Exile Core's empath draught, read in town (#1029): once a second, the townsperson the drinker looks at shows their
 * mood as a dial over their head, with what they want most in its face (their lowest need: bread, a bed, a crafting
 * table, a torch for safety, a bell for company).
 */
public final class EmpathSight {
    static final String EMPATH = "empath_draught";
    static final double REACH = 8, AIM = 0.96;

    private EmpathSight() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && AlchemyEffects.level(p, EMPATH) > 0) read(p);
        });
    }

    /** Shows the looked-at townsperson's mood and want; the one read, if any. */
    static Optional<Townsperson> read(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        TownspersonEntity best = null;
        double bestAim = AIM;
        for (TownspersonEntity t : p.serverLevel().getEntitiesOfClass(TownspersonEntity.class, p.getBoundingBox().inflate(REACH))) {
            double aim = t.getEyePosition().subtract(eye).normalize().dot(look);
            if (aim > bestAim && p.hasLineOfSight(t)) { best = t; bestAim = aim; }
        }
        if (best == null) return Optional.empty();
        TownspersonEntity t = best;
        Optional<Townsperson> person = t.town(p.serverLevel()).flatMap(town -> town.settlement.person(t.getUUID()));
        person.ifPresent(x -> Cue.glance(p, t.getEyePosition().add(0, 0.7, 0), Cue.Gauge.LIFE, x.needs.mood() / 100, want(x.needs.worst())));
        return person;
    }

    /** The token of a need, as {@code Needs.worst} names it. */
    static ItemStack want(String need) {
        return new ItemStack(switch (need) {
            case "food" -> Items.BREAD;
            case "home" -> Items.RED_BED;
            case "work" -> Items.CRAFTING_TABLE;
            case "safety" -> Items.TORCH;
            default -> Items.BELL;
        });
    }
}
