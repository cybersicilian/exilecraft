package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Archery's perks on a bow held at full draw (#2421), from a second's draw on (vanilla's full draw is 20 ticks):
 * <ul>
 *   <li><b>Deadeye</b>: time slows round your mark: every hostile within 24 blocks in front of you moves at a crawl
 *       while you hold the draw (not a boss).</li>
 *   <li><b>Barrage</b>: keep holding and the bow looses a full-power arrow every half second, each paid from your
 *       quiver as usual.</li>
 * </ul>
 */
public final class ArcheryDraw {
    public static final String DEADEYE = "archery.deadeye", BARRAGE = "archery.barrage";
    static final int FULL = 20, BARRAGE_EVERY = 10, CRAWL = 15;
    static final double DEADEYE_REACH = 24, AHEAD = 0.3;

    private ArcheryDraw() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcheryDraw::onDraw);
    }

    private static void onDraw(LivingEntityUseItemEvent.Tick e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getItem().getItem() instanceof BowItem bow) || !NicheActs.real(p)) return;
        ItemStack held = e.getItem();
        int drawn = held.getUseDuration(p) - e.getDuration();
        if (drawn < FULL) return;
        if (drawn % 10 == 0 && ExileSkills.has(p, DEADEYE)) {
            var look = p.getLookAngle();
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DEADEYE_REACH),
                    m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES)
                            && m.position().subtract(p.position()).normalize().dot(look) > AHEAD)) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRAWL, 3, false, false), p);
            }
        }
        if (drawn > FULL && (drawn - FULL) % BARRAGE_EVERY == 0 && ExileSkills.has(p, BARRAGE)
                && (p.getAbilities().instabuild || !p.getProjectile(held).isEmpty())) {
            bow.releaseUsing(held, p.level(), p, e.getDuration());
        }
    }
}
