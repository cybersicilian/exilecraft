package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Creatures kept in a block: a Supplementaries jar or cage, a fish tank (#1181, the terrarium room). Those mods are read
 * by name, never compiled against: a holder keeps its creature as the saved entity's {@code id} somewhere in its data
 * (a jar of fish may keep the filled bucket's item id instead), so the saved data is walked for ids that name a living
 * creature. The caged canary ({@link com.cybersicilian.exile_core.mine.Canaries}) reads cages the same way.
 */
public final class KeptCreatures {
    /** Blocks that can keep a live creature: jars, cages, tanks. */
    public static final TagKey<Block> HOLDERS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room/keeps_creatures"));

    private KeptCreatures() {}

    /** Whether the holder block at {@code pos} keeps a live creature. */
    public static boolean keeps(Level level, BlockPos pos) {
        return kept(level, pos).isPresent();
    }

    public static Optional<EntityType<?>> kept(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(HOLDERS)) return Optional.empty();
        var bottle = bottled(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (bottle.isPresent()) return bottle.flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
        BlockEntity be = level.getBlockEntity(pos);
        return be == null ? Optional.empty() : find(be.saveWithoutMetadata(level.registryAccess()), t -> true);
    }

    /** Bok's bottles encode the occupant in the block id, without a block entity. */
    static Optional<ResourceLocation> bottled(ResourceLocation block) {
        if (!block.getNamespace().equals("butterflies")) return Optional.empty();
        String path = block.getPath();
        if (path.startsWith("bottled_butterfly_")) return Optional.of(block.withPath(path.substring("bottled_butterfly_".length())));
        if (path.startsWith("bottled_caterpillar_")) {
            return Optional.of(block.withPath(path.substring("bottled_caterpillar_".length()) + "_caterpillar"));
        }
        return Optional.empty();
    }

    /** The first living creature named anywhere in {@code tag} that {@code which} accepts. */
    public static Optional<EntityType<?>> find(CompoundTag tag, Predicate<EntityType<?>> which) {
        for (String key : tag.getAllKeys()) {
            Tag t = tag.get(key);
            if (t == null) continue;
            if (key.equals("id") && t.getId() == Tag.TAG_STRING) {
                Optional<EntityType<?>> type = creature(t.getAsString()).filter(which);
                if (type.isPresent()) return type;
            }
            Optional<EntityType<?>> inner = t instanceof CompoundTag c ? find(c, which) : Optional.empty();
            if (inner.isPresent()) return inner;
            if (t instanceof ListTag l) {
                for (Tag e : l) {
                    inner = e instanceof CompoundTag c ? find(c, which) : Optional.empty();
                    if (inner.isPresent()) return inner;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The living creature an id names: an entity type that isn't a thing (boats, carts, items are MISC), or a filled
     * mob bucket's item, read as the creature its id names ({@code cod_bucket} keeps a cod; the bucket has no getter).
     */
    static Optional<EntityType<?>> creature(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return Optional.empty();
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
        if (type.isPresent()) return type.filter(t -> t.getCategory() != MobCategory.MISC);
        boolean bucket = rl.getPath().endsWith("_bucket")
                && BuiltInRegistries.ITEM.getOptional(rl).filter(i -> i instanceof MobBucketItem).isPresent();
        if (!bucket) return Optional.empty();
        String mob = rl.getPath().substring(0, rl.getPath().length() - "_bucket".length());
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), mob));
    }
}
