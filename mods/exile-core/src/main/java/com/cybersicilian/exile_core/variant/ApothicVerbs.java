package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Apotheosis's elites and invaders fight with a verb, not only bigger numbers (Ian, 2026-12-12: "make sure mobs can
 * have the Apotheosis modifiers"; rule 2, verbs not numbers; docs/progression/balance.md § Apotheosis elites). When a
 * mob Apotheosis made an elite ({@value #ELITE}) or an invader ({@value #INVADER}) first joins the level, it takes the
 * {@code apothic} row of the variant table ({@link VariantRules#apothic}) as its variant: its traits rolled from that
 * row, the variant spark as its tell. A mob that is already Dissonant or Starborn keeps its variant and gains one of
 * the row's verbs it lacks. The row's {@code after} flag ({@code resonance/dissonant}, set by Exile Frontier in
 * Dissonant and Hollow worlds) rolls a second verb, so the Resonance mode sharpens elites as it does bosses.
 *
 * <p>Reads Apotheosis's persistent-data keys by name (Apotheosis 8.9.0), so Core needs no Apotheosis jar; without
 * Apotheosis no mob carries them and this does nothing. Runs once per mob ({@value #DONE}). #3373 grows the row's
 * verbs by act.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class ApothicVerbs {
    /** Apotheosis's elite key ({@code Elite.MINIBOSS_KEY}): written at spawn, before the mob joins. */
    static final String ELITE = "apoth.miniboss";
    /** Apotheosis's invader key ({@code Invader.BOSS_KEY}). */
    static final String INVADER = "apoth.boss";
    /** Set once the mob has had its verbs, so a reload does not roll again. */
    public static final String DONE = "exile_core:apothic";
    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    private static final Random RNG = new Random();

    private ApothicVerbs() {
    }

    /** Whether Apotheosis made {@code mob} an elite or an invader. */
    public static boolean isApothic(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        return data.contains(ELITE) || data.contains(INVADER);
    }

    /** Before Apotheosis's own join step (LOWEST), which reads the same keys; the order between the two is free. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        CompoundTag data = mob.getPersistentData();
        if (data.getBoolean(DONE) || !isApothic(mob) || mob.getType().is(BOSSES)) return;
        data.putBoolean(DONE, true);
        VariantRules.INSTANCE.apothic().ifPresent(rule -> grant(mob, rule, level));
    }

    /** Gives {@code mob} the row's verbs now (also the GameTests' way in). */
    public static void grant(Mob mob, VariantRules.Rule rule, ServerLevel level) {
        if (MobTraits.variant(mob).isEmpty()) {
            MobTraits.apply(mob, rule, level);
            return;
        }
        List<Variants.Trait> have = new ArrayList<>(MobTraits.traits(mob));
        int act = MobTraits.actOf(mob);
        List<Variants.Trait> pool = rule.traitsForAct(act).stream().filter(t -> !have.contains(t)).toList();
        have.addAll(Variants.roll(pool, 1, RNG));
        MobTraits.retrait(mob, have);
    }
}
