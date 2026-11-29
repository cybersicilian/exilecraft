package com.cybersicilian.exile_core.command;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.PollutionAccess;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /exile stats} and {@code /exile scanroom}: the first slice's way to see the rules working before the
 * skill book and HUD exist (#5).
 */
public final class ExileCommand {
    private ExileCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("exile")
                .then(Commands.literal("stats").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    for (String line : ExileXp.of(player).summaryLines()) {
                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("pollution").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    BlockPos at = player.blockPosition();
                    PollutionAccess air = ExileServices.pollution();
                    double here = air.airAt(player.level(), at);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Air here %.1f (pressure %.2f); mean over 3 chunks %.1f (pressure %.2f); crops grow at x%.2f",
                            here, air.pressure(player.level(), at, 0), air.meanAir(player.level(), at, 3),
                            air.pressure(player.level(), at, 3), air.cropGrowth(player.level(), at))), false);
                    return 1;
                }))
                .then(Commands.literal("scanroom").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    BlockPos at = player.blockPosition();
                    RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(player.level()),
                            new Pos(at.getX(), at.getY(), at.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
                    double score = HomeScore.roomScore(room, 0);
                    RoomSummary summary = RoomSummaries.of(player.level(), room);
                    PlayerData data = ExileXp.of(player);
                    if (score > 0) data.recordRoom(at.asLong(), score);
                    java.util.List<String> problems = HomeScore.problems(room);
                    String verdict = score > 0 ? String.format("Room scores %.1f", score)
                            : problems.isEmpty() ? "Not a home room yet: it needs a bed or a seat"
                            : "Not a valid room: " + String.join(", ", problems);
                    ctx.getSource().sendSuccess(() -> Component.literal(verdict), false);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Volume %d, floor %d, doors %d, windows %d, light %d, furniture %s, work %s",
                            summary.volume(), room.floorArea(), summary.doors(), summary.windows(),
                            summary.light(), summary.furniture(), summary.workBlocks())), false);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Home x%.2f, total XP multiplier x%.2f", data.homeMultiplier(), data.multiplier())), false);
                    return 1;
                })));
    }
}
