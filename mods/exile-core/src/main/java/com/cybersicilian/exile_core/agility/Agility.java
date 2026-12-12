package com.cybersicilian.exile_core.agility;

import com.cybersicilian.exile.rules.FlatBonus;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityConfig;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.config.RecordConfig;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Exile Core's Agility door for the movement mod (design bible: Body, movement and implants). The private fork of
 * Parkour Movement (or Simple Parkour as the fallback) drops its own points and tree and calls this instead:
 * {@link #allowed} before a move, {@link #maxStamina} and {@link #staminaCost} for its bar, {@link #moved} after a
 * move to train Agility. {@link AgilitySync} tells the client which moves are open (Jump Over Fences' hop, #670).
 * Numbers are in {@code config/exile_core-agility.toml}. The pack's movement mod is ParCool, which reaches Agility
 * through {@code compat/movement}: {@code ParCoolGate} for what opens, {@code ParCoolTraining} for the XP, paid per action
 * from {@code act_xp/parcool.json} rather than through {@link #moved} (#1377), which stays the flat-rate door for a
 * movement mod with no table. {@code /exile agility} shows a player's moves.
 */
public final class Agility {
    static final RecordConfig<AgilityConfig> SETTINGS =
            new RecordConfig<>(AgilityConfig.class, AgilityConfig.DEFAULTS, "exile_core-agility.toml", "agility");

    private Agility() {}

    public static void init(IEventBus modBus, ModContainer container) {
        SETTINGS.register(container, modBus);
        AgilitySync.init(modBus);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
    }

    public static AgilityConfig cfg() { return SETTINGS.get(); }

    /** Whether the player can do a move now: unlocked by Agility level and both legs sound enough. */
    public static Verdict allowed(ServerPlayer player, Move move) {
        return AgilityRules.allowed(move, ExileXp.of(player).level(Skill.AGILITY), ExileBody.penalties(player), cfg());
    }

    /** The stamina bar's size: base, Stamina Vessels and gear ({@code Vitals}), the torso and sickness. */
    public static double maxStamina(ServerPlayer player) {
        return AgilityRules.maxStamina(com.cybersicilian.exile_core.vitals.Vitals.staminaBonus(player), ExileBody.penalties(player), cfg());
    }

    /** What a move whose own cost is {@code base} costs this player: more in armour (unless Articulation), less with Agility's bonus; 0 for sprint air-dashes with Windrunner (#1821, #1819). */
    public static double staminaCost(ServerPlayer player, double base) {
        if (player.isSprinting() && !player.onGround()
                && com.cybersicilian.exile_core.skills.ExileSkills.has(player, com.cybersicilian.exile_core.skills.MovePerks.WINDRUNNER)) {
            return 0.0;
        }
        double discount = FlatBonus.at(SkillTable.at99("agility.stamina_cost"), ExileXp.of(player).level(Skill.AGILITY),
                com.cybersicilian.exile_core.skills.SkillLevels.of(player, Skill.AGILITY));
        int armour = com.cybersicilian.exile_core.skills.ExileSkills.has(player,
                com.cybersicilian.exile_core.skills.SmithingMakePerks.ARTICULATION) ? 0 : player.getArmorValue();
        return AgilityRules.staminaCost(base, armour, discount, cfg());
    }

    /** A move was done: Agility XP. */
    public static void moved(ServerPlayer player, Move move) {
        ExileXp.award(player, Skill.AGILITY, cfg().xpPerMove());
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("agility").executes(Agility::show)));
    }

    private static int show(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        StringBuilder sb = new StringBuilder("Agility ").append(ExileXp.of(p).level(Skill.AGILITY))
                .append(String.format(java.util.Locale.ROOT, ", stamina %.0f: ", maxStamina(p)));
        for (Move m : Move.values()) {
            sb.append(m.id()).append(' ').append(switch (allowed(p, m)) {
                case ALLOWED -> "ok";
                case INJURED -> "hurt leg";
                case LOCKED -> "at " + AgilityRules.unlockLevel(m, cfg());
            }).append("; ");
        }
        c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }
}
