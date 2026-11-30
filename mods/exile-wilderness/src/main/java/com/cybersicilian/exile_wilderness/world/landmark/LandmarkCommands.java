package com.cybersicilian.exile_wilderness.world.landmark;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import com.mojang.datafixers.util.Pair;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness landmarks [radius]: where every landmark type stands (vanilla /locate can't see this placement).
 * /exile_wilderness goto &lt;set&gt; [index]: fly there, high up, for Exile Lens tours and checking. A set placed by
 * vanilla's spread (the wayside) goes to the nearest one instead.
 * /exile_wilderness build &lt;kind&gt; [facing]: builds one copy of a landmark kind on the ground where you stand, for
 * tours and tests. It is not a structure start: nothing records it, and it is not discovered.
 */
public final class LandmarkCommands {
    private LandmarkCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("landmarks")
                        .executes(ctx -> list(ctx.getSource(), 5000))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(100, 100000))
                                .executes(ctx -> list(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                .then(Commands.literal("goto").then(Commands.argument("set", StringArgumentType.greedyString())
                        .executes(ctx -> go(ctx.getSource(), StringArgumentType.getString(ctx, "set")))))
                .then(Commands.literal("build").then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(LandmarkKind.values()).map(LandmarkKind::id), b))
                        .executes(ctx -> build(ctx.getSource(), StringArgumentType.getString(ctx, "kind"), Direction.SOUTH))
                        .then(Commands.argument("facing", StringArgumentType.word())
                                .executes(ctx -> build(ctx.getSource(), StringArgumentType.getString(ctx, "kind"),
                                        Direction.byName(StringArgumentType.getString(ctx, "facing"))))))));
    }

    /** Builds a kind at a position on the ground, facing that way; returns the piece (tests read its box). */
    public static LandmarkPiece buildAt(ServerLevel level, LandmarkKind kind, BlockPos ground, Direction facing, long seed) {
        LandmarkPiece piece = new LandmarkPiece(kind, ground, seed, facing);
        piece.buildLive(level, level.getChunkSource().getGenerator());
        return piece;
    }

    private static int build(CommandSourceStack src, String id, Direction facing) {
        LandmarkKind kind = LandmarkKind.byId(id);
        if (kind == null || facing == null || facing.getAxis() == Direction.Axis.Y) {
            src.sendFailure(Component.literal("No landmark kind " + id + " (or no such facing)"));
            return 0;
        }
        ServerLevel level = src.getLevel();
        BlockPos at = BlockPos.containing(src.getPosition());
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        LandmarkPiece piece = buildAt(level, kind, ground, facing, level.getSeed() ^ ground.asLong());
        src.sendSuccess(() -> Component.literal("Built " + piece.name() + " at " + ground.toShortString()), false);
        return 1;
    }

    private static int list(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        int n = 0;
        for (Holder.Reference<StructureSet> set : level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).holders().toList()) {
            if (set.value().placement() instanceof LandmarkPlacement p) {
                List<ChunkPos> at = p.positionsWithin(level.getChunkSource().getGeneratorState(), radius);
                StringBuilder sb = new StringBuilder(set.key().location() + ":");
                for (ChunkPos c : at) {
                    sb.append(" [").append(c.getMiddleBlockX()).append(", ").append(c.getMiddleBlockZ()).append("]");
                }
                src.sendSuccess(() -> Component.literal(sb.toString()), false);
                n++;
            }
        }
        return n;
    }

    /** "goto exile_wilderness:observatory 1" flies to that set's second position; no index means the first. */
    private static int go(CommandSourceStack src, String arg) {
        String[] parts = arg.trim().split("\\s+");
        int index = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        ServerLevel level = src.getLevel();
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            return 0;
        }
        for (Holder.Reference<StructureSet> set : level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).holders().toList()) {
            if (set.key().location().toString().equals(parts[0]) && set.value().placement() instanceof LandmarkPlacement p) {
                List<ChunkPos> at = p.positionsWithin(level.getChunkSource().getGeneratorState(), 100000);
                if (index >= at.size()) {
                    return 0;
                }
                ChunkPos c = at.get(index);
                player.teleportTo(level, c.getMiddleBlockX() + 0.5, 250, c.getMiddleBlockZ() + 0.5, player.getYRot(), player.getXRot());
                return 1;
            }
            if (set.key().location().toString().equals(parts[0])) {
                // A spread set: the nearest candidate by its grid and biome (SpreadFinder), else as /locate finds it.
                Holder<Structure> structure = set.value().structures().get(0).structure();
                BlockPos p;
                if (set.value().placement() instanceof RandomSpreadStructurePlacement spread) {
                    ChunkPos c = SpreadFinder.nearest(level, spread, structure, player.chunkPosition(), 24);
                    p = c == null ? null : c.getMiddleBlockPosition(0);
                } else {
                    Pair<BlockPos, Holder<Structure>> found = level.getChunkSource().getGenerator()
                            .findNearestMapStructure(level, HolderSet.direct(structure), player.blockPosition(), 64, false);
                    p = found == null ? null : found.getFirst();
                }
                if (p == null) {
                    src.sendFailure(Component.literal("None of " + parts[0] + " found near here"));
                    return 0;
                }
                player.teleportTo(level, p.getX() + 0.5, 250, p.getZ() + 0.5, player.getYRot(), player.getXRot());
                return 1;
            }
        }
        src.sendFailure(Component.literal("No landmark set " + parts[0]));
        return 0;
    }
}
