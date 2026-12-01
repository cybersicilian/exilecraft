package com.li64.tide.data.fishing;

import com.li64.tide.data.ModAssociatedEntry;
import com.li64.tide.data.fishing.conditions.FishingCondition;
import com.li64.tide.data.fishing.conditions.types.FluidVolumeCondition;
import com.li64.tide.data.fishing.modifiers.FishingModifier;
import com.li64.tide.data.fishing.selector.FishingEntry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Friendsgiving fork (FORK.md, change 11): a catch that is a creature, not an item, such as a boss fished up at the
 * bobber. Files live in {@code data/<namespace>/fishing/creatures/}, beside fish, loot and crates, and join the same
 * weighted pick behind the same conditions (a {@code tide:bait} lure, the water, depth, moon phase and the rest).
 *
 * <p>Fair by default: it bites only where its body fits in the water at the bobber ({@link #spawnPoint}), and, unless
 * its own conditions name a {@code tide:fluid_volume}, only in a body of water at least {@link #DEFAULT_ROOM}. The hook
 * warns of it before it comes up ({@code CreatureSurfacing}): a heavy bite, then {@code surface_ticks} of a taut line.
 */
public record CreatureCatchData(ResourceLocation entity,
                                List<String> associatedMods,
                                List<FishingCondition> conditions,
                                List<FishingModifier> modifiers,
                                double weight, double quality, int surfaceTicks) implements FishingEntry, ModAssociatedEntry {

    /** Room a creature needs when its file names none: 200 water blocks in the 9 x 9 box 6 deep under the bobber. */
    public static final FluidVolumeCondition DEFAULT_ROOM = new FluidVolumeCondition(200, 4, 6);

    public static final Codec<CreatureCatchData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("entity").forGetter(CreatureCatchData::entity),
            Codec.STRING.listOf().optionalFieldOf("associated_mods", List.of()).forGetter(CreatureCatchData::associatedMods),
            FishingCondition.CODEC.listOf().optionalFieldOf("conditions", List.of()).forGetter(CreatureCatchData::conditions),
            FishingModifier.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(CreatureCatchData::modifiers),
            Codec.DOUBLE.optionalFieldOf("weight", 0.0).forGetter(CreatureCatchData::weight),
            Codec.DOUBLE.optionalFieldOf("quality", 0.0).forGetter(CreatureCatchData::quality),
            Codec.intRange(1, 200).optionalFieldOf("surface_ticks", 60).forGetter(CreatureCatchData::surfaceTicks)
    ).apply(instance, CreatureCatchData::new));

    public Optional<EntityType<?>> type() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(entity);
    }

    @Override
    public boolean isValid() {
        return ModAssociatedEntry.super.isValid() && type().isPresent();
    }

    @Override
    public String invalidReason() {
        return type().isPresent() ? ModAssociatedEntry.super.invalidReason() : "no entity type '" + entity + "'";
    }

    @Override
    public double weight(FishingContext context) {
        return this.modifyWeight(weight, quality, modifiers, context);
    }

    @Override
    public boolean shouldKeep(FishingContext context) {
        if (!conditions.stream().allMatch(condition -> condition.test(context))) return false;
        boolean roomNamed = conditions.stream().anyMatch(condition -> condition instanceof FluidVolumeCondition);
        if (!roomNamed && !DEFAULT_ROOM.test(context)) return false;
        return spawnPoint(context.level(), context.pos()).isPresent();
    }

    /** Nothing comes up until the hook is reeled in; the hook reads this entry from the result. */
    @Override
    public CatchResult getResult(FishingContext context) {
        return emptyResult();
    }

    /**
     * Where the creature comes up for a bobber at {@code bobber}: its feet in water under the bobber, as deep as its
     * height reaches (its top at the surface) and no shallower than the bobber's block, with nothing solid in its box.
     */
    public Optional<Vec3> spawnPoint(Level level, Vec3 bobber) {
        EntityType<?> type = type().orElse(null);
        if (type == null) return Optional.empty();
        int top = Mth.floor(bobber.y);
        int height = Math.max(1, Mth.ceil(type.getHeight()));
        for (int y = top + 1 - height; y <= top; y++) {
            Vec3 feet = new Vec3(bobber.x, y, bobber.z);
            if (level.getFluidState(BlockPos.containing(feet)).is(FluidTags.WATER)
                    && level.noCollision(type.getSpawnAABB(feet.x, feet.y, feet.z))) return Optional.of(feet);
        }
        return Optional.empty();
    }

    @Override
    public MutableComponent getTestKey() {
        return Component.translatableWithFallback("commands.fishing.entries.creature", "Creature")
                .append(" \"").append(Component.literal(entity.toString())).append("\"");
    }
}
