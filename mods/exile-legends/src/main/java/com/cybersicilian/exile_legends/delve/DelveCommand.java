package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /legends delve} (ops): {@code list} the world's delves, {@code info <site>} one delve's rooms and what they
 * hold, {@code enter <site>} go into it from anywhere, {@code leave} come back out.
 */
final class DelveCommand {
    /** Delves a list shows. */
    private static final int SHOWN = 40;

    private DelveCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("delve").requires(s -> s.hasPermission(2))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("info").then(site().executes(c -> info(c.getSource(), IntegerArgumentType.getInteger(c, "site")))))
                .then(Commands.literal("enter").then(site().executes(c -> enter(c.getSource().getPlayerOrException(),
                        IntegerArgumentType.getInteger(c, "site"), c.getSource()))))
                .then(Commands.literal("leave").executes(c -> leave(c.getSource().getPlayerOrException(), c.getSource())))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> site() {
        return Commands.argument("site", IntegerArgumentType.integer(0)).suggests((c, b) -> SharedSuggestionProvider.suggest(
                DelveData.get(c.getSource().getServer()).delves().stream().map(p -> Integer.toString(p.site())), b));
    }

    private static int list(CommandSourceStack src) {
        DelveData data = DelveData.get(src.getServer());
        if (data.delves().isEmpty()) {
            src.sendFailure(Component.translatable("commands.exile_legends.delve.none"));
            return 0;
        }
        say(src, () -> Component.translatable("commands.exile_legends.delve.count", data.delves().size()));
        data.delves().stream().limit(SHOWN).forEach(p -> say(src, () -> Component.translatable("commands.exile_legends.delve.row",
                p.site(), word(p.delve().shell()), word(p.delve().decay()), p.x(), p.z(), p.delve().rooms().size(),
                Component.translatable(data.built(p.site()) ? "commands.exile_legends.delve.built" : "commands.exile_legends.delve.unbuilt"))));
        if (data.delves().size() > SHOWN) say(src, () -> Component.translatable("commands.exile_legends.delve.more", data.delves().size() - SHOWN));
        return data.delves().size();
    }

    private static int info(CommandSourceStack src, int site) {
        DelveData data = DelveData.get(src.getServer());
        Optional<DelvePlanned> found = data.delve(site);
        if (found.isEmpty()) {
            src.sendFailure(Component.translatable("commands.exile_legends.delve.unknown", site));
            return 0;
        }
        DelvePlanned p = found.get();
        Delve d = p.delve();
        say(src, () -> Component.translatable("commands.exile_legends.delve.info", site, word(d.shell()), d.style().v(),
                word(d.decay()), d.years(), d.band().low(), d.band().high(), p.x(), p.z(),
                DelvePlots.origin(data.plot(site).getAsInt()).toShortString()));
        for (Delve.Room r : d.rooms()) {
            say(src, () -> Component.translatable("commands.exile_legends.delve.room", r.id(), word(r.kind()), r.depth(),
                    word(r.size()), r.contents().size()));
            for (Content c : r.contents()) {
                if (c instanceof Content.Grave g) {
                    say(src, () -> Component.translatable("commands.exile_legends.delve.grave",
                            p.names().getOrDefault((long) g.dead().v(), "?"), word(g.death())));
                }
                if (c instanceof Content.Telling t) {
                    List<String> lines = t.events().stream().map(p.lines()::get).filter(l -> l != null).toList();
                    lines.forEach(l -> say(src, () -> Component.literal("    " + l)));
                }
            }
        }
        return 1;
    }

    private static int enter(ServerPlayer player, int site, CommandSourceStack src) {
        if (!DelvePlots.enter(player, site)) {
            src.sendFailure(Component.translatable("commands.exile_legends.delve.unknown", site));
            return 0;
        }
        return 1;
    }

    private static int leave(ServerPlayer player, CommandSourceStack src) {
        if (!DelvePlots.inside(player.level())) {
            src.sendFailure(Component.translatable("commands.exile_legends.delve.outside"));
            return 0;
        }
        DelvePlots.leave(player);
        return 1;
    }

    private static void say(CommandSourceStack src, Supplier<Component> line) {
        src.sendSuccess(line, false);
    }

    private static String word(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
