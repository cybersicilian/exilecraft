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
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.RoomSummaries;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /exile stats} and {@code /exile scanroom}: the first slice's way to see the rules working before the
 * skill book and HUD exist (#5). {@code /exile hop} (operators and portals only) lands a portal arrival on the rim.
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
                            "Air here %.1f (pressure %.2f); mean over 3 chunks %.1f (pressure %.2f); crops grow at x%.2f;"
                                    + " level total %.0f (raid evolution %.2f)",
                            here, air.pressure(player.level(), at, 0), air.meanAir(player.level(), at, 3),
                            air.pressure(player.level(), at, 3), air.cropGrowth(player.level(), at),
                            air.cumulative(player.level()), air.evolution(player.level()))), false);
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
                    java.util.List<String> problems = HomeScore.problems(room);
                    String verdict = score > 0 ? String.format("Room scores %.1f", score)
                            : problems.isEmpty() ? "Not a home room yet: it needs a bed or a seat"
                            : "Not a valid room: " + String.join(", ", problems);
                    ctx.getSource().sendSuccess(() -> Component.literal(verdict), false);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Volume %d, floor %d, doors %d, windows %d, light %d, furniture %s, work %s",
                            summary.volume(), room.floorArea(), summary.doors(), summary.windows(),
                            summary.light(), summary.furniture(), summary.workBlocks())), false);
                    // What the room is for, by the rules or a structure's plan (a capital's rooms, #1686); no judge call.
                    com.cybersicilian.exile.rules.RoomTyper.Typed typed = ExileServices.roomTyper().type(summary,
                            System.currentTimeMillis(), player.level().dimension().location().toString(),
                            com.cybersicilian.exile.rules.HouseScan.bounds(room));
                    ctx.getSource().sendSuccess(() -> Component.literal("Type " + typed.type() + " (" + typed.source() + ")"), false);
                    com.cybersicilian.exile.rules.RoomClimate.Effects fx = summary.climate();
                    com.cybersicilian.exile.rules.RoomClimate.Reading now = com.cybersicilian.exile.rules.RoomClimate.read(
                            fx, RoomClimates.outdoor(player.level(), at), RoomClimates.sunNow(player.level(), at));
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Climate %.1f °C %s, humidity %.2f %s, food keeps as %s (heat %d, cold %d, water %d,"
                                    + " sky glass %d, cover %d, insulation %.2f)",
                            now.tempC(), now.warmth().id(), now.humidity(), now.wetness().id(),
                            now.storage().name().toLowerCase(), fx.heat(), fx.cold(), fx.water(), fx.skyGlass(),
                            fx.cover(), fx.insulation())), false);
                    com.cybersicilian.exile.rules.CleanRoom.Verdict clean = com.cybersicilian.exile.rules.CleanRoom.judge(
                            summary, com.cybersicilian.exile_core.world.CleanRooms.INSTANCE.spec());
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Clean room: %s (filters %d of %d, clean surfaces %.0f%%)",
                            clean.failed().map(t -> "fails " + t.id()).orElse("clean"), clean.filters(),
                            clean.filtersNeeded(), clean.share() * 100)), false);
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Home x%.2f, total XP multiplier x%.2f", data.homeMultiplier(), data.multiplier())), false);
                    return 1;
                }))
                .then(com.cybersicilian.exile_core.compat.portals.PortalHop.command()));
    }
}
