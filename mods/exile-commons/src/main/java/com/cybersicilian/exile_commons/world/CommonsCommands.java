package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_core.character.Characters;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /commons: inspect the town and economy, with operator commands for founding and stepping towns.
 */
public final class CommonsCommands {
    private CommonsCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CountingHouse.register(event);
        event.getDispatcher().register(Commands.literal("commons")
                .then(Commands.literal("info").executes(CommonsCommands::info))
                .then(Commands.literal("economy").executes(CommonsCommands::economy)
                        .then(Commands.literal("level").requires(s -> s.hasPermission(2))
                                .then(Commands.argument("level", DoubleArgumentType.doubleArg(0.01, 100)).executes(c -> {
                                    double v = DoubleArgumentType.getDouble(c, "level");
                                    SettlementData data = SettlementData.get(c.getSource().getServer());
                                    data.economy().setLevel(v);
                                    com.cybersicilian.exile_commons.economy.Market.setPriceLevel(v);
                                    data.setDirty();
                                    return economy(c);
                                }))))
                .then(Commands.literal("found").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(CommonsCommands::found)))
                .then(Commands.literal("shops").executes(CommonsCommands::shops))
                .then(Commands.literal("appraise").requires(s -> s.hasPermission(2)).executes(CommonsCommands::appraise))
                .then(Commands.literal("step").requires(s -> s.hasPermission(2)).executes(CommonsCommands::step)));
    }

    /** The server's money: price level, where it is heading, and the census behind it. */
    private static int economy(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        SettlementData data = SettlementData.get(src.getServer());
        var params = com.cybersicilian.exile_commons.economy.EconomyData.inflation();
        var e = data.economy();
        long day = src.getServer().overworld().getDayTime() / 24000L;
        double[] md = e.moneyAndDemand(params, data.census(DailyTick.goods.all(), params.holdDays()), day);
        double target = com.cybersicilian.exile_commons.economy.PriceLevel.target(params, md[0], md[1]);
        var history = e.history();
        double weekAgo = history.size() > 7 ? history.get(history.size() - 8) : history.isEmpty() ? e.level() : history.get(0);
        String f = "%.2f";
        src.sendSuccess(() -> Component.translatable("command.exile_commons.economy",
                String.format(java.util.Locale.ROOT, f, e.level()), String.format(java.util.Locale.ROOT, f, target),
                String.format(java.util.Locale.ROOT, "%+.1f", (e.level() / weekAgo - 1) * 100),
                Coins.format(Math.round(md[0])), Coins.format(Math.round(md[1]))), false);
        return 1;
    }

    private static Optional<SettlementData.Town> here(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        return SettlementData.get(src.getServer()).townAt(level, BlockPos.containing(src.getPosition()));
    }

    private static int found(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        if (here(ctx).isPresent()) {
            src.sendFailure(Component.translatable("command.exile_commons.already_town"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        SettlementData.get(src.getServer()).found(src.getLevel(), BlockPos.containing(src.getPosition()), name);
        src.sendSuccess(() -> Component.translatable("command.exile_commons.founded", name), true);
        return 1;
    }

    /** Has the room of your home you stand in assessed as the Realtor would, at no charge. */
    private static int appraise(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = ctx.getSource().getPlayerOrException();
        return com.cybersicilian.exile_core.house.Houses.viewing(player).map(v -> {
            Showing.appraise(player, v);
            return 1;
        }).orElse(0);
    }

    private static int step(CommandContext<CommandSourceStack> ctx) {
        SettlementData data = SettlementData.get(ctx.getSource().getServer());
        DailyTick.runDay(ctx.getSource().getServer(), data, ctx.getSource().getServer().overworld().getDayTime() / 24000L);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.exile_commons.stepped"), true);
        return 1;
    }

    /** The roster of shops of the town the source stands in: each shop, who keeps it, its line, imports and odd lots (#2281). */
    private static int shops(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        Optional<SettlementData.Town> found = here(ctx);
        if (found.isEmpty()) {
            src.sendFailure(Component.translatable("message.exile_commons.no_town_here"));
            return 0;
        }
        java.util.List<Component> lines = TownShops.readout(src.getLevel(), found.get());
        lines.forEach(line -> src.sendSuccess(() -> line, false));
        return lines.size();
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        Optional<SettlementData.Town> found = here(ctx);
        if (found.isEmpty()) {
            src.sendFailure(Component.translatable("message.exile_commons.no_town_here"));
            return 0;
        }
        SettlementData.Town town = found.get();
        Settlement s = town.settlement;
        src.sendSuccess(() -> Component.translatable("command.exile_commons.info.head", s.name,
                s.tier.name().toLowerCase(), s.population(), Math.round(s.averageMood()),
                Coins.format(s.market.treasury()), s.freeBedrooms), false);
        StringBuilder rooms = new StringBuilder();
        s.rooms.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> rooms.append(e.getKey().id()).append(' ').append(e.getValue()).append("  "));
        src.sendSuccess(() -> Component.translatable("command.exile_commons.info.rooms",
                rooms.toString().strip()), false);
        StringBuilder stock = new StringBuilder();
        s.market.stockView().entrySet().stream()
                .filter(e -> e.getValue() >= 1)
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(8)
                .forEach(e -> {
                    long price = DailyTick.goods.get(e.getKey())
                            .map(c -> s.market.price(c, s.target(c))).orElse(0L);
                    stock.append(e.getKey()).append(' ').append(Math.round(e.getValue()))
                            .append(" @ ").append(Coins.format(price)).append("  ");
                });
        src.sendSuccess(() -> Component.literal(stock.toString().strip()), false);
        if (src.getEntity() instanceof net.minecraft.world.entity.player.Player who) {
            var player = Characters.id(who);
            src.sendSuccess(() -> Component.translatable("command.exile_commons.info.you",
                    Coins.format(SettlementData.get(src.getServer()).balance(town, player)),
                    Math.round(s.standing(player))), false);
        }
        return 1;
    }
}
