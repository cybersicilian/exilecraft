package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code /exile trial ...} (operators): the switches, the character's skills, perks and attribute picks, loadouts, and
 * the fight log. Every change to the character keeps its own state first, so {@code /exile trial restore} puts it back.
 * <pre>
 * /exile trial                         status
 * /exile trial on | off                immortal and recording together
 * /exile trial immortal|record &lt;bool&gt;
 * /exile trial heal                    whole again, as after an averted death
 * /exile trial watch &lt;entity&gt;          record a fight with anything
 * /exile trial stop                    end and write the fights you are in
 * /exile trial skill &lt;skill|all&gt; &lt;level&gt;
 * /exile trial perk &lt;id&gt;  |  perks &lt;skill&gt;   one perk, or all a skill's perks up to its level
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
                .executes(TrialCommands::status)
                .then(Commands.literal("on").executes(c -> both(c, true)))
                .then(Commands.literal("off").executes(c -> both(c, false)))
                .then(Commands.literal("immortal").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    Trials.setImmortal(me(c), BoolArgumentType.getBool(c, "on"));
                    return status(c);
                })))
                .then(Commands.literal("record").then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                    record(c, BoolArgumentType.getBool(c, "on"));
                    return status(c);
                })))
                .then(Commands.literal("heal").executes(c -> {
                    Trials.revive(me(c));
                    return ok(c, "Whole again.");
                }))
                .then(Commands.literal("watch").then(Commands.argument("boss", EntityArgument.entity()).executes(TrialCommands::watch)))
                .then(Commands.literal("stop").executes(c -> stopped(c, FightLog.stop(me(c), "stopped"))))
                .then(Commands.literal("skill").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 99)).executes(TrialCommands::skill))))
                .then(Commands.literal("perk").then(Commands.argument("id", StringArgumentType.word()).suggests(PERKS)
                        .executes(TrialCommands::perk)))
                .then(Commands.literal("perks").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .executes(TrialCommands::perks)))
                .then(Commands.literal("attribute").then(Commands.argument("attribute", StringArgumentType.word()).suggests(ATTRIBUTES)
                        .then(Commands.argument("points", IntegerArgumentType.integer(0, 99)).executes(TrialCommands::attribute))))
                .then(Commands.literal("loadout").executes(TrialCommands::loadouts)
                        .then(Commands.literal("save").then(Commands.argument("name", StringArgumentType.word()).executes(TrialCommands::save)))
                        .then(Commands.literal("load").then(Commands.argument("name", StringArgumentType.word()).suggests(LOADOUTS)
                                .executes(TrialCommands::load))))
                .then(Commands.literal("restore").executes(TrialCommands::restore))));
    }

    private static ServerPlayer me(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    private static int ok(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static int status(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        ok(c, "Trial: immortal " + (Trials.immortal(p) ? "on" : "off") + ", recording " + (Trials.recording(p) ? "on" : "off")
                + ", deaths averted " + Trials.averted(p) + (Trials.backedUp(p) ? ", character kept (restore brings it back)" : ""));
        FightLog.status(p).forEach(line -> c.getSource().sendSuccess(() -> line, false));
        ok(c, "Files: " + FightReport.dir(c.getSource().getServer()));
        return 1;
    }

    private static int both(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        Trials.setImmortal(p, on);
        record(c, on);
        return status(c);
    }

    private static void record(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        Trials.setRecording(p, on);
        if (!on) stopped(c, FightLog.stop(p, "stopped"));
    }

    private static int watch(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        Entity e = EntityArgument.getEntity(c, "boss");
        if (!(e instanceof LivingEntity boss) || e instanceof net.minecraft.world.entity.player.Player) {
            return fail(c, "Only a living, non-player thing can be watched.");
        }
        Trials.setRecording(p, true);
        FightLog.watch(p, boss);
        return ok(c, "Recording the fight with " + boss.getName().getString() + ".");
    }

    private static int stopped(CommandContext<CommandSourceStack> c, List<Path> files) {
        if (files.isEmpty()) return ok(c, "No fight was being recorded.");
        files.forEach(f -> ok(c, "Wrote " + f));
        return files.size();
    }

    private static int skill(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        String id = StringArgumentType.getString(c, "skill");
        int level = IntegerArgumentType.getInteger(c, "level");
        List<Skill> skills = id.equals("all") ? Arrays.asList(Skill.values()) : Skill.byId(id).map(List::of).orElse(List.of());
        if (skills.isEmpty()) return fail(c, "No skill " + id + ".");
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> skills.forEach(s -> Loadouts.setLevel(prog, s, level)));
        return ok(c, (skills.size() == 1 ? id : "Every skill") + " is level " + level + ".");
    }

    private static int perk(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        String id = StringArgumentType.getString(c, "id");
        if (SkillTable.node(id).isEmpty()) return fail(c, "No perk " + id + ".");
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> Loadouts.child(prog, "perks").putInt(id, 1));
        return ok(c, "Took " + id + ".");
    }

    private static int perks(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        String id = StringArgumentType.getString(c, "skill");
        List<Skill> skills = id.equals("all") ? Arrays.asList(Skill.values()) : Skill.byId(id).map(List::of).orElse(List.of());
        if (skills.isEmpty()) return fail(c, "No skill " + id + ".");
        List<String> taken = new ArrayList<>();
        for (Skill s : skills) {
            int level = ExileXp.of(p).progress().level(s);
            SkillTable.constellation(s).ifPresent(con -> con.nodes().stream()
                    .filter(n -> !n.isRoot() && n.level() <= level).forEach(n -> taken.add(n.id())));
        }
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> taken.forEach(n -> Loadouts.child(prog, "perks").putInt(n, 1)));
        return ok(c, "Took " + taken.size() + " perks up to each skill's level.");
    }

    private static int attribute(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        String id = StringArgumentType.getString(c, "attribute");
        int points = IntegerArgumentType.getInteger(c, "points");
        Attribute a = Attribute.byId(id).orElse(null);
        if (a == null) return fail(c, "No attribute " + id + ".");
        Loadouts.backupOnce(p);
        Loadouts.editProgress(p, prog -> Loadouts.child(prog, "attributes").putInt(a.id(), points));
        return ok(c, a.id() + " has " + points + " points.");
    }

    private static int loadouts(CommandContext<CommandSourceStack> c) {
        List<String> names = Loadouts.names(c.getSource().getServer());
        ok(c, names.isEmpty() ? "No loadouts yet." : "Loadouts: " + String.join(", ", names));
        return ok(c, "Folder: " + Loadouts.dir(c.getSource().getServer()));
    }

    private static int save(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = Loadouts.clean(StringArgumentType.getString(c, "name"));
        try {
            Loadouts.save(me(c), name, null);
        } catch (IOException e) {
            return fail(c, "Could not save " + name + ": " + e.getMessage());
        }
        return ok(c, "Saved loadout " + name + ".");
    }

    private static int load(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        String name = Loadouts.clean(StringArgumentType.getString(c, "name"));
        List<String> missed;
        Loadouts.backupOnce(p);
        try {
            missed = Loadouts.load(p, name);
        } catch (IOException | RuntimeException e) {
            return fail(c, "Could not load " + name + ": " + e.getMessage());
        }
        ok(c, "Loaded " + name + ".");
        if (!missed.isEmpty()) {
            c.getSource().sendSuccess(() -> Component.literal("Left out: " + String.join(", ", missed))
                    .withStyle(ChatFormatting.YELLOW), false);
        }
        return 1;
    }

    private static int restore(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        try {
            if (!Loadouts.restore(me(c))) return fail(c, "Nothing to restore: no trial has changed this character.");
        } catch (IOException e) {
            return fail(c, "Could not restore: " + e.getMessage());
        }
        return ok(c, "Your character is as it was before the trial.");
    }
}
