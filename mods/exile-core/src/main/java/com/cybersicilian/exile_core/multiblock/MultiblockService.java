package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile_core.multiblock.form.SiteFrames;
import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockLookup;
import com.cybersicilian.exile.rules.multiblock.Facing;
import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile_core.api.FormedMultiblock;
import com.cybersicilian.exile_core.api.MultiblockAccess;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Exile Core's {@link MultiblockAccess}: reads the world into the pure matcher in exile-rules, tags included. */
public final class MultiblockService implements MultiblockAccess {
    public static final MultiblockService INSTANCE = new MultiblockService();

    private MultiblockService() {}

    /** The block at a position as the matcher sees it: its id and every tag it carries. */
    public static BlockInfo info(BlockState s) {
        if (s.isAir()) return BlockInfo.AIR;
        Set<String> tags = new HashSet<>();
        s.getTags().forEach(t -> tags.add(t.location().toString()));
        return new BlockInfo(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), tags);
    }

    /** The level as a lookup relative to {@code controller}. */
    public static BlockLookup lookup(ServerLevel level, BlockPos controller) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        return (dx, dy, dz) -> info(level.getBlockState(m.set(controller.getX() + dx, controller.getY() + dy, controller.getZ() + dz)));
    }

    /** Whether everything a structure at {@code controller} could reach is loaded, so a check means something. */
    public static boolean loaded(ServerLevel level, BlockPos controller, MultiblockDefinition def) {
        return loaded(level, controller, def.reach());
    }

    /** Use a cached reach when a controller repeatedly checks an unchanged structure. */
    public static boolean loaded(ServerLevel level, BlockPos controller, int r) {
        return level.hasChunksAt(controller.offset(-r, 0, -r), controller.offset(r, 0, r));
    }

    @Override
    public Optional<MultiblockDefinition> definition(ResourceLocation id) { return MultiblockTable.INSTANCE.get(id); }

    @Override
    public Set<ResourceLocation> definitionIds() { return MultiblockTable.INSTANCE.ids(); }

    @Override
    public Optional<MultiblockMatch> check(ServerLevel level, BlockPos controller, ResourceLocation definition, @Nullable Direction facingHint) {
        Optional<MultiblockDefinition> def = MultiblockTable.INSTANCE.get(definition);
        if (def.isEmpty() || !loaded(level, controller, def.get())) return Optional.empty();
        int first = facingHint == null || facingHint.getAxis().isVertical() ? 0 : Facing.valueOf(facingHint.name()).rotation();
        var original=def.get().pattern().match(lookup(level, controller), first);
        var variant=original.isPresent() ? null : SiteFrames.variant(definition);
        return variant==null ? original : variant.pattern().match(lookup(level,controller),first)
                .filter(hit->SiteFrames.fits(level,controller,definition,hit.rotation()));
    }

    @Override
    public Optional<FormedMultiblock> formedAt(Level level, BlockPos controller) {
        return level.getBlockEntity(controller) instanceof FormedMultiblock f ? Optional.of(f) : Optional.empty();
    }
}
