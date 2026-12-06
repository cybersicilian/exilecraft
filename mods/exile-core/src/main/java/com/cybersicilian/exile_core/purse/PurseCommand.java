package com.cybersicilian.exile_core.purse;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /exile coins add <amount> [garnet|topaz|sapphire|diamond] [<targets>]} (operators): puts coins straight into
 * purses, for testing and for staff. The amount counts beads of the kind named, garnets when none is; the targets
 * default to yourself. Coins still can't be made in play (README rule, #1359): this is a staff tool, like {@code /give}.
 */
final class PurseCommand {
    /** The most beads one call adds, so a slip can't overflow a purse. */
    static final long MAX_BEADS = 1_000_000L;

    private PurseCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        RequiredArgumentBuilder<CommandSourceStack, Long> amount = Commands.argument("amount", LongArgumentType.longArg(1, MAX_BEADS))
                .executes(ctx -> add(ctx, self(ctx), Purse.Kind.GARNET));
        for (Purse.Kind kind : Purse.Kind.values()) {
            amount.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT))
                    .executes(ctx -> add(ctx, self(ctx), kind))
                    .then(Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> add(ctx, EntityArgument.getPlayers(ctx, "targets"), kind))));
        }
        dispatcher.register(Commands.literal("exile").then(Commands.literal("coins").requires(s -> s.hasPermission(2))
                .then(Commands.literal("add").then(amount))));
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return List.of(ctx.getSource().getPlayerOrException());
    }

    private static int add(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, Purse.Kind kind) {
        long copper = LongArgumentType.getLong(ctx, "amount") * kind.value;
        for (ServerPlayer p : targets) Purse.add(p, copper);
        String added = Purse.format(copper);
        if (targets.size() == 1) {
            ServerPlayer p = targets.iterator().next();
            ctx.getSource().sendSuccess(() -> Component.translatable("exile_core.coins.added", added,
                    p.getDisplayName(), Purse.format(Purse.balance(p))), true);
        } else {
            ctx.getSource().sendSuccess(() -> Component.translatable("exile_core.coins.added_many", added, targets.size()), true);
        }
        return targets.size();
    }
}
