package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Bounty Hunting's verbs that need no law (#1501). A named foe is a hostile with a name of its own: Exile Legends'
 * raid leaders, a captain someone named.
 * <ul>
 *   <li>Bonus: {@value #NAMED_FOE_DAMAGE} takes that share off a named foe's damage to you.</li>
 *   <li>No Escape: a named foe you've hit in the last minute can't slip away (Legends' leaders flee at dawn or when
 *       their band breaks; a pinned one fights on).</li>
 *   <li>Description: a named foe you can see, within {@value #SIGHT} blocks, is marked for you alone (#1553).</li>
 *   <li>70 Trail: a named foe that flees you leaves a trail: a puff every {@value #TRAIL_STEP} blocks along the first
 *       {@value #TRAIL_LENGTH} blocks of its way back to its camp, shown to the hunter who last hit it. It gives the
 *       heading, not the camp; a hunter who is away when it flees finds the trail cold (#1553).</li>
 * </ul>
 * Stakeout is Exile Legends' ({@code raids/CampCrimes}): the captain of a camp rides out to a hunter who waits at dusk.
 * Manacles hold a beaten foe even if the lead breaks. The poster unlocks, Bring Them In, Retainer and the bounty coin
 * wait on towns posting bounties.
 */
public final class Bounty {
    public static final String NO_ESCAPE = "bounty_hunting.no_escape", NAMED_FOE_DAMAGE = "bounty_hunting.damage_named_foes";
    /** On a named foe: the game time until which a No Escape hunter has it pinned. */
    static final String PINNED = "exile_pinned_until";
    static final int PIN_TICKS = 1200;
    public static final String DESCRIPTION = "bounty_hunting.description", MANACLES = "bounty_hunting.manacles";
    public static final int TRAIL = 70;
    static final double SIGHT = 48;
    static final int TRAIL_STEP = 8, TRAIL_LENGTH = 64;
    /** On a named foe: the last real player who hit it (Trail follows it after an escape). */
    static final String HUNTER = "exile_hunter";

    public Bounty() {}

    public static boolean namedFoe(Entity e) { return e instanceof Enemy && e.hasCustomName(); }

    public static final String BOUND = "exile_legends_bound";
    private static final String CUFFS = "exile_manacles";

    public static boolean cuffed(Entity foe) {
        return foe.getPersistentData().getLong(PINNED) == Long.MAX_VALUE;
    }

    public static boolean pinned(Entity foe) {
        return foe.getPersistentData().getLong(PINNED) > foe.level().getGameTime();
    }

    @SubscribeEvent
    public void onHurt(LivingIncomingDamageEvent e) {
        Entity by = e.getSource().getEntity();
        if (e.getEntity() instanceof ServerPlayer p && namedFoe(by)) {
            double off = Mth.clamp(ExileSkills.bonus(p, NAMED_FOE_DAMAGE), 0, 1);
            if (off > 0) e.setAmount((float) (e.getAmount() * (1 - off)));
        }
    }

    @SubscribeEvent
    public void onHit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        Entity by = e.getSource().getEntity();
        if (e.getNewDamage() > 0 && NicheActs.real(by) && namedFoe(e.getEntity()) && !cuffed(e.getEntity())) {
            e.getEntity().getPersistentData().putUUID(HUNTER, by.getUUID());
            if (ExileSkills.has((ServerPlayer) by, NO_ESCAPE)) e.getEntity().getPersistentData().putLong(PINNED, e.getEntity().level().getGameTime() + PIN_TICKS);
        }
    }

    /** Forge one pair from a chain and an iron ingot. Keep ordinary chains available for their normal uses. */
    @SubscribeEvent
    public void forge(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !NicheActs.real(p)
                || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !e.getItemStack().is(Items.CHAIN) || !p.getOffhandItem().is(Items.IRON_INGOT)
                || e.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CUFFS)
                || !e.getLevel().getBlockState(e.getPos()).is(net.minecraft.tags.BlockTags.ANVIL)
                || !p.level().mayInteract(p, e.getPos()) || !ExileSkills.has(p, MANACLES)
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),e.getPos(),p)) return;
        var cuffs = new net.minecraft.world.item.ItemStack(Items.CHAIN);
        CustomData.update(DataComponents.CUSTOM_DATA, cuffs, t -> t.putBoolean(CUFFS, true));
        cuffs.set(DataComponents.ITEM_NAME, net.minecraft.network.chat.Component.literal("Manacles"));
        if (!p.getAbilities().instabuild) {
            e.getItemStack().shrink(1);
            p.getOffhandItem().shrink(1);
        }
        if (!p.getInventory().add(cuffs)) p.drop(cuffs, false);
        p.level().playSound(null, e.getPos(), net.minecraft.sounds.SoundEvents.ANVIL_USE,
                net.minecraft.sounds.SoundSource.BLOCKS, .75f, 1);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public void onChain(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !namedFoe(e.getTarget())
                || !e.getItemStack().is(Items.CHAIN)
                || !e.getItemStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CUFFS)
                || !e.getTarget().getPersistentData().hasUUID(BOUND)
                || !p.getUUID().equals(e.getTarget().getPersistentData().getUUID(BOUND))) return;
        Entity foe = e.getTarget();
        if (!ExileSkills.has(p, MANACLES)) {
            Cue.no(p, foe, com.cybersicilian.exile_core.cue.Why.UNSKILLED);
            return;
        }
        if (foe.getPersistentData().getLong(PINNED) == Long.MAX_VALUE) return;
        foe.getPersistentData().putLong(PINNED, Long.MAX_VALUE);
        foe.getPersistentData().putUUID(HUNTER, p.getUUID());
        if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
        foe.level().playSound(null, foe.blockPosition(), net.minecraft.sounds.SoundEvents.CHAIN_PLACE,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 0.85f);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Description: every two seconds, a named foe the hunter can see is marked for a hunter who knows it on sight. */
    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !ExileSkills.has(p, DESCRIPTION)) return;
        for (Entity foe : p.level().getEntities(p, new AABB(p.blockPosition()).inflate(SIGHT), Bounty::namedFoe)) {
            if (p.hasLineOfSight(foe)) Cue.mark(p, foe.blockPosition());
        }
    }

    /**
     * Trail: a named foe fled from a hunter (Bounty Hunting 70) who hit it, whether it slipped away or its band
     * faded round it: that hunter, if in the same world, is shown the first stretch of its way to {@code camp}.
     */
    public static void escaped(Entity foe, BlockPos camp) {
        if (!(foe.level() instanceof ServerLevel level) || !foe.getPersistentData().hasUUID(HUNTER)) return;
        if (level.getServer().getPlayerList().getPlayer(foe.getPersistentData().getUUID(HUNTER)) instanceof ServerPlayer p
                && p.level() == level && CrimeActs.level(p, "bounty_hunting") >= TRAIL) {
            for (BlockPos step : trail(foe.blockPosition(), camp)) {
                if (!level.hasChunkAt(step)) break;
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, step.getX(), step.getZ());
                Cue.mark(p, new BlockPos(step.getX(), y, step.getZ()));
            }
        }
    }

    /**
     * The trail's puffs: one every {@link #TRAIL_STEP} blocks on the straight line from {@code from} toward
     * {@code camp}, for {@link #TRAIL_LENGTH} blocks or as far as the camp if it is nearer; heights are {@code from}'s.
     */
    public static java.util.List<BlockPos> trail(BlockPos from, BlockPos camp) {
        double dx = camp.getX() - from.getX(), dz = camp.getZ() - from.getZ();
        double far = Math.sqrt(dx * dx + dz * dz);
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        if (far < 1) return out;
        for (int d = TRAIL_STEP; d <= Math.min(TRAIL_LENGTH, far); d += TRAIL_STEP) {
            out.add(new BlockPos(from.getX() + (int) Math.round(dx / far * d), from.getY(), from.getZ() + (int) Math.round(dz / far * d)));
        }
        return out;
    }
}
