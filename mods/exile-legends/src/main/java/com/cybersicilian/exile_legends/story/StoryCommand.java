package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile_core.character.Characters;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The lines a letter's foot runs (#1660, #1698): {@code /legends road <questline> <ending>} picks a road at an open
 * choice, {@code /legends answer <event> <reply>} answers an event. Both are a player's own and do nothing for
 * anything that is not theirs and open. {@code /legends story} (ops) shows the story ledger, and
 * {@code /legends story pass} runs the season's pass on the ledger as it stands.
 */
final class StoryCommand {
    private StoryCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends")
                .then(Commands.literal("road").then(Commands.argument("pick", StringArgumentType.greedyString())
                        .executes(c -> two(c, "pick", Undertakings::road))))
                .then(Commands.literal("answer").then(Commands.argument("reply", StringArgumentType.greedyString())
                        .executes(c -> two(c, "reply", StoryEvents::answer))))
                .then(Commands.literal("story").requires(s -> s.hasPermission(2))
                        .executes(c -> show(c.getSource()))
                        .then(Commands.literal("pass").executes(c -> {
                            boolean ran = Undertakings.passNow(c.getSource().getServer());
                            if (ran) c.getSource().sendSuccess(() -> Component.literal("The season's story pass is running"), true);
                            else c.getSource().sendFailure(Component.literal("No ledger to read: the history is not here yet"));
                            return ran ? 1 : 0;
                        }))));
    }

    private interface Two {
        boolean run(ServerPlayer player, String first, String second);
    }

    /** A line of two words, the second after the last space (a questline's id has none of its own, nor has a key). */
    private static int two(CommandContext<CommandSourceStack> c, String arg, Two does) {
        ServerPlayer player = c.getSource().getPlayer();
        String line = StringArgumentType.getString(c, arg).trim();
        int cut = line.lastIndexOf(' ');
        if (player == null || cut <= 0) return 0;
        return does.run(player, line.substring(0, cut).trim(), line.substring(cut + 1)) ? 1 : 0;
    }

    private static int show(CommandSourceStack src) {
        StoryData data = StoryData.get(src.getServer());
        src.sendSuccess(() -> Component.literal("Story ledger, season " + data.turn() + ": " + data.open().size()
                + " open, " + data.runs().size() + " taken up"), false);
        for (Questline q : data.open()) {
            String run = data.run(q.id()).map(r -> " [step " + r.step() + ", stage " + r.stage() + r.road().map(k -> ", road " + k)
                    .orElse("") + ", " + r.members().size() + " sharing]").orElse("");
            src.sendSuccess(() -> Component.literal(" " + q.id() + " (" + q.telling().tenor() + ", " + q.telling().mood()
                    + ")" + run), false);
        }
        ServerPlayer p = src.getPlayer();
        if (p != null) {
            StoryData.Sheet s = data.sheet(Characters.id(p));
            src.sendSuccess(() -> Component.literal(" You: " + s.ties().size() + " ties, " + s.titles().size() + " titles, "
                    + s.renown().epithet().map(e -> e.key()).orElse("no epithet") + ", " + s.told().size() + " told"), false);
        }
        return 1;
    }
}
