package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Loot condition {@code exile_wilderness:ring}: true when the loot's origin (a chest, a brushed block, a pot) stands
 * in one of the named rings of the ring layout. Structure loot uses it to roll the act of the ring it stands in
 * (tools/progression/structure_loot.py). In a level without the ring layout it answers {@code default}.
 *
 * <pre>{"condition": "exile_wilderness:ring", "rings": ["frontier"], "default": false}</pre>
 */
public record InRing(List<String> rings, boolean whenNone) implements LootItemCondition {
    public static final MapCodec<InRing> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.listOf().fieldOf("rings").forGetter(InRing::rings),
            Codec.BOOL.optionalFieldOf("default", false).forGetter(InRing::whenNone)).apply(i, InRing::new));

    public static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ExileWilderness.MODID);
    public static final DeferredHolder<LootItemConditionType, LootItemConditionType> TYPE =
            TYPES.register("ring", () -> new LootItemConditionType(CODEC));

    private static final net.minecraft.resources.ResourceLocation WELKIN =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "welkin");

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        // Mob levels follow the rings (#2474): Core asks which ring a creature stands in.
        // The Welkin stands over the overworld at the same x and z, so it reads the overworld's rings.
        com.cybersicilian.exile_core.api.ExileServices.installRings((level, pos) -> ringAt(
                level.dimension().location().equals(WELKIN) ? level.getServer().overworld() : level, Vec3.atCenterOf(pos)));
    }

    @Override
    public LootItemConditionType getType() {
        return TYPE.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.ORIGIN);
    }

    @Override
    public boolean test(LootContext ctx) {
        return RingPick.in(rings, ringAt(ctx.getLevel(), ctx.getParamOrNull(LootContextParams.ORIGIN)), whenNone);
    }

    /** The ring's name at a position, or null where the level has no ring layout (or there is no position). */
    static String ringAt(ServerLevel level, Vec3 at) {
        if (at == null) {
            return null;
        }
        RingLayout layout = layoutOf(level);
        return layout == null ? null : layout.ringName(ringIndex(layout, at.x, at.z));
    }

    /** The level's ring layout, or null where it has none (the Nether, a flat test world). */
    static RingLayout layoutOf(ServerLevel level) {
        return level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource source
                ? source.layout() : null;
    }

    /** The ring index a column counts as ({@link RingPick#clamp}: past the border it is the last ring). */
    static int ringIndex(RingLayout layout, double x, double z) {
        return RingPick.clamp(layout.ringOf(layout.cellAt((int) Math.floor(x), (int) Math.floor(z))), layout.ringCount());
    }
}
