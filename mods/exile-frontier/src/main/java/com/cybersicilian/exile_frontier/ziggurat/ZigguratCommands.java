package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun.State;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator commands: {@code /exile_frontier ziggurat raise} where you stand; on the nearest one, {@code info},
 * {@code visit <floor>} (stand in that floor's room, beside its Egress Stone) and {@code clear} (the floor in play is
 * cleared as if its monsters, wards and trials were beaten: for checking a climb without fighting it, #1556).
 * {@code egress <id>} is what a lit Egress Stone's window runs as a party member who crosses it (#1577).
 */
public final class ZigguratCommands {
    private ZigguratCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_frontier").requires(s -> s.hasPermission(2))
                .then(Commands.literal("ziggurat")
                        .then(Commands.literal("raise").executes(ZigguratCommands::raise))
                        .then(Commands.literal("info").executes(ZigguratCommands::info))
                        .then(Commands.literal("visit").then(Commands.argument("floor", IntegerArgumentType.integer(1, ZigguratPlan.FLOORS))
                                .executes(ZigguratCommands::visit)))
                        .then(Commands.literal("clear").executes(ZigguratCommands::clear))
                        // run as a player who crossed a lit Egress Stone's window (ZigguratEgressWindow)
                        .then(Commands.literal("egress").then(Commands.argument("id", IntegerArgumentType.integer(0))
                                .executes(ZigguratCommands::egress)))));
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
        ServerLevel level = src.getServer().overworld();
        return ZigguratData.get(src.getServer()).nearest(p.getX(), p.getZ()).map(zg -> {
            int floor = zg.run.reached();
            int monsters = zg.built && floor > 0 ? ZigguratMonsters.alive(level, zg, floor) : 0;
            long wards = zg.wards.stream().filter(w -> ZigguratWards.standing(level, w)).count();
            src.sendSuccess(() -> Component.translatable("command.exile_frontier.ziggurat.info", zg.id, zg.x, zg.baseY, zg.z,
                    zg.built ? zg.run.state().name().toLowerCase(java.util.Locale.ROOT) : "rising", floor, zg.run.cleared(),
                    zg.party.size(), monsters, wards), false);
            return 1;
        }).orElseGet(() -> {
            src.sendFailure(Component.translatable("command.exile_frontier.ziggurat.none"));
            return 0;
        });
    }

    private static Optional<Ziggurat> nearest(CommandSourceStack src) {
        BlockPos p = BlockPos.containing(src.getPosition());
        Optional<Ziggurat> zg = ZigguratData.get(src.getServer()).nearest(p.getX(), p.getZ()).filter(z -> z.built);
        if (zg.isEmpty()) {
            src.sendFailure(Component.translatable("command.exile_frontier.ziggurat.none"));
        }
        return zg;
    }

    private static int visit(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        int floor = IntegerArgumentType.getInteger(ctx, "floor");
        Entity who = src.getEntity();
        return nearest(src).map(zg -> {
            BlockPos to = zg.standOn(floor);
            if (who != null) {
                who.teleportTo(src.getServer().overworld(), to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(),
                        180.0F, 0.0F);
            }
            src.sendSuccess(() -> Component.translatable("command.exile_frontier.ziggurat.visit", floor, to.getX(), to.getY(), to.getZ()), false);
            return 1;
        }).orElse(0);
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        return nearest(src).map(zg -> {
            int floor = zg.run.reached();
            if (zg.run.state() != State.RUNNING || zg.run.cleared() >= floor) {
                src.sendFailure(Component.translatable("command.exile_frontier.ziggurat.not_in_play"));
                return 0;
            }
            for (Mob m : level.getEntitiesOfClass(Mob.class, ZigguratMonsters.bounds(zg), m -> ZigguratMonsters.belongs(m, zg, floor))) {
                m.discard();
            }
            for (Ziggurat.WardSpot w : List.copyOf(zg.wards)) {
                if (ZigguratWards.standing(level, w)) {
                    level.removeBlock(w.pos(), false);
                }
            }
            ZigguratRuns.clear(level, zg, floor);
            ZigguratData.get(src.getServer()).changed();
            src.sendSuccess(() -> Component.translatable("command.exile_frontier.ziggurat.cleared", floor), true);
            return 1;
        }).orElse(0);
    }

    /** A party member crossed ziggurat {@code id}'s Egress window: they leave, and take the party with them. */
    private static int egress(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            return 0;
        }
        ZigguratRuns.egressThrough(ctx.getSource().getServer().overworld(), player, IntegerArgumentType.getInteger(ctx, "id"));
        return 1;
    }
}
