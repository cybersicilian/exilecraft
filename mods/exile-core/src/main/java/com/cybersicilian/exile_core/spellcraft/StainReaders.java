package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile.rules.spellcraft.Reactions;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The stain reactions that act before a hit lands (docs/progression/spellcraft.md, Stains and liquids), and the world's
 * blood and oil. The table decides both readers through {@link Reactions#carries}, so a reactions file can move them:
 * <ul>
 *   <li>{@link Reactions.Effect#CHEAP_BLOOD}: a blood spell aimed at a Bloody target costs
 *       {@link Reactions#CHEAP_BLOOD_COST} of its Resonance ({@link #bloodCost}).</li>
 *   <li>{@link Reactions.Effect#NO_HOLY_HEAL}: a holy heal on a Cursed target heals nothing ({@link #holyHeal} arms a
 *       veto that the heal itself spends).</li>
 *   <li>Wounds: a melee or projectile hit of {@link #WOUND} or more leaves the target Bloody, unless its type is
 *       {@code #exile_core:bloodless} or the hit's is {@code #exile_core:not_a_wound}.</li>
 *   <li>Oil: standing in a {@code #exile_core:oily} fluid (crude and plant oil) leaves a creature Oiled.</li>
 * </ul>
 */
public final class StainReaders {
    private StainReaders() {}

    /** The smallest hit that draws blood. */
    static final float WOUND = 2f;
    private static final int EVERY = 20;
    public static final TagKey<EntityType<?>> BLOODLESS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bloodless"));
    public static final TagKey<DamageType> NOT_A_WOUND = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "not_a_wound"));
    public static final TagKey<Fluid> OILY = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "oily"));

    /** Targets whose next heal this tick a holy spell may not give: the game tick it was armed. */
    private static final Map<LivingEntity, Long> VETO = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(StainReaders::onHeal);
        NeoForge.EVENT_BUS.addListener(StainReaders::onWound);
        EntityTicks.server(LivingEntity.class, StainReaders::tick);
    }

    /** Whether words of {@code school} on {@code target} would carry {@code fx}. */
    public static boolean carries(LivingEntity target, School school, Reactions.Effect fx) {
        return Reactions.carries(StainReactions.INSTANCE.table(), Stains.on(target), new Reactions.Hit.Words(school), fx);
    }

    /**
     * The multiplier on a {@code school} spell's cost, aimed at what {@code aim} finds (null: nothing). {@code aim} is
     * asked only when some rule could make that school's words cheap, so other casts never look for a target.
     */
    public static float bloodCost(Supplier<LivingEntity> aim, School school) {
        Reactions.Hit words = new Reactions.Hit.Words(school);
        if (StainReactions.INSTANCE.table().stream().noneMatch(r -> r.hit().equals(words)
                && r.effects().contains(Reactions.Effect.CHEAP_BLOOD))) return 1f;
        LivingEntity target = aim.get();
        return target != null && carries(target, school, Reactions.Effect.CHEAP_BLOOD) ? Reactions.CHEAP_BLOOD_COST : 1f;
    }

    /**
     * A spell of {@code school} is about to heal {@code target}: if the table says it may not, the heal that follows
     * this tick is cancelled. Spell adapters call this from their heal event, which fires just before the heal.
     */
    public static void holyHeal(LivingEntity target, School school) {
        if (carries(target, school, Reactions.Effect.NO_HOLY_HEAL)) VETO.put(target, target.level().getGameTime());
    }

    private static void onHeal(LivingHealEvent e) {
        Long armed = VETO.remove(e.getEntity());
        if (armed != null && armed == e.getEntity().level().getGameTime()) e.setCanceled(true);
    }

    private static void onWound(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide || e.getNewDamage() < WOUND || !target.isAlive() || !sharp(e.getSource())) return;
        if (!target.getType().is(BLOODLESS)) Stains.apply(target, Stain.BLOODY);
    }

    /**
     * A blade, claw, fang or arrow: a hit from a creature or a projectile, unless its type is
     * {@code #exile_core:not_a_wound} (fire, blasts, magic and every spell school's damage).
     */
    private static boolean sharp(DamageSource s) {
        if (s.getEntity() == null || s.is(NOT_A_WOUND)) return false;
        return s.getDirectEntity() == s.getEntity() || s.is(DamageTypeTags.IS_PROJECTILE);
    }

    private static void tick(LivingEntity e, ServerLevel level) {
        if ((e.tickCount + e.getId() + EVERY / 2) % EVERY != 0 || !e.isAlive()) return;
        if (e.level().getFluidState(e.blockPosition()).is(OILY)) Stains.apply(e, Stain.OILED);
    }
}
