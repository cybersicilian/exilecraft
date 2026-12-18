package com.cybersicilian.exile_frontier.stage;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile flag ...} (operators): reads and sets the world's progression flags ({@code boss/<id>} and the rest
 * {@link FoundryData} keeps), so a test can stand in a world where earlier bosses have fallen. The stage functions
 * ({@code tools/stages}, {@code /function exile_stage:<tab>/<node>}) call it.
 * <pre>
 * /exile flag                   list the flags set
 * /exile flag set &lt;flag&gt;        set one, e.g. boss/tolling_ring
 * /exile flag clear &lt;flag&gt;      forget one
 * </pre>
 * Only the flag changes. What a boss's death also does in the world (the Keeper's seals breaking, a drop, a scene)
 * is not replayed: give the drop, or kill the boss with {@code /exile boss <id> trial}, when a test needs it.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class FlagCommand {
    private FlagCommand() {}

    /** The ladder's boss flags, offered as suggestions; any other word is accepted too. */
    static final String[] KNOWN = {
        "boss/tolling_ring", "boss/ooze_regent", "boss/splinter_matriarch", "boss/thrummother", "boss/mossback_engine",
        "boss/foundry_keeper", "boss/slag_regent", "boss/gale_orrery", "boss/anu", "boss/warden", "boss/dread_lich", "boss/lich_lord",
        "boss/dread_queen", "boss/sapper_leviathan", "boss/crane_foreman", "boss/iron_harrier", "boss/selenarch",
        "boss/gleam_consort", "boss/vohr_ym_terat", "boss/escapement", "boss/crucible_wyrm", "boss/arc_tyrant",
        "boss/prism_choir", "boss/hollow_star", "boss/archon", "boss/concord_engine", "boss/hundredcar"
    };

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("exile").then(Commands.literal("flag").requires(s -> s.hasPermission(2))
                .executes(FlagCommand::list)
                .then(Commands.literal("set").then(Commands.argument("flag", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(KNOWN, b))
                        .executes(c -> change(c, true))))
                .then(Commands.literal("clear").then(Commands.argument("flag", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(data(c).flags(), b))
                        .executes(c -> change(c, false))))));
    }

    private static FoundryData data(CommandContext<CommandSourceStack> c) {
        return FoundryData.get(c.getSource().getServer());
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        var flags = data(c).flags();
        String text = flags.isEmpty() ? "No flags are set." : "Flags: " + String.join(", ", flags);
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return flags.size();
    }

    private static int change(CommandContext<CommandSourceStack> c, boolean set) {
        String flag = StringArgumentType.getString(c, "flag").trim();
        FoundryData data = data(c);
        boolean changed;
        if (set) {
            changed = !data.hasFlag(flag);
            data.setFlag(flag);
        } else {
            changed = data.clearFlag(flag);
        }
        String text = (changed ? (set ? "Set " : "Cleared ") : (set ? "Already set: " : "Not set: ")) + flag;
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return changed ? 1 : 0;
    }
}
