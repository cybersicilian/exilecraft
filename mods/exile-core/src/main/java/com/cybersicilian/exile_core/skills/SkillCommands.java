package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.BackgroundPick;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Typing is one of the pack's allowed interfaces, so everything the Ledger does can be typed too, and shows no more
 * than the Ledger does: {@code /exile skill <skill>} (a skill you have found: its level, bonuses and perks taken),
 * {@code /exile draft} (the level-up offer on the table) and {@code /exile draft keep <card>},
 * {@code /exile background [id]}, {@code /exile legendary <skill>} and {@code /exile flaw}.
 */
public final class SkillCommands {
    private SkillCommands() {}

    static final SuggestionProvider<CommandSourceStack> SKILLS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Skill.values()).map(Skill::id), b);
    static final SuggestionProvider<CommandSourceStack> BACKGROUNDS = (c, b) ->
            SharedSuggestionProvider.suggest(SkillTable.backgrounds().keySet(), b);
    static final SuggestionProvider<CommandSourceStack> OFFER = (c, b) -> {
        ServerPlayer p = c.getSource().getPlayer();
        return p == null ? b.buildFuture() : SharedSuggestionProvider.suggest(SkillDraft.dealIfNeeded(p), b);
    };

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile")
                .then(Commands.literal("skill").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .executes(SkillCommands::showSkill)))
                .then(Commands.literal("draft").executes(SkillCommands::showDraft)
                        .then(Commands.literal("keep")
                                .then(Commands.argument("card", StringArgumentType.string()).suggests(OFFER)
                                        .executes(SkillCommands::keep))))
                .then(Commands.literal("background").executes(SkillCommands::listBackgrounds)
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(BACKGROUNDS)
                                .executes(SkillCommands::chooseBackground)))
                .then(Commands.literal("legendary").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILLS)
                        .executes(SkillCommands::legendary)))
                .then(Commands.literal("flaw").executes(SkillCommands::buyOffFlaw)));
    }

    private static void say(CommandContext<CommandSourceStack> c, String key, Object... args) {
        c.getSource().sendSuccess(() -> Component.translatable(key, args), false);
    }

    private static Skill skill(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "skill");
        return Skill.byId(id).orElseThrow(() -> new SimpleCommandExceptionType(Component.translatable("exile_core.cmd.no_skill", id)).create());
    }

    static int showSkill(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Skill s = skill(c);
        Progress pr = ExileXp.of(p).progress();
        if (!pr.discovered(s)) {
            say(c, "exile_core.cmd.skill_unknown");
            return 0;
        }
        say(c, "exile_core.cmd.skill_header", SkillTable.name(s.id()), pr.level(s), pr.xp(s),
                pr.ringCap(s), pr.legendary(s));
        SkillTable.def(s).ifPresent(def -> {
            c.getSource().sendSuccess(() -> SkillTable.blurb(s.id(), def.trainedBy()), false);
            def.forEachActiveBonus((stat, at99) -> say(c, "exile_core.cmd.bonus",
                    String.format(Locale.ROOT, "%+.1f%s", ExileSkills.bonus(p, stat) * (at99 >= 2 ? 1 : 100), at99 >= 2 ? "" : "%"),
                    def.bonusText().get(stat)));
            for (Perks.Node n : def.constellation().nodes()) {
                if (pr.has(n.id())) say(c, "exile_core.cmd.node", "*", n.id(), n.name(), n.level(), n.text());
            }
        });
        return 1;
    }

    static int showDraft(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        List<String> offer = SkillDraft.dealIfNeeded(p);
        say(c, "exile_core.cmd.draft_header", ExileXp.of(p).progress().draftsPending());
        for (String key : offer) {
            SkillDraft.describe(key).ifPresent(shown -> {
                Draft.Card card = shown.card();
                Component name = card.kind() == Draft.Kind.ATTRIBUTE
                        ? Component.translatable("exile_core.attribute." + card.id()) : Component.literal(shown.name());
                Component text = card.kind() == Draft.Kind.ATTRIBUTE
                        ? Component.translatable("exile_core.ledger.attribute." + card.id()) : Component.literal(shown.text());
                say(c, "exile_core.cmd.draft_card", key, name, text);
            });
        }
        return offer.isEmpty() ? 0 : 1;
    }

    static int keep(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Draft.ChooseResult r = SkillDraft.choose(p, List.of(StringArgumentType.getString(c, "card")));
        say(c, "exile_core.draft." + r.name().toLowerCase(Locale.ROOT));
        return r == Draft.ChooseResult.OK ? 1 : 0;
    }

    static int listBackgrounds(CommandContext<CommandSourceStack> c) {
        ServerPlayer viewer = c.getSource().getPlayer();
        String species = viewer == null ? "" : viewer.getData(Characters.DATA).species();
        for (Background b : SkillTable.backgrounds().values()) {
            say(c, "exile_core.cmd.background", b.id(), b.name(), CharacterNet.headStart(b), b.kitText(), CharacterTable.flawText(b, species));
        }
        return 1;
    }

    static int chooseBackground(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Background b = SkillTable.backgrounds().get(StringArgumentType.getString(c, "id"));
        if (b == null || !BackgroundPick.take(p, b)) {
            say(c, "exile_core.cmd.background_taken");
            return 0;
        }
        say(c, "exile_core.cmd.background_chosen", b.name());
        return 1;
    }

    static int legendary(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Skill s = skill(c);
        boolean ok = Overachiever.makeLegendary(p, s);
        say(c, ok ? "exile_core.cmd.legendary" : "exile_core.cmd.not_legendary", SkillTable.name(s.id()));
        return ok ? 1 : 0;
    }

    static int buyOffFlaw(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean ok = ExileXp.of(p).progress().buyOffFlaw();
        say(c, ok ? "exile_core.cmd.flaw_off" : "exile_core.cmd.flaw_kept");
        return ok ? 1 : 0;
    }
}
