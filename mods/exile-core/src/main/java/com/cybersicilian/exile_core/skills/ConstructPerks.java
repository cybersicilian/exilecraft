package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.compat.golems.Golems;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.SkillActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Summoning's perks on your minions ({@code #exile_core:minions} you own: the warband and the constructs, #2421). The
 * constructs are Modular Golems', reached through {@link Golems}.
 * <ul>
 *   <li><b>Formation</b>: sneak and use a whip on a block, and every minion of yours within {@link #REACH} blocks goes
 *       to guard that spot (a construct takes Modular Golems' guard mode there; a warband soldier keeps within
 *       {@link #HOLD} blocks of it).</li>
 *   <li><b>Rewind</b>: a construct of yours that breaks within {@link #REACH} blocks of you rewinds into its holder, on
 *       its last sliver of health, in your hand (or at your feet), instead of being lost.</li>
 *   <li><b>Spotter</b>: every hostile one of your constructs can see within {@link #SPOT} blocks is pinned: it glows,
 *       seen through walls, while the construct keeps it in sight.</li>
 * </ul>
 */
public final class ConstructPerks {
    public static final String FORMATION = "summoning.formation", REWIND = "summoning.rewind", SPOTTER = "summoning.spotter";
    static final double REACH = 32, SPOT = 16;
    static final int HOLD = 4, SPOT_EVERY = 20, PINNED = 30;

    private ConstructPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ConstructPerks::onMark);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ConstructPerks::onBreak);
        NeoForge.EVENT_BUS.addListener(ConstructPerks::onTick);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static boolean mine(Entity e, ServerPlayer p) {
        return e.getType().is(SkillActs.MINIONS) && e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
    }

    /** Formation. */
    private static void onMark(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || CombatEvents.classOf(p.getMainHandItem()) != Skill.SUMMONING || !has(p, FORMATION)) return;
        BlockPos spot = e.getPos().relative(e.getFace() == null ? net.minecraft.core.Direction.UP : e.getFace());
        int sent = 0;
        for (var m : FieldOrders.units(p)) {
            PerkAction.state(m).remove("heel");
            if (Servants.servantOf(m, p)) Servants.formation(m, spot);
            else if (!Golems.command(m, "GUARD", spot)) {
                if (!(m instanceof PathfinderMob walker)) continue;
                walker.restrictTo(spot, HOLD);
                walker.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.1);
            }
            sent++;
        }
        if (sent == 0) return;
        Cue.mark(p, spot);
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6F, 1.6F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Rewind. */
    private static void onBreak(LivingDeathEvent e) {
        LivingEntity golem = e.getEntity();
        if (e.isCanceled() || !golem.getType().is(SkillActs.MINIONS) || !Golems.isGolem(golem) || !(golem instanceof OwnableEntity o)
                || o.getOwnerUUID() == null || !(golem.level() instanceof ServerLevel level)) return;
        if (!(level.getPlayerByUUID(o.getOwnerUUID()) instanceof ServerPlayer p) || !has(p, REWIND)) return;
        float was = golem.getHealth();
        golem.setHealth(1);   // the holder keeps the health it is packed with
        double x = golem.getX(), y = golem.getY(0.5), z = golem.getZ();
        ItemStack holder = Golems.pack(golem, p);
        if (holder.isEmpty()) {
            golem.setHealth(was);   // couldn't be packed: it breaks after all
            return;
        }
        e.setCanceled(true);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 20, 0.4, 0.5, 0.4, 0.05);
        level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.6F);
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, holder);
        else if (p.getOffhandItem().isEmpty()) p.setItemInHand(InteractionHand.OFF_HAND, holder);
        else {
            int empty = p.getInventory().getFreeSlot();
            if (empty >= 0) {
                p.getInventory().setItem(empty, p.getMainHandItem());
                p.setItemInHand(InteractionHand.MAIN_HAND, holder);
            } else {
                // Never evict a held item. Reserve overflow for its owner.
                var drop = p.drop(holder, false);
                if (drop != null) drop.setTarget(p.getUUID());
            }
        }
    }

    /** Spotter: once a second, each holder's constructs pin what they see. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % SPOT_EVERY != 0 || !has(p, SPOTTER)) return;
        for (Mob golem : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REACH), m -> m.isAlive() && mine(m, p) && Golems.isGolem(m))) {
            for (Mob foe : golem.level().getEntitiesOfClass(Mob.class, golem.getBoundingBox().inflate(SPOT),
                    f -> f.isAlive() && f instanceof Enemy && golem.hasLineOfSight(f))) {
                foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, PINNED, 0, false, false), p);
            }
        }
    }
}
