package com.cybersicilian.exile_legends.world;

import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** {@code /legends chronicle [page]} reads the record; {@code /legends note <text>} (ops) adds a test entry. */
public final class LegendsCommand {
    private LegendsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends")
                .then(Commands.literal("chronicle")
                        .executes(c -> show(c.getSource(), 0))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(c -> show(c.getSource(), IntegerArgumentType.getInteger(c, "page") - 1))))
                .then(Commands.literal("note").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("text", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(c -> {
                                    ServerLevel level = c.getSource().getLevel();
                                    ChronicleData.record(level, "note", BlockPos.containing(c.getSource().getPosition()),
                                            Map.of("text", com.mojang.brigadier.arguments.StringArgumentType.getString(c, "text")),
                                            List.of(), false);
                                    c.getSource().sendSuccess(() -> Component.literal("Noted in the Chronicle."), false);
                                    return 1;
                                }))));
    }

    private static int show(CommandSourceStack src, int page) {
        Chronicle chronicle = ChronicleData.get(src.getServer()).chronicle;
        List<Chronicle.Entry> entries = chronicle.page(e -> true, page, 10);
        if (entries.isEmpty()) {
            src.sendSuccess(() -> Component.literal("The Chronicle has nothing more to tell."), false);
            return 0;
        }
        for (Chronicle.Entry e : entries) {
            String line = ChronicleTemplates.INSTANCE.render(e);
            src.sendSuccess(() -> Component.literal(line), false);
        }
        return entries.size();
    }
}
