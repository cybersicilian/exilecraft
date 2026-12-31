package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Kind;
import com.cybersicilian.exile.rules.spellcraft.Concentration.Sustained;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.SpellTags;
import com.cybersicilian.exile_core.spellcraft.SchoolSkills;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_core.spellcraft.GlyphSchools;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.event.MaxManaCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.event.SpellModifierEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.common.capability.ManaCap;
import com.hollingsworth.arsnouveau.common.entity.EntityLingeringSpell;
import com.hollingsworth.arsnouveau.common.entity.EntityWallSpell;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Ars Nouveau in Spellcraft (docs/progression/spellcraft.md; #528 "one book, one scaling", the Ars part of #383).
 * <ul>
 *   <li><b>One bar.</b> Ars' own pool becomes a mirror of the {@link SpellBody}'s bar: at a player cast and each tick what Ars spent since
 *   the last mirror comes off the bar, then Ars' pool is set to the bar. Ars' own regeneration is off and its maximum is
 *   the bar's, so a sentence can cost only what the bar holds.</li>
 *   <li><b>One scaling.</b> Ars spell damage is multiplied by the caster's power in the spell's school (Iron's school
 *   spell power), from the one glyph-school table, then mana sickness and the target's stains.</li>
 *   <li><b>Dual-cast.</b> A spell book cast whose words are all one school, with a focus of it in the off hand, gets a
 *   free Empowered (Amplify) on each word for twice the Resonance.</li>
 *   <li><b>Concentration.</b> A Linger or Wall is the caster's sustained spell; starting one ends the last.</li>
 *   <li>Each cast banks a mark in each school its words belong to.</li>
 * </ul>
 * Loaded only when Ars is ({@code Spellcraft.init}); the bar parts do nothing without a body (no Iron's).
 */
public final class ArsSpellcraft {
    private ArsSpellcraft() {}

    /** What Ars' pool was set to at the last mirror, per player. */
    private static final Map<UUID, Double> MIRROR = new ConcurrentHashMap<>();

    static final String SUMMON_TIME="exile_core:summon_time", EXTRA_ZONE="exile_core:extra_zone",
            FROM_DECK="exile_core:from_deck";

    public static void init() {
        NeoForge.EVENT_BUS.addListener((com.hollingsworth.arsnouveau.api.event.SummonEvent e) -> {
            if (e.world.isClientSide || !(e.shooter instanceof ServerPlayer) || e.context==null || e.summon==null) return;
            float factor=e.context.tag.getFloat(SUMMON_TIME);
            int life=e.summon.getTicksLeft();
            if (life>0 && factor>1 && factor<=1.75f) e.summon.setTicksLeft(Math.round(life*factor));
        });
        GlyphContact.init();
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p) mirror(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> MIRROR.remove(e.getEntity().getUUID()));
        ArsPractice.init();
        NeoForge.EVENT_BUS.addListener(ArsSpellcraft::maxMana);
        NeoForge.EVENT_BUS.addListener(ArsSpellcraft::regen);
        NeoForge.EVENT_BUS.addListener(ArsSpellcraft::onDamage);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, ArsSpellcraft::onCast);
        NeoForge.EVENT_BUS.addListener(ArsSpellcraft::amplify);
        NeoForge.EVENT_BUS.addListener((SpellCostCalcEvent.Pre e) -> cost(e));
        NeoForge.EVENT_BUS.addListener((SpellCostCalcEvent.Post e) -> cost(e));
        NeoForge.EVENT_BUS.addListener(ArsSpellcraft::zone);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) -> {
            var zone=e.getEntity();
            if(e.getLevel().isClientSide || !(zone instanceof EntityLingeringSpell || zone instanceof EntityWallSpell)
                    || zone.getRemovalReason()==null || !zone.getRemovalReason().shouldDestroy())return;
            if(((Projectile)zone).getOwner() instanceof ServerPlayer p)
                Concentrating.drop(p,new Sustained(Kind.ZONE,zone.getUUID().toString()));
        });
        ArsCards.init();
        com.cybersicilian.exile_core.spellcraft.deck.Sentries.bank(new ArsSentries());   // a sentry pays in Source (#3398)
        Concentrating.ender(Kind.ZONE, (p, s) -> {
            Entity zone = p.serverLevel().getEntity(UUID.fromString(s.id()));
            if (zone != null) zone.discard();
        });
    }

    private static boolean bodied() { return Spellcraft.body() != SpellBody.NONE; }

    // ------------------------------------------------------------------ one bar

    /** Settles what Ars spent onto the bar, then sets Ars' pool to the bar. */
    public static void mirror(ServerPlayer p) {
        if (!bodied()) return;
        ManaCap cap = CapabilityRegistry.getMana(p);
        if (cap == null) return;
        SpellBody body = Spellcraft.body();
        Double last = MIRROR.get(p.getUUID());
        double now = cap.getCurrentMana();
        if (last != null && now < last) body.addMana(p, (float) (now - last));
        int max = (int) Math.ceil(body.maxMana(p));
        if (cap.getMaxMana() != max) cap.setMaxMana(max);
        double bar = body.mana(p);
        if (cap.getCurrentMana() != bar) cap.setMana(bar);
        MIRROR.put(p.getUUID(), cap.getCurrentMana());
    }

    private static void maxMana(MaxManaCalcEvent e) {
        if (bodied() && e.getEntity() instanceof ServerPlayer p) e.setMax((int) Math.ceil(Spellcraft.body().maxMana(p)));
    }

    private static void regen(ManaRegenCalcEvent e) {
        if (bodied() && e.getEntity() instanceof ServerPlayer) e.setRegen(0);
    }

    // ------------------------------------------------------------------ one scaling, stains, sickness

    /** The schools among a spell's words. */
    public static Set<School> schools(Spell spell) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (AbstractSpellPart part : spell.recipe()) ids.add(part.getRegistryName());
        return GlyphSchools.INSTANCE.of(ids);
    }

    static void onDamage(SpellDamageEvent.Pre e) {
        if (e.context == null) return;
        LivingEntity caster = e.caster;
        float damage = FallenStars.afterSickness(caster, e.damage)
                * DeckRuntime.strength(e.damageSource == null ? null : e.damageSource.getDirectEntity());
        Optional<School> school = caster == null ? Optional.empty()
                : Spellcraft.strongest(caster, schools(e.context.getSpell()));
        if (school.isPresent()) {
            damage *= (float) Spellcraft.body().power(caster, school.get());
            if (e.target instanceof LivingEntity t) damage = Stains.spellHit(t, school.get(), damage, caster);
        }
        e.damage = damage;
    }

    private static void onCast(SpellCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        List<String> parts = new ArrayList<>();
        for (AbstractSpellPart part : e.spell.recipe()) parts.add(part.getRegistryName().toString());
        SchoolSkills.cast(p, new SpellTags.Recipe(parts, schools(e.spell)));
        ArsPractice.begin(p,e);
    }


    // ------------------------------------------------------------------ dual-cast

    /** This resolution's dual-cast terms: a spell book cast with a same-school focus in the off hand. */
    public static Optional<Casting.Dual> dual(SpellContext ctx) {
        LivingEntity caster = ctx.getUnwrappedCaster();
        if (caster == null || ctx.tag.getBoolean(FROM_DECK)
                || !(ctx.getCasterTool().getItem() instanceof SpellBook)) return Optional.empty();
        return Spellcraft.dual(caster, schools(ctx.getSpell()));
    }

    private static void amplify(SpellModifierEvent e) {
        if (e.spellContext != null) dual(e.spellContext).ifPresent(d -> e.builder.addAmplification(d.extraCircle()));
    }

    /**
     * Both the check (Pre, {@code getResolveCost}) and the charge (Post, {@code getExpendedCost}) cost double for a
     * dual-cast, and a deck card fired from a vessel costs its binding's burn of that (#736); a charged staff's added
     * Amplifies cost nothing (#2460).
     */
    private static void cost(SpellCostCalcEvent e) {
        // A charged staff's Amplifies are free (#2460): their share comes off before anything multiplies the rest.
        if (ArsCards.free() > 0) e.currentCost = Math.max(0, e.currentCost - ArsCards.free());
        if (e.context != null) dual(e.context).ifPresent(d -> e.currentCost *= d.costMultiplier());
        float burn = com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.burn();
        if (burn != 1f) e.currentCost = com.cybersicilian.exile.rules.spellcraft.Vessel.burned(burn, e.currentCost);
    }

    // ------------------------------------------------------------------ concentration

    private static void zone(EntityJoinLevelEvent e) {
        Entity en = e.getEntity();
        if (e.getLevel().isClientSide || e.loadedFromDisk()) return;
        if (!(en instanceof EntityLingeringSpell || en instanceof EntityWallSpell)) return;
        if (((Projectile) en).getOwner() instanceof ServerPlayer p) {
            var spell=(com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell)en;
            boolean familiar=spell.resolver()!=null && spell.resolver().spellContext.tag.getBoolean(EXTRA_ZONE);
            Concentrating.begin(p,new Sustained(Kind.ZONE,en.getUUID().toString()),familiar);
        }
    }
}
