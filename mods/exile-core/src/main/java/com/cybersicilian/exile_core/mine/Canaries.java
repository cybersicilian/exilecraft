package com.cybersicilian.exile_core.mine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The caged canary (#321): a songbird ({@link DeepMine#CANARIES}: Naturalist's canary first) shut in Supplementaries'
 * cage, carried in hand or set down near the face, sings now and then as you dig in good air and falls quiet in bad
 * ({@link com.cybersicilian.exile.rules.world.MineAir#canary}). Silence is the warning. Supplementaries is read by
 * name: a cage keeps its bird as the saved entity's {@code id} somewhere in the block entity's or the item's data, and
 * that is all we look at, so Core needs no build dependency on it.
 */
public final class Canaries {
    /** Supplementaries' cage, as a block and as an item. */
    static final ResourceLocation CAGE = ResourceLocation.fromNamespaceAndPath("supplementaries", "cage");
    /** How far from the face a set-down cage is heard. */
    static final int HEAR = 8;
    /** One mined block in this many gets a song in good air: often enough that its absence is noticed. */
    static final int SONG_ODDS = 3;

    private Canaries() {}

    /** Where each canary near {@code player} is: the player for one in hand, the cage's block for one set down. */
    static List<Vec3> near(ServerLevel level, ServerPlayer player, BlockPos face) {
        List<Vec3> out = new ArrayList<>();
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(hand);
            if (BuiltInRegistries.ITEM.getKey(s.getItem()).equals(CAGE) && holdsCanary(level, s)) out.add(player.position());
        }
        int minX = (face.getX() - HEAR) >> 4, maxX = (face.getX() + HEAR) >> 4;
        int minZ = (face.getZ() - HEAR) >> 4, maxZ = (face.getZ() + HEAR) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (!p.closerThan(face, HEAR)) continue;
                    if (!BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).equals(CAGE)) continue;
                    if (holds(be.saveWithoutMetadata(level.registryAccess()))) out.add(Vec3.atCenterOf(p));
                }
            }
        }
        return out;
    }

    /** True when a cage item's saved data holds a canary. */
    static boolean holdsCanary(ServerLevel level, ItemStack cage) {
        Tag saved = cage.saveOptional(level.registryAccess());
        return saved instanceof CompoundTag c && holds(c);
    }

    /** True when any entity id saved anywhere in {@code tag} is a canary. */
    static boolean holds(CompoundTag tag) {
        for (String key : tag.getAllKeys()) {
            Tag t = tag.get(key);
            if (t == null) continue;
            if (key.equals("id") && t.getId() == Tag.TAG_STRING && isCanary(t.getAsString())) return true;
            if (t instanceof CompoundTag c && holds(c)) return true;
            if (t instanceof ListTag l) for (Tag e : l) if (e instanceof CompoundTag c && holds(c)) return true;
        }
        return false;
    }

    static boolean isCanary(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return false;
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
        return type.isPresent() && type.get().is(DeepMine.CANARIES);
    }

    /** A song from each canary: called for good air only, so a working where they never sing is bad air. */
    static void sing(ServerLevel level, List<Vec3> birds) {
        for (Vec3 at : birds) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PARROT_AMBIENT, SoundSource.NEUTRAL, 0.6F,
                    1.6F + level.random.nextFloat() * 0.3F);
        }
    }
}
