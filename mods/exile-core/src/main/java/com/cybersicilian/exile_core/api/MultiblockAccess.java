package com.cybersicilian.exile_core.api;

import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The multiblock framework for every Exile mod (design bible: Multiblocks; #16): structures are data
 * ({@code data/<ns>/exile/multiblocks/*.json}, see {@link MultiblockDefinition}); a controller block is a subclass of
 * Exile Core's {@code MultiblockControllerBlock} / {@code MultiblockControllerBlockEntity} naming its definition.
 * Frontier, the Oritech fork and Exile Tinkers register their machines that way and use this to look at them. The live
 * instance is {@link ExileServices#multiblocks()}.
 */
public interface MultiblockAccess {
    Optional<MultiblockDefinition> definition(ResourceLocation id);

    Set<ResourceLocation> definitionIds();

    /**
     * Checks a definition with its controller at {@code controller}: whether the blocks around it fit in any of the four
     * rotations (the one {@code facingHint} names tried first) and, if so, how, with its addon counts. Empty when it
     * does not fit, the definition is unknown, or part of the footprint is not loaded.
     */
    Optional<MultiblockMatch> check(ServerLevel level, BlockPos controller, ResourceLocation definition, @Nullable Direction facingHint);

    /** The controller block entity at a position, if there is one. */
    Optional<FormedMultiblock> formedAt(Level level, BlockPos controller);

    /** Before the framework starts: nothing is defined, nothing is formed. */
    MultiblockAccess NONE = new MultiblockAccess() {
        public Optional<MultiblockDefinition> definition(ResourceLocation id) { return Optional.empty(); }

        public Set<ResourceLocation> definitionIds() { return Set.of(); }

        public Optional<MultiblockMatch> check(ServerLevel l, BlockPos p, ResourceLocation d, @Nullable Direction h) { return Optional.empty(); }

        public Optional<FormedMultiblock> formedAt(Level l, BlockPos p) { return Optional.empty(); }
    };
}
