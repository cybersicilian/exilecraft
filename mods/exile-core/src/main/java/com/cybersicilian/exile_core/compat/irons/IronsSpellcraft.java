package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.SpellTags;
import com.cybersicilian.exile_core.spellcraft.SchoolSkills;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.StainReaders;
import com.cybersicilian.exile_core.spellcraft.Stains;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.events.InscribeSpellEvent;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Iron's Spells in Spellcraft (docs/progression/spellcraft.md): Iron's bar is the one bar and Iron's attributes the
 * school power ({@link Body}); a spellbook cast with a same-school focus in the off hand is a dual-cast (one level
 * up, twice the Resonance); every cast banks a mark in its school; spell hits go through the stains and mana
 * sickness. Loaded only when Iron's is ({@code Spellcraft.init}).
 * <p>Iron's builds its spell config (school, cost, cooldown per spell) only when a datapack sync reaches a player, so
 * until someone joins every spell reads its defaults: evocation, for Firebolt too (#663). Core builds it once the
 * server has started, so schools are right before the first join and on a GameTest server.
 */
public final class IronsSpellcraft {
    private IronsSpellcraft() {}

    /** Act XP rows (exile/act_xp/irons_spellbooks.json): a cast (Channeling, or a summon spell's Summoning), an inscription. */
    static final ResourceLocation CAST = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cast"),
            INSCRIBE = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "inscribe"),
            HEAL_ALLY = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "heal_ally");

    public static void init() {
        Spellcraft.body(new Body());
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onCast);
        // Backlash (#2507): read last, once every cost change has had its say; Iron's charges the cost after this.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (SpellOnCastEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                SpellBody b = Spellcraft.body();
                com.cybersicilian.exile_core.spellcraft.Backlash.cast(p, b.mana(p), b.maxMana(p), e.getManaCost());
            }
        });
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onDamage);
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onHeal);
        IronsPractice.init();
        IronsCards.init();
        ScrollUnravel.init();   // unravel a found scroll at the Arcana bench (#1028)
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onInscribe);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) ->
                SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(e.getServer().getPlayerList(), null)));
    }

    /** The school Iron's calls {@code type}, if it is one of the nine. */
    static Optional<School> school(SchoolType type) {
        return type == null ? Optional.empty() : School.byId(type.getId().toString());
    }

    /** Iron's school for one of ours. */
    static SchoolType type(School s) {
        if (s == School.ARTIFICE) return null;
        return SchoolRegistry.getSchool(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", s.id()));
    }

    /** A cast: marks, and a dual-cast's level and cost. Iron's charges the event's cost after this. */
    static void onCast(SpellOnCastEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            // Keep named spell rewards such as Summoning. Channeling is paid on a verified result.
            ActXpTable.award(p, CAST, ResourceLocation.tryParse(e.getSpellId()), e.getSpellLevel(),
                    skill -> skill==com.cybersicilian.exile.rules.Skill.CHANNELING?0:1);
            // The legion flask (#86): one more summon, on the spells whose level is their count of summons.
            if (LEGION_SPELLS.contains(e.getSpellId())
                    && com.cybersicilian.exile_core.alchemy.AlchemyEffects.level(p, com.cybersicilian.exile_core.alchemy.FieldVerbs.LEGION) > 0) {
                e.setSpellLevel(e.getSpellLevel() + 1);
            }
        }
        Optional<School> s = school(e.getSchoolType());
        if (e.getEntity() instanceof ServerPlayer player)
            SchoolSkills.cast(player, new SpellTags.Recipe(java.util.List.of(e.getSpellId()), s.map(Set::of).orElse(Set.of())));
        if (s.isEmpty()) return;
        e.setManaCost(Math.round(e.getManaCost() * StainReaders.bloodCost(() -> aimedAt(e.getEntity()), s.get())));
        if (e.getCastSource() != CastSource.SPELLBOOK) return;
        Spellcraft.dual(e.getEntity(), Set.of(s.get())).ifPresent(d -> {
            e.setSpellLevel(e.getSpellLevel() + d.extraCircle());
            e.setManaCost(e.getManaCost() * d.costMultiplier());
        });
    }

    /** Inscribing a spell into a spell book trains Arcana (#99). */
    static void onInscribe(InscribeSpellEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) ActXpTable.award(p, INSCRIBE, null, e.getSpellData().getLevel());
    }

    /** A heal from a spell: the target's stains may forbid it (a Cursed target takes no holy heal). */
    static void onHeal(SpellHealEvent e) {
        school(e.getSchoolType()).ifPresent(s -> StainReaders.holyHeal(e.getTargetEntity(), s));
        // Warding (#915): healing another player pays the caster, more per heart mended (up to ten).
        if (e.getEntity() instanceof ServerPlayer p && e.getTargetEntity() instanceof Player ally && ally != p) {
            ActXpTable.award(p, HEAL_ALLY, null, Math.min(10, (int) (e.getHealAmount() / 2)));
        }
    }

    /** The creature a caster's spell is aimed at: Iron's targeted cast data, else what the caster looks at. */
    static LivingEntity aimedAt(LivingEntity caster) {
        if (caster instanceof ServerPlayer p
                && MagicData.getPlayerMagicData(p).getAdditionalCastData() instanceof TargetEntityCastData t) {
            LivingEntity target = t.getTarget(p.serverLevel());
            if (target != null) return target;
        }
        return Utils.raycastForEntity(caster.level(), caster, AIM_RANGE, true) instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    private static final float AIM_RANGE = 32f;
    /** Iron's spells that summon one creature per spell level (Raise Dead's zombies, Summon Vex's vexes). */
    private static final Set<String> LEGION_SPELLS = Set.of("irons_spellbooks:raise_dead", "irons_spellbooks:summon_vex");

    /** A hit: mana sickness and a divided cast's strength, then the target's stains react with the spell's school. */
    static void onDamage(SpellDamageEvent e) {
        var source = e.getSpellDamageSource();
        LivingEntity caster = source.getEntity() instanceof LivingEntity l ? l : null;
        float damage = FallenStars.afterSickness(caster, e.getAmount())
                * com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.strength(source.getDirectEntity());
        Optional<School> s = source.spell() == null ? Optional.empty() : school(source.spell().getSchoolType());
        if (s.isPresent()) damage = Stains.spellHit(e.getEntity(), s.get(), damage, caster);
        e.setAmount(damage);
    }

    /** Iron's mana and attributes as the caster's body. */
    static final class Body implements SpellBody {
        @Override
        public float mana(ServerPlayer p) { return MagicData.getPlayerMagicData(p).getMana(); }

        @Override
        public float maxMana(ServerPlayer p) { return (float) p.getAttributeValue(AttributeRegistry.MAX_MANA); }

        @Override
        public void addMana(ServerPlayer p, float delta) {
            MagicData data = MagicData.getPlayerMagicData(p);
            data.setMana(Mth.clamp(data.getMana() + delta, 0, maxMana(p)));
            PacketDistributor.sendToPlayer(p, new SyncManaPacket(data));
        }

        @Override
        public double power(LivingEntity caster, School school) {
            if (!caster.getAttributes().hasAttribute(AttributeRegistry.SPELL_POWER)) return 1;
            if (caster instanceof ServerPlayer p && com.cybersicilian.exile_core.alchemy.AlchemyEffects.level(p, ATTUNE) > 0) {
                double best = 0;   // the attune draught (#718): every school counts as your strongest
                for (School s : School.values()) best = Math.max(best, schoolPower(caster, s));
                return best;
            }
            double arcane = caster instanceof ServerPlayer p ? com.cybersicilian.exile_core.alchemy.AlchemyEffects.level(p, ARCANE) : 0;
            return schoolPower(caster, school) * (1 + ARCANE_PER_GRADE * arcane);   // the arcane flask (#86)
        }

        private static final String ARCANE = "arcane";
        private static final double ARCANE_PER_GRADE = 0.15;

        private static final String ATTUNE = "attune_draught";

        private static double schoolPower(LivingEntity caster, School school) {
            SchoolType t = type(school);
            return caster.getAttributeValue(AttributeRegistry.SPELL_POWER) * (t == null ? 1 : t.getPowerFor(caster));
        }

        @Override
        public Set<School> focusSchools(ItemStack stack) {
            if (stack.isEmpty()) return Set.of();
            EnumSet<School> out = EnumSet.noneOf(School.class);
            for (SchoolType t : SchoolRegistry.getSchoolsFromFocus(stack)) school(t).ifPresent(out::add);
            return out;
        }
    }
}
