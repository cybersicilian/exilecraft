package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Mastery;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.SchoolTree;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;
import java.util.stream.Collectors;
import static net.minecraft.commands.Commands.literal;

final class SchoolCommands {
    private SchoolCommands() {}

    static void register(RegisterCommandsEvent event) {
        var root = literal("schools").executes(c -> overview(c.getSource().getPlayerOrException()));
        root.then(literal("tags").executes(c -> tags(c.getSource().getPlayerOrException())));
        for (School s : School.values()) {
            var school = literal(s.id()).executes(c -> show(c.getSource().getPlayerOrException(), s));
            SchoolTree tree = SchoolTree.of(s);
            for (var path : java.util.List.of(tree.first(), tree.second())) {
                school.then(literal(path.name().toLowerCase(Locale.ROOT)).executes(c -> {
                    var player = c.getSource().getPlayerOrException();
                    SchoolSkills.choose(player, s, path.equals(tree.second()));
                    return show(player, s);
                }));
            }
            root.then(school);
        }
        event.getDispatcher().register(root);
    }

    private static String name(School s) {
        return Character.toUpperCase(s.id().charAt(0)) + s.id().substring(1);
    }

    private static MutableComponent button(String label, String command) {
        return Component.literal(label).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/schools " + command)));
    }

    private static int overview(ServerPlayer p) {
        var mastery = p.getData(Spellcraft.MASTERY);
        p.sendSystemMessage(Component.literal("Spell Schools   ").append(button("Last Spell", "tags")));
        var choices = SchoolSkills.choices(p);
        for (School school : School.values()) {
            var tree = SchoolTree.of(school);
            var path = choices.contains(school) ? tree.second() : tree.first();
            p.sendSystemMessage(button(name(school), school.id()).append(Component.literal("   "
                    + mastery.marks(school) + " marks · " + mastery.rank(school) + " · " + path.name())
                    .withStyle(style -> style.withUnderlined(false).withColor(ChatFormatting.WHITE))));
        }
        return 1;
    }

    private static int show(ServerPlayer p, School s) {
        var m = p.getData(Spellcraft.MASTERY);
        var tree = SchoolTree.of(s);
        boolean alternate = SchoolSkills.choices(p).contains(s);
        p.sendSystemMessage(Component.literal(name(s) + " · " + m.marks(s) + " marks · " + m.rank(s)));
        p.sendSystemMessage(Component.literal("Apprentice (" + m.threshold(s, Mastery.Rank.APPRENTICE) + ")  " + tree.root().label));
        p.sendSystemMessage(Component.literal("Choose a Path   Adept (" + m.threshold(s, Mastery.Rank.ADEPT)
                + ") → Expert (" + m.threshold(s, Mastery.Rank.EXPERT) + ")"));
        for (var path : java.util.List.of(tree.first(), tree.second())) {
            boolean selected = alternate == path.equals(tree.second());
            p.sendSystemMessage(Component.literal(selected ? "◆ " : "◇ ")
                    .append(button(path.name(), s.id() + " " + path.name().toLowerCase(Locale.ROOT)))
                    .append("  " + path.adept().label + " → " + path.expert().label));
        }
        p.sendSystemMessage(Component.literal("Master (" + m.threshold(s, Mastery.Rank.MASTER) + ")  " + tree.crown().label));
        for (var link : SchoolTree.LINKS) {
            if (link.left() != s && link.right() != s) continue;
            School other = link.left() == s ? link.right() : link.left();
            p.sendSystemMessage(Component.literal(link.name() + " + ").append(button(name(other), other.id()))
                    .append("  " + link.gift().label));
        }
        p.sendSystemMessage(Component.literal("Links need both tags and Adept in both schools. Perks recharge in 12s."));
        return 1;
    }

    private static int tags(ServerPlayer p) {
        var last = SchoolSkills.last(p);
        if (last == null) {
            p.sendSystemMessage(Component.literal("Cast an Ars Nouveau or Iron’s spell first."));
            return 0;
        }
        var current = SchoolArchive.get(p.serverLevel().getServer()).lookup(last.recipe());
        var tags = current.orElse(last.tags());
        var line = Component.literal((current.isPresent() ? "Jev" : "Local") + " · " + tags.function());
        tags.schools().stream().sorted().forEach(s -> line.append("  ").append(button(name(s), s.id())));
        p.sendSystemMessage(line);
        if (!last.judged() && current.isPresent())
            p.sendSystemMessage(Component.literal("Jev’s appraisal applies from the next cast."));
        var mastery = p.getData(Spellcraft.MASTERY);
        for (var link : SchoolTree.LINKS) if (link.matches(mastery, tags.schools()))
            p.sendSystemMessage(Component.literal("◆ " + link.name() + " · " + link.gift().label));
        var gifts = SchoolTree.active(mastery, tags, SchoolSkills.choices(p));
        if (!gifts.isEmpty()) p.sendSystemMessage(Component.literal("Unlocked · " + gifts.stream()
                .map(g -> g.label).collect(Collectors.joining(", "))));
        return 1;
    }
}
