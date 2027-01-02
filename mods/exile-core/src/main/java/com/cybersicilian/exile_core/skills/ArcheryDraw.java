package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Archery's perks on a bow held at full draw (#2421), at the launcher’s own draw time:
 * <ul>
 *   <li><b>Deadeye</b>: time slows round your mark: every hostile within 24 blocks in front of you moves at a crawl
 *       while you hold the draw (not a boss).</li>
 *   <li><b>Barrage</b>: keep holding for full-power shots twice as often, each paid from your
 *       quiver as usual.</li>
 * </ul>
 */
public final class ArcheryDraw {
    public static final String DEADEYE = "archery.deadeye", BARRAGE = "archery.barrage";
    static final int BARRAGE_EVERY = 10, CRAWL = 15;
    static final double DEADEYE_REACH = 24, AHEAD = 0.3;

    // Duration can advance twice per tick under Draw. Measure time at full charge in real server ticks.
    private static final java.util.Map<ServerPlayer, Integer> FULL_SINCE = new java.util.WeakHashMap<>();

    private ArcheryDraw() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcheryDraw::onStart);
        NeoForge.EVENT_BUS.addListener(ArcheryDraw::onDraw);
    }

    private static void onStart(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof ServerPlayer p) FULL_SINCE.remove(p);
    }

    private static void onDraw(LivingEntityUseItemEvent.Tick e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !RangedGear.bow(e.getItem()) || !NicheActs.real(p)) return;
        ItemStack held = e.getItem();
        int drawn = held.getUseDuration(p) - e.getDuration();
        if (!RangedGear.draw(held, p, drawn).full()) {
            FULL_SINCE.remove(p);
            return;
        }
        int elapsed = p.tickCount - FULL_SINCE.computeIfAbsent(p, player -> player.tickCount);
        if (elapsed % BARRAGE_EVERY != 0) return;
        if (ExileSkills.has(p, DEADEYE)) {
            var look = p.getLookAngle();
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DEADEYE_REACH),
                    m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES)
                            && m.distanceToSqr(p) <= DEADEYE_REACH * DEADEYE_REACH && p.hasLineOfSight(m)
                            && m.position().subtract(p.position()).normalize().dot(look) > AHEAD)) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRAWL, 3, false, false), p);
            }
        }
        if (elapsed > 0 && PerkAction.state(p).getBoolean("repeatBow")
                && (elapsed % (2 * BARRAGE_EVERY) == 0 || ExileSkills.has(p, BARRAGE))
                && RangedGear.canRepeat(held, p)) {
            held.getItem().releaseUsing(held, p.level(), p, e.getDuration());
        }
    }
}
