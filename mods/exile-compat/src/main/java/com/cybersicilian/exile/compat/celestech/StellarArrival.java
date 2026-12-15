package com.cybersicilian.exile.compat.celestech;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The stellar alien arrives (Ian, 2026-12-13; #1766): CelesTech registers its companion alien and nothing in the mod
 * or the pack ever spawned it (its spawn egg is hidden), so its bestiary page could not be filled. Now the first time a
 * player carries star matter ({@code #exile_compat:star_matter}, CelesTech's thirteen {@code materia_estelar_*} items),
 * one alien steps out of the air a few blocks off, with a ring of starlight and a chime and no words on screen. It
 * comes once per player, for good: the mark is kept through death. If it is a tameable animal it takes to that player.
 *
 * <p>Nothing here names a CelesTech class: the alien is looked up by id, so a CelesTech without it does nothing and
 * leaves the player unmarked for a later version.
 */
public final class StellarArrival {
    /** Ticks between looks at a player's pack. */
    public static final int EVERY = 100;
    /** The player's mark, under {@link Player#PERSISTED_NBT_TAG}. */
    public static final String KEY = "exile_compat.stellar_arrival";
    public static final ResourceLocation ALIEN = ResourceLocation.fromNamespaceAndPath("celestech", "stellar_alien");
    public static final TagKey<Item> STAR_MATTER =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_compat", "star_matter"));

    private StellarArrival() {}

    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % EVERY != 0 || player.isSpectator() || !player.isAlive()) return;
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(KEY) || !player.getInventory().contains(STAR_MATTER)) return;
        if (!arrive(player)) return;
        kept.putBoolean(KEY, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    /** Brings one alien to the player; false if there is no such creature or the world refused it. */
    public static boolean arrive(ServerPlayer player) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ALIEN).orElse(null);
        if (type == null) return false;
        ServerLevel level = player.serverLevel();
        Entity alien = type.create(level);
        if (alien == null) return false;
        BlockPos at = spot(level, player);
        alien.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot() + 180f, 0f);
        if (alien instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            mob.setPersistenceRequired();
        }
        if (alien instanceof TamableAnimal pet) pet.tame(player);
        if (!level.addFreshEntity(alien)) return false;
        level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.02);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.6f, 0.7f);
        return true;
    }

    /** A place to stand three blocks ahead of the player, or beside them, or failing both where they stand. */
    private static BlockPos spot(ServerLevel level, ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        BlockPos ahead = feet.relative(player.getDirection(), 3);
        for (BlockPos base : new BlockPos[] {ahead, feet.relative(player.getDirection().getClockWise(), 2),
                feet.relative(player.getDirection().getCounterClockWise(), 2)}) {
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = base.above(dy);
                if (level.getBlockState(p.below()).isSolid() && level.isEmptyBlock(p) && level.isEmptyBlock(p.above())) {
                    return p;
                }
            }
        }
        return feet;
    }
}
