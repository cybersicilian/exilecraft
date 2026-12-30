package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/**
 * Throwing's perks for small blades (#2421): a thrown weapon that isn't a spear ({@link ThrowPerks#SPEARS}), such as a
 * knife, a chakram or a throwing axe.
 * <ul>
 *   <li><b>Throwing Edge</b>: the blade comes back to your hand the tick after it lands or strikes, when you are within
 *       {@link #RETURN_REACH} blocks in the same world. A blade that broke or was used up on the hit stays gone.</li>
 *   <li><b>Quick Catch</b>: a blade that comes back clears its item's cooldown, so you can throw again at once.</li>
 *   <li><b>Twin Throw</b>: with the same blade in your off hand, it flies too, beside the first; it is a real blade,
 *       picked up (or returned) as any other.</li>
 * </ul>
 */
public final class ThrowReturn {
    public static final String THROWING_EDGE = "throwing.throwing_edge", QUICK_CATCH = "throwing.quick_catch",
            TWIN_THROW = "throwing.twin_throw";
    static final double RETURN_REACH = 32;
    static final float TWIN_TURN = -0.1F;
    private static final String RETURNING = "exile_blade_returning", TWINNED = "exile_twin_thrown";

    private ThrowReturn() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ThrowReturn::onImpact);
        NeoForge.EVENT_BUS.addListener(ThrowReturn::onJoin);
    }

    /** The player who threw a small blade, when Throwing trains on it; else null. */
    private static ServerPlayer thrower(Entity e) {
        if (!(e instanceof AbstractArrow shot) || !ThrowPerks.blade(shot)
                || !(shot.getOwner() instanceof ServerPlayer p) || CombatEvents.shotSkill(shot, p) != Skill.THROWING) return null;
        return NicheActs.real(p) ? p : null;
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow shot) || !(shot.level() instanceof ServerLevel level)
                || shot.pickup != AbstractArrow.Pickup.ALLOWED || shot.getPersistentData().getBoolean(RETURNING)) return;
        ServerPlayer p = thrower(shot);
        if (p == null || !ExileSkills.has(p, THROWING_EDGE)) return;
        shot.getPersistentData().putBoolean(RETURNING, true);
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, () -> comeBack(p, shot)));
    }

    /** The blade leaves the world for the thrower's hand, if it is still there and they are near. */
    private static void comeBack(ServerPlayer p, AbstractArrow shot) {
        if (shot.isRemoved() || !p.isAlive() || p.level() != shot.level() || p.distanceTo(shot) > RETURN_REACH) {
            shot.getPersistentData().remove(RETURNING);
            return;
        }
        ItemStack blade = shot.getPickupItemStackOrigin().copy();
        shot.discard();
        if (blade.isEmpty()) return;
        if (ExileSkills.has(p, QUICK_CATCH)) p.getCooldowns().removeCooldown(blade.getItem());
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, blade);
        else if (p.getOffhandItem().isEmpty()) p.setItemInHand(InteractionHand.OFF_HAND, blade);
        else p.getInventory().placeItemBackInInventory(blade);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    /** Twin Throw: a fresh blade with its like in the off hand sends that one too, a tick later. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow shot) || !(e.getLevel() instanceof ServerLevel level)
                || shot.getPersistentData().getBoolean(TWINNED) || shot.pickup != AbstractArrow.Pickup.ALLOWED) return;
        ServerPlayer p = thrower(shot);
        if (p == null || !ExileSkills.has(p, TWIN_THROW)) return;
        ItemStack off = p.getOffhandItem();
        if (off.isEmpty() || !off.is(shot.getPickupItemStackOrigin().getItem())) return;
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, () -> twin(level, p, shot)));
    }

    private static void twin(ServerLevel level, ServerPlayer p, AbstractArrow shot) {
        ItemStack off = p.getOffhandItem();
        if (!p.isAlive() || p.level()!=level || shot.isRemoved() || off.isEmpty() || !off.is(shot.getPickupItemStackOrigin().getItem())) return;
        if (!(shot.getType().create(level) instanceof AbstractArrow copy)) return;
        CompoundTag tag = shot.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        tag.put("item", off.copyWithCount(1).save(level.registryAccess()));   // the off hand's own blade flies
        copy.load(tag);
        copy.setUUID(UUID.randomUUID());
        copy.setOwner(p);
        copy.getPersistentData().putBoolean(TWINNED, true);
        Vec3 v = shot.getDeltaMovement().yRot(TWIN_TURN);
        copy.setDeltaMovement(v);
        copy.setPos(shot.position().add(v.normalize().yRot((float) -Math.PI / 2).scale(0.4)));
        if (level.addFreshEntity(copy) && !p.getAbilities().instabuild) off.shrink(1);
    }
}
