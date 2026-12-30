package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.agility.Agility;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;

/**
 * The pack's one dodge (Ian, 2026-12-01: "I also want a single dodge"; #1474). Monster Expansion's roll is the dodge.
 * Exile Core's Adrenaline keeps its meter but has no dash of its own: a full meter is spent on the next roll, which
 * then goes further and is invulnerable for {@link Adrenaline#BURST_TICKS}. Dodging widens every roll's invulnerable
 * window ({@code dodging.dodge_window}) and cheapens it ({@code dodging.stamina_dodge}), and a hit the roll evades
 * trains Dodging.
 *
 * <p>Agility gates the roll and Core's stamina pays for it (#325, folded into #1474): {@link #gate} refuses a roll before
 * anything else sees it (so a refused roll spends no burst and costs nothing) when Agility is below
 * {@code rollLevel} in {@code exile_core-agility.toml}, a leg is too hurt, or the stamina bar is empty. {@link #pay},
 * after every other listener, charges {@link Stamina#ROLL_COST} scaled by what they left of the roll's cost
 * ({@code stamina_dodge}, Roll With It) instead of Monster Expansion's food exhaustion.
 */
public final class OneDodge {
    /** A burst roll travels this much further than a plain one. */
    static final double BURST_SPEED = 1.6;

    private OneDodge() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, OneDodge::gate);
        NeoForge.EVENT_BUS.addListener(OneDodge::start);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, OneDodge::pay);
        NeoForge.EVENT_BUS.addListener((PlayerRollEvent.Attempt e) -> {
            if(com.cybersicilian.exile_core.skills.superskill.MomentPerks.unguardable(e.source)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(OneDodge::evaded);
    }

    static void start(PlayerRollEvent.Start e) {
        var player = e.getEntity();
        double window = ExileSkills.bonus(player, "dodging.dodge_window");
        double cheaper = ExileSkills.bonus(player, "dodging.stamina_dodge");
        e.setIframeTicks((int) Math.round(e.iframeTicks() * (1.0 + window)));
        e.setExhaustion((float) (e.exhaustion() * (1.0 - cheaper)));
        if (Adrenaline.spendBurst(player)) {
            e.setSpeed(e.speed() * BURST_SPEED);
            e.setIframeTicks(Math.max(e.iframeTicks(), Adrenaline.BURST_TICKS));
        }
    }

    /** Agility's gate and an empty bar: refuse the roll before it bursts or costs anything. */
    static void gate(PlayerRollEvent.Start e) {
        ServerPlayer p = e.getEntity();
        Verdict v = Agility.allowed(p, Move.ROLL);
        if (v != Verdict.ALLOWED) {
            e.setCanceled(true);
            com.cybersicilian.exile_core.cue.Cue.no(p, com.cybersicilian.exile_core.cue.Why.UNSKILLED);   // legs too hurt, or Agility below the roll's level
        } else if (Stamina.get(p) <= 0.0F && !DodgePerks.freeRoll(p)) {
            e.setCanceled(true);
            Stamina.spend(p, Stamina.ROLL_COST);   // empty: changes nothing, shudders the bar
        }
    }

    /** The roll's price in stamina, after every discount; it no longer costs food. */
    static void pay(PlayerRollEvent.Start e) {
        float share = DodgePerks.spendFreeRoll(e.getEntity()) ? 0 : e.costShare();
        e.setExhaustion(0.0F);
        if (share > 0.0F) Stamina.spend(e.getEntity(), Stamina.ROLL_COST * share);
    }

    static void evaded(PlayerRollEvent.Evaded e) {
        if (e.source().is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return;
        ResourceLocation subject = e.source().typeHolder().unwrapKey().map(k -> k.location()).orElse(null);
        if (e.source().getEntity() instanceof net.minecraft.world.entity.LivingEntity)
            com.cybersicilian.exile_core.skills.superskill.MomentPerks.defended(e.getEntity());
        NicheActs.dodged(e.getEntity(), subject);
    }
}
