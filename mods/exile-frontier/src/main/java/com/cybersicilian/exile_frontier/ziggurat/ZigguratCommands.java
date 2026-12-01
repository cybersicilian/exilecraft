package com.cybersicilian.exile_frontier.ziggurat;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator commands: {@code /exile_frontier ziggurat raise} where you stand, and {@code info} on the nearest one. */
public final class ZigguratCommands {
    private ZigguratCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_frontier").requires(s -> s.hasPermission(2))
                .then(Commands.literal("ziggurat")
                        .then(Commands.literal("raise").executes(ZigguratCommands::raise))
                        .then(Commands.literal("info").executes(ZigguratCommands::info))));
    }

    private static int raise(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        BlockPos p = BlockPos.containing(src.getPosition());
        Ziggurat zg = ZigguratSites.raiseAt(src.getServer().overworld(), p.getX(), p.getZ());
        src.sendSuccess(() -> Component.translatable("command.exile_frontier.ziggurat.raise", zg.id, zg.x, zg.z), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        BlockPos p = BlockPos.containing(src.getPosition());
        return ZigguratData.get(src.getServer()).nearest(p.getX(), p.getZ()).map(zg -> {
            src.sendSuccess(() -> Component.translatable("command.exile_frontier.ziggurat.info", zg.id, zg.x, zg.baseY, zg.z,
                    zg.run.state().name().toLowerCase(java.util.Locale.ROOT), zg.run.reached(), zg.run.cleared(),
                    zg.party.size()), false);
            return 1;
        }).orElseGet(() -> {
            src.sendFailure(Component.translatable("command.exile_frontier.ziggurat.none"));
            return 0;
        });
    }
}
