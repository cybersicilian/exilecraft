package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * {@code /legends invasion start|herald <id> <town>} and {@code /legends invasion stop} (ops), for testing: start skips
 * the herald's day, herald announces it for the next night as the roll would.
 */
public final class InvasionCommands {
    private InvasionCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("invasion").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start").then(idThenTown(true)))
                .then(Commands.literal("herald").then(idThenTown(false)))
                .then(Commands.literal("stop").executes(c -> {
                    InvasionData data = InvasionData.get(c.getSource().getServer());
                    data.herald = null;
                    if (data.active != null) data.active.alive.clear(); // the next check ends it as faded
                    data.setDirty();
                    c.getSource().sendSuccess(() -> Component.translatable("commands.exile_legends.invasion.stopped"), true);
                    return 1;
                }))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> idThenTown(boolean now) {
        return Commands.argument("id", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                        InvasionDefinitions.INSTANCE.all().stream().map(InvasionDefinition::id), b))
                .then(Commands.argument("town", StringArgumentType.greedyString()).executes(c -> run(c, now)));
    }

    private static int run(CommandContext<CommandSourceStack> c, boolean now) {
        MinecraftServer server = c.getSource().getServer();
        String id = ResourceLocationArgument.getId(c, "id").toString();
        String name = StringArgumentType.getString(c, "town");
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(id);
        if (def.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("commands.exile_legends.invasion.unknown", id));
            return 0;
        }
        Optional<SettlementData.Town> town = RaidManager.find(SettlementData.get(server), name);
        if (town.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("commands.exile_legends.raid.no_town", name));
            return 0;
        }
        InvasionData data = InvasionData.get(server);
        long day = ChronicleData.day(server);
        if (!now) {
            if (data.busy()) {
                c.getSource().sendFailure(Component.translatable("commands.exile_legends.invasion.busy"));
                return 0;
            }
            InvasionManager.herald(server, data, def.get(), town.get(), day);
            return 1;
        }
        Optional<Component> problem = InvasionManager.begin(server, data, def.get(), town.get(), day,
                server.overworld().getRandom().nextDouble() * Math.PI * 2);
        if (problem.isPresent()) {
            c.getSource().sendFailure(problem.get());
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("commands.exile_legends.invasion.sent",
                def.get().name(), town.get().settlement.name), true);
        return 1;
    }
}
