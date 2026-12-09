package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.mixin.AbstractArrowAccess;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Archery's loose perks (#2421), read when a player's arrow enters the world:
 * <ul>
 *   <li><b>Piercing</b>: the arrow passes through one foe (pierce level at least 1).</li>
 *   <li><b>Rain</b>: an arrow loosed steeply upward brings {@link #VOLLEY} more down with it, spread around its path.
 *       They can't be picked up, so a volley costs one arrow.</li>
 *   <li><b>Stormfront</b>: a Rain volley's arrows are copies of the loosed one, coating and all; without it they are
 *       plain arrows.</li>
 * </ul>
 * The volley is spawned on the next server tick, not inside the join event, and its arrows are tagged so they don't
 * set off another volley.
 */
public final class ArcheryVolleys {
    public static final String PIERCING = "archery.piercing", RAIN = "archery.rain", STORMFRONT = "archery.stormfront";
    /** Arrows a Rain volley adds to the loosed one. */
    static final int VOLLEY = 4;
    /** How steep an arrow must leave for Rain: the upward share of its velocity (0.8 is about 53 degrees). */
    static final double STEEP = 0.8;
    /** The spread of a volley's arrows, as a share of the loosed arrow's speed. */
    static final double SPREAD = 0.12;
    /** Marks a Rain volley's arrows: no second volley, and no aim stray of their own (combat/RangedAim). */
    public static final String VOLLEY_TAG = "exile_volley";

    private ArcheryVolleys() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcheryVolleys::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!(e.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident) return;
        if (!(arrow.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || arrow.getTags().contains(VOLLEY_TAG)) return;
        if (arrow.getPierceLevel() < 1 && ExileSkills.has(p, PIERCING)) ((AbstractArrowAccess) arrow).exile$setPierceLevel((byte) 1);
        Vec3 v = arrow.getDeltaMovement();
        double speed = v.length();
        if (speed <= 0 || v.y / speed < STEEP || !ExileSkills.has(p, RAIN)) return;
        boolean coated = ExileSkills.has(p, STORMFRONT);
        level.getServer().execute(() -> volley(level, p, arrow, v, coated));
    }

    /** The volley around {@code arrow}: copies when coated (Stormfront), else plain arrows of its damage. */
    private static void volley(ServerLevel level, ServerPlayer p, AbstractArrow arrow, Vec3 v, boolean coated) {
        RandomSource r = level.getRandom();
        double speed = v.length();
        for (int i = 0; i < VOLLEY; i++) {
            AbstractArrow a = coated ? copy(level, arrow) : plain(level, arrow);
            if (a == null) return;
            a.setOwner(p);
            a.moveTo(arrow.getX(), arrow.getY(), arrow.getZ(), arrow.getYRot(), arrow.getXRot());
            a.setDeltaMovement(v.add(r.nextGaussian() * SPREAD * speed, 0, r.nextGaussian() * SPREAD * speed));
            a.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            a.addTag(VOLLEY_TAG);
            level.addFreshEntity(a);
        }
    }

    private static AbstractArrow copy(ServerLevel level, AbstractArrow arrow) {
        Entity made = arrow.getType().create(level);
        if (!(made instanceof AbstractArrow a)) return null;
        a.load(arrow.saveWithoutId(new CompoundTag()));
        a.setUUID(UUID.randomUUID());
        return a;
    }

    private static AbstractArrow plain(ServerLevel level, AbstractArrow arrow) {
        Arrow a = new Arrow(level, arrow.getX(), arrow.getY(), arrow.getZ(), new ItemStack(Items.ARROW), null);
        a.setBaseDamage(arrow.getBaseDamage());
        a.setCritArrow(arrow.isCritArrow());
        return a;
    }
}
