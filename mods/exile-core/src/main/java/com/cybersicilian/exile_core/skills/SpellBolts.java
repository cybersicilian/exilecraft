package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Channeling's perks on a spell bolt meeting a wall (#2421): <b>Bank Shot</b> (the bolt bounces off once) and
 * <b>Spillover</b> (where it first strikes, its element lands: fire burns beside the block, frost glazes water to ice and
 * lays snow, water pools). A bolt is any projectile in {@code exile_core:projectiles/spells}; its element is which of
 * {@code projectiles/spells/fire}, {@code /frost} and {@code /water} it is in.
 * <p>
 * Spell mods resolve a block hit inside their own tick, without the impact event (Iron's calls {@code onHit} itself),
 * so each watched bolt looks one tick ahead before it moves: when its flight would meet a block this tick, the wall is
 * met here, first.
 */
public final class SpellBolts {
    static final TagKey<EntityType<?>> SPELLS = tag("projectiles/spells"), FIRE = tag("projectiles/spells/fire"),
            FROST = tag("projectiles/spells/frost"), WATER = tag("projectiles/spells/water");
    static final String BOUNCED = "exile_bank_shot";
    /** Frost glazes water within this many blocks of where it strikes. */
    static final int GLAZE = 1;

    /** Bolts cast by a player holding either perk, until they first meet a wall. Server thread only. */
    private static final Set<Projectile> WATCHED = Collections.newSetFromMap(new WeakHashMap<>());

    private SpellBolts() {}

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(SpellBolts::onJoin);
        NeoForge.EVENT_BUS.addListener(SpellBolts::onTick);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile pr)
                || !pr.getType().is(SPELLS) || !(pr.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, ChannelingPerks.BANK_SHOT) || ExileSkills.has(p, ChannelingPerks.SPILLOVER)) WATCHED.add(pr);
    }

    private static void onTick(EntityTickEvent.Pre e) {
        if (!(e.getEntity() instanceof Projectile pr) || !WATCHED.contains(pr)) return;
        if (!(pr.getOwner() instanceof ServerPlayer p) || !(pr.level() instanceof ServerLevel level)) {
            WATCHED.remove(pr);
            return;
        }
        Vec3 from = pr.position(), v = pr.getDeltaMovement();
        if (v.lengthSqr() < 1e-6) return;
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pr));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        WATCHED.remove(pr);
        if (ExileSkills.has(p, ChannelingPerks.SPILLOVER)) spill(level, p, pr, hit);
        if (!pr.getPersistentData().getBoolean(BOUNCED) && ExileSkills.has(p, ChannelingPerks.BANK_SHOT)) bounce(level, pr, v, hit);
    }

    /** Bank Shot: the bolt's flight turned off the face it would meet, as a ball off a cushion. */
    private static void bounce(ServerLevel level, Projectile pr, Vec3 v, BlockHitResult hit) {
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        pr.setDeltaMovement(v.subtract(n.scale(2 * v.dot(n))));
        pr.getPersistentData().putBoolean(BOUNCED, true);
        pr.hurtMarked = true;
        Vec3 at = hit.getLocation();
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.1);
        level.playSound(null, hit.getBlockPos(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    public static void directImpact(ServerPlayer player, Projectile pr, BlockHitResult hit) {
        if (WATCHED.remove(pr) && ExileSkills.has(player,ChannelingPerks.SPILLOVER))
            spill(player.serverLevel(),player,pr,hit);
    }

    private static boolean permitted(ServerLevel level, ServerPlayer p, BlockPos pos) {
        return p.mayBuild() && level.hasChunkAt(pos) && level.mayInteract(p,pos)
                && level.getWorldBorder().isWithinBounds(pos)
                && !com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,pos,p);
    }

    /** Spillover: the bolt's element lands where it strikes. */
    private static void spill(ServerLevel level, ServerPlayer p, Projectile pr, BlockHitResult hit) {
        Direction face = hit.getDirection();
        BlockPos out = hit.getBlockPos().relative(face);
        if (!permitted(level,p,out)) return;
        if (pr.getType().is(FIRE)) {
            if (BaseFireBlock.canBePlacedAt(level, out, face)) level.setBlockAndUpdate(out, BaseFireBlock.getState(level, out));
        } else if (pr.getType().is(FROST)) {
            glaze(level, p, out);
        } else if (pr.getType().is(WATER)) {
            if (level.getBlockState(out).canBeReplaced() && level.getFluidState(out).isEmpty() && !level.dimensionType().ultraWarm()) {
                level.setBlockAndUpdate(out, Blocks.WATER.defaultBlockState());
            }
        }
    }

    /** Frost: still water near the strike glazes over (frosted ice, which thaws as a frost walker's does), fire goes out, snow settles. */
    private static void glaze(ServerLevel level, ServerPlayer p, BlockPos out) {
        for (BlockPos pos : BlockPos.betweenClosed(out.offset(-GLAZE, -GLAZE, -GLAZE), out.offset(GLAZE, GLAZE, GLAZE))) {
            if (!permitted(level,p,pos)) continue;
            if (level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).isSourceOfType(Fluids.WATER)) {
                level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
                level.scheduleTick(pos.immutable(), Blocks.FROSTED_ICE, Mth.nextInt(level.getRandom(), 60, 120));
            }
        }
        if (level.getBlockState(out).is(BlockTags.FIRE)) {
            level.removeBlock(out, false);
        } else if (level.getBlockState(out).isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, out)) {
            level.setBlockAndUpdate(out, Blocks.SNOW.defaultBlockState());
        }
    }
}
