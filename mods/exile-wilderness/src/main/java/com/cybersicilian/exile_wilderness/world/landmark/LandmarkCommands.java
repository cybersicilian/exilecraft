package com.cybersicilian.exile_wilderness.world.landmark;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness landmarks [radius]: where every landmark type stands (vanilla /locate can't see this placement).
 * /exile_wilderness goto &lt;set&gt; [index]: fly there, high up, for Exile Lens tours and checking.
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
                        .executes(ctx -> go(ctx.getSource(), StringArgumentType.getString(ctx, "set"))))));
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
        }
        src.sendFailure(Component.literal("No landmark set " + parts[0]));
        return 0;
    }
}
