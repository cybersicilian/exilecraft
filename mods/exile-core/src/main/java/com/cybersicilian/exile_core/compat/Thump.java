package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.ThumpRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Percussive Maintenance (#1275), the niche skill, on Create's own breaks ({@link CreateBreaks}, #1274). A thump is a
 * left click with a fist or a blunt weapon. On a block next to the spot a machine popped from, with a chance, the
 * machine goes back as it was, picking up its dropped parts as Field Repair's wrench does ({@link MachineWrench#putBack}).
 * The chance is {@link ThumpRules#chance}: one in ten, one in three from Good Thump (20), plus the skill's
 * {@value #CHANCE} bonus. A bare fist that misses hurts, less with {@value #HURT}. A thump that works pays
 * {@code exile_core:thump} ({@code act_xp/niche.json}), at most once per {@value #PAY_GAP} ticks.
 *
 * <p>The other unlocks and the Wrench Monkey branch (#1280): Sweet Spot (45) sparks the broken spots near you, once a
 * second ({@link #secondly}, on {@link Diagnose}'s tick); Kick Start (70) keeps a thumped overstressed machine's
 * network turning for {@value #KICK_TICKS} ticks; Fixed It (99) guards a machine you thumped back from over-speed for a
 * day. Rattle Test plays a rattle pitched by how near Create's speed limit a thumped machine runs; Jiggle the Handle
 * clears its flicker tally; Sympathetic Tap puts back every broken spot beside the block, not just the first; Spite Fix
 * always mends a machine that broke twice in a day; Hammer Time makes a blunt weapon's thump always work.
 */
public final class Thump {
    public static final ResourceLocation ACT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "thump");
    static final TagKey<Item> BLUNT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/blunt"));
    static final String SKILL = "percussive_maintenance";
    static final String CHANCE = "percussive_maintenance.chance_thump_works", HURT = "percussive_maintenance.hurt_hand_thump";
    public static final String RATTLE_TEST = "percussive_maintenance.rattle_test", JIGGLE = "percussive_maintenance.jiggle_the_handle",
            SYMPATHETIC_TAP = "percussive_maintenance.sympathetic_tap", SPITE_FIX = "percussive_maintenance.spite_fix",
            HAMMER_TIME = "percussive_maintenance.hammer_time";
    static final int GOOD_THUMP_LEVEL = 20, SWEET_SPOT_LEVEL = 45, KICK_START_LEVEL = 70, FIXED_IT_LEVEL = 99;
    /** KICK_GAP: one Kick Start per network per day (default, 30 Nov: no cooldown let a kicked network run overstressed forever). */
    static final long PAY_GAP = 600, KICK_TICKS = 1200, KICK_GAP = 24000;
    static final float FIST_HURT = 1;
    /** How far (blocks, each axis) Sweet Spot shows sparks. */
    static final int SPARK_REACH = 16;

    private Thump() {}

    public static boolean obstructed(ServerPlayer p,BlockPos pos) {
        var held = p.getMainHandItem();
        return (held.isEmpty() || held.is(BLUNT))
                && p.serverLevel().getBlockEntity(pos) instanceof com.cybersicilian.exile_core.compat.create.Obstruction;
    }

    public static boolean clear(ServerPlayer p,BlockPos pos) {
        if (!obstructed(p,pos) || !ExileSkills.has(p,"percussive_maintenance.dislodge")
                || !com.cybersicilian.exile_core.compat.create.Obstruction.access(p,pos)
                || !(p.serverLevel().getBlockEntity(pos) instanceof com.cybersicilian.exile_core.compat.create.Obstruction load)
                || !load.exile$clear(p)) return false;
        com.cybersicilian.exile_core.cue.Cue.done(p.serverLevel(),pos);
        if (NicheActs.rationed(p,"thump",PAY_GAP))
            NicheActs.credit(p,ACT,BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(pos).getBlock()),0);
        return true;
    }

    static void init(IEventBus game) {
        game.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !(e.getLevel() instanceof ServerLevel level)) return;
            ItemStack held = p.getMainHandItem();
            if (!held.isEmpty() && !held.is(BLUNT)) return;
            if (!e.isCanceled() && clear(p,e.getPos())) {
                e.setCanceled(true);
                return;
            }
            if (level.getBlockEntity(e.getPos()) instanceof KineticBlockEntity k) machine(p, level, k);
            List<BlockPos> spots = brokenBeside(level, e.getPos());
            if (!spots.isEmpty()) thump(p, level, spots, held.isEmpty());
        });
    }

    private static Skill skill() { return Skill.require(SKILL); }

    /** Every spot beside {@code pos} that Create broke a machine from, in {@link Direction} order. */
    static List<BlockPos> brokenBeside(ServerLevel level, BlockPos pos) {
        CreateBreaks breaks = CreateBreaks.get(level);
        List<BlockPos> out = new ArrayList<>();
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (breaks.broken(n, level.getGameTime()).isPresent()) out.add(n);
        }
        return out;
    }

    /** One thump at the broken {@code spot}; whether it put the machine back. */
    public static boolean thump(ServerPlayer p, ServerLevel level, BlockPos spot, boolean fist) {
        return thump(p, level, List.of(spot), fist) > 0;
    }

    /** One thump beside broken {@code spots} (the first, or every one with Sympathetic Tap); how many went back. */
    public static int thump(ServerPlayer p, ServerLevel level, List<BlockPos> spots, boolean fist) {
        CreateBreaks breaks = CreateBreaks.get(level);
        long now = level.getGameTime();
        int lvl = ExileSkills.level(p, skill());
        boolean lucky = !fist && ExileSkills.has(p, HAMMER_TIME)
                || p.getRandom().nextDouble() < ThumpRules.chance(lvl >= GOOD_THUMP_LEVEL, ExileSkills.bonus(p, CHANCE));
        boolean spite = ExileSkills.has(p, SPITE_FIX);
        List<BlockPos> tried = ExileSkills.has(p, SYMPATHETIC_TAP) ? spots : spots.subList(0, Math.min(1, spots.size()));
        int back = 0;
        BlockState first = null;
        for (BlockPos spot : tried) {
            Optional<CreateBreaks.Broken> b = breaks.broken(spot, now);
            if (b.isEmpty() || !(lucky || spite && b.get().spite())) continue;
            if (MachineWrench.putBack(p, level, spot) != MachineWrench.PutBack.DONE) continue;
            if (lvl >= FIXED_IT_LEVEL) breaks.fix(spot, now + ThumpRules.DAY);
            if (first == null) first = b.get().state();
            back++;
        }
        if (first != null && NicheActs.rationed(p, "thump", PAY_GAP)) {
            NicheActs.credit(p, ACT, BuiltInRegistries.BLOCK.getKey(first.getBlock()), 0);
        }
        if (back == 0 && !lucky && fist) {
            float hurt = FIST_HURT * (float) (1 - Mth.clamp(ExileSkills.bonus(p, HURT), 0, 1));
            if (hurt > 0) p.hurt(p.damageSources().generic(), hurt);
        }
        return back;
    }

    /** A thump on a working machine: Rattle Test, Jiggle the Handle and Kick Start. */
    static void machine(ServerPlayer p, ServerLevel level, KineticBlockEntity k) {
        if (ExileSkills.has(p, RATTLE_TEST)) {
            float limit = AllConfigs.server().kinetics.maxRotationSpeed.get();
            p.playNotifySound(SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.8f, ThumpRules.rattlePitch(k.getTheoreticalSpeed(), limit));
        }
        if (ExileSkills.has(p, JIGGLE) && k instanceof FlickerSettle f) f.exile$settleFlicker();
        kickStart(p, level, k);
    }

    /** Kick Start: whether the thump got {@code k}'s overstressed network turning for {@value #KICK_TICKS} ticks. */
    public static boolean kickStart(ServerPlayer p, ServerLevel level, KineticBlockEntity k) {
        if (ExileSkills.level(p, skill()) < KICK_START_LEVEL || !k.isOverStressed() || !k.hasNetwork()) return false;
        CreateBreaks breaks = CreateBreaks.get(level);
        long now = level.getGameTime();
        if (!breaks.mayKick(k.network, now, KICK_GAP)) return false;
        breaks.kick(k.network, k.getBlockPos(), now, now + KICK_TICKS);
        k.getOrCreateNetwork().sync();
        level.playSound(null, k.getBlockPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4f, 1.4f);
        return true;
    }

    /** Once a second per player: lets worn-off kicks in their level stop, and shows Sweet Spot's sparks. */
    static void secondly(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        CreateBreaks breaks = CreateBreaks.get(level);
        for (BlockPos pos : breaks.wornOffKicks(now)) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof KineticBlockEntity k && k.hasNetwork()) k.getOrCreateNetwork().sync();
        }
        if (ExileSkills.level(p, skill()) < SWEET_SPOT_LEVEL) return;
        for (BlockPos s : breaks.brokenNear(p.blockPosition(), SPARK_REACH, now)) {
            level.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, false, s.getX() + 0.5, s.getY() + 0.5, s.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
        }
    }
}
