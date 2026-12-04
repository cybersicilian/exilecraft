package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * {@code /exile trial ...} (operators). Bare, it opens the trial screen, where everything below is a click; the words
 * stay for scripts and for a client without the screen. Each line runs through {@link TrialActions}.
 * <pre>
 * /exile trial                         the trial screen
 * /exile trial status                  the switches and the fights being recorded, in chat
 * /exile trial on | off                immortal and recording together
 * /exile trial immortal|record &lt;bool&gt;
 * /exile trial heal                    whole again, as after an averted death
 * /exile trial watch &lt;entity&gt;          record a fight with anything
 * /exile trial stop                    end and write the fights you are in
 * /exile trial skill &lt;skill|all&gt; &lt;level&gt;
 * /exile trial perk &lt;id&gt;  |  perks &lt;skill|all&gt;   one perk, or all a skill's perks up to its level
 * /exile trial attribute &lt;attribute&gt; &lt;points&gt;
 * /exile trial loadout [save|load &lt;name&gt;]
 * /exile trial restore                 the character as it was before the trial
 * </pre>
 */
final class TrialCommands {
    private TrialCommands() {}

    private static final SuggestionProvider<CommandSourceStack> SKILLS = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(Stream.of("all"), Arrays.stream(Skill.values()).map(Skill::id)), b);
    private static final SuggestionProvider<CommandSourceStack> PERKS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Skill.values()).flatMap(s -> SkillTable.constellation(s).stream())
                    .flatMap(con -> con.nodes().stream()).filter(n -> !n.isRoot()).map(Perks.Node::id), b);
    private static final SuggestionProvider<CommandSourceStack> ATTRIBUTES = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Attribute.values()).map(Attribute::id), b);
    private static final SuggestionProvider<CommandSourceStack> LOADOUTS = (c, b) ->
            SharedSuggestionProvider.suggest(Loadouts.names(c.getSource().getServer()), b);

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("trial").requires(s -> s.hasPermission(2))
                .executes(c -> TrialNet.open(me(c)) ? 1 : status(c))
                .then(Commands.literal("status").executes(TrialCommands::status))
                .then(Commands.literal("on").executes(c -> both(c, true)))
                .then(Commands.literal("off").executes(c -> both(c, false)))
                .then(Commands.literal("immortal").then(Commands.argument("on", BoolArgumentType.bool())
                        .executes(c -> say(c, TrialActions.immortal(me(c), BoolArgumentType.getBool(c, "on"))))))
                .then(Commands.literal("record").then(Commands.argument("on", BoolArgumentType.bool())
                        .executes(c -> say(c, TrialActions.record(me(c), BoolArgumentType.getBool(c, "on"))))))
                .then(Commands.literal("heal").executes(c -> say(c, TrialActions.heal(me(c)))))
                .then(Commands.literal("watch").then(Commands.argument("boss", EntityArgument.entity()).executes(TrialCommands::watch)))
                .then(Commands.literal("stop").executes(c -> say(c, TrialActions.stop(me(c)))))
                .then(Commands.literal("skill").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, TrialActions.MAX_LEVEL)).executes(c -> say(c,
                                TrialActions.skill(me(c), StringArgumentType.getString(c, "skill"), IntegerArgumentType.getInteger(c, "level")))))))
                .then(Commands.literal("perk").then(Commands.argument("id", StringArgumentType.word()).suggests(PERKS)
                        .executes(c -> say(c, TrialActions.perk(me(c), StringArgumentType.getString(c, "id"), true)))))
                .then(Commands.literal("perks").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .executes(c -> say(c, TrialActions.perks(me(c), StringArgumentType.getString(c, "skill"), true)))))
                .then(Commands.literal("attribute").then(Commands.argument("attribute", StringArgumentType.word()).suggests(ATTRIBUTES)
                        .then(Commands.argument("points", IntegerArgumentType.integer(0, TrialActions.MAX_POINTS)).executes(c -> say(c,
                                TrialActions.attribute(me(c), StringArgumentType.getString(c, "attribute"), IntegerArgumentType.getInteger(c, "points")))))))
                .then(Commands.literal("loadout").executes(TrialCommands::loadouts)
                        .then(Commands.literal("save").then(Commands.argument("name", StringArgumentType.word())
                                .executes(c -> say(c, TrialActions.save(me(c), StringArgumentType.getString(c, "name"))))))
                        .then(Commands.literal("load").then(Commands.argument("name", StringArgumentType.word()).suggests(LOADOUTS)
                                .executes(c -> say(c, TrialActions.load(me(c), StringArgumentType.getString(c, "name")))))))
                .then(Commands.literal("restore").executes(c -> say(c, TrialActions.restore(me(c)))))));
    }

    private static ServerPlayer me(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    private static int say(CommandContext<CommandSourceStack> c, TrialActions.Said said) {
        if (!said.ok()) {
            c.getSource().sendFailure(Component.literal(said.text()));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal(said.text()), false);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        say(c, TrialActions.Said.ok("Trial: immortal " + (Trials.immortal(p) ? "on" : "off") + ", recording "
                + (Trials.recording(p) ? "on" : "off") + ", deaths averted " + Trials.averted(p)
                + (Trials.backedUp(p) ? ", character kept (restore brings it back)" : "")));
        FightLog.status(p).forEach(line -> c.getSource().sendSuccess(() -> line, false));
        return say(c, TrialActions.Said.ok("Files: " + FightReport.dir(c.getSource().getServer())));
    }

    private static int both(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        TrialActions.immortal(p, on);
        TrialActions.record(p, on);
        return status(c);
    }

    private static int watch(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Entity e = EntityArgument.getEntity(c, "boss");
        if (!(e instanceof LivingEntity boss) || e instanceof Player) {
            return say(c, TrialActions.Said.no("Only a living, non-player thing can be watched."));
        }
        return say(c, TrialActions.watch(me(c), boss));
    }

    private static int loadouts(CommandContext<CommandSourceStack> c) {
        List<String> names = Loadouts.names(c.getSource().getServer());
        say(c, TrialActions.Said.ok(names.isEmpty() ? "No loadouts yet." : "Loadouts: " + String.join(", ", names)));
        return say(c, TrialActions.Said.ok("Folder: " + Loadouts.dir(c.getSource().getServer())));
    }
}
