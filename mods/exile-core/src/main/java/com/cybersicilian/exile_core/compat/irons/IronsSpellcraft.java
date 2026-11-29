package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.Stains;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Iron's Spells in Spellcraft (docs/progression/spellcraft.md): Iron's bar is the one bar and Iron's attributes the
 * school power ({@link Body}); a spellbook cast with a same-school focus in the off hand is a dual-cast (one level
 * up, twice the Resonance); every cast banks a mark in its school; spell hits go through the stains and mana
 * sickness. Loaded only when Iron's is ({@code Spellcraft.init}).
 */
public final class IronsSpellcraft {
    private IronsSpellcraft() {}

    public static void init() {
        Spellcraft.body(new Body());
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onCast);
        NeoForge.EVENT_BUS.addListener(IronsSpellcraft::onDamage);
    }

    /** The school Iron's calls {@code type}, if it is one of the nine. */
    static Optional<School> school(SchoolType type) {
        return type == null ? Optional.empty() : School.byId(type.getId().toString());
    }

    /** Iron's school for one of ours. */
    static SchoolType type(School s) {
        return SchoolRegistry.getSchool(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("irons_spellbooks", s.id()));
    }

    /** A cast: marks, and a dual-cast's level and cost. Iron's charges the event's cost after this. */
    static void onCast(SpellOnCastEvent e) {
        Optional<School> s = school(e.getSchoolType());
        if (s.isEmpty()) return;
        Spellcraft.mark(e.getEntity(), Set.of(s.get()));
        if (e.getCastSource() != CastSource.SPELLBOOK) return;
        Spellcraft.dual(e.getEntity(), Set.of(s.get())).ifPresent(d -> {
            e.setSpellLevel(e.getSpellLevel() + d.extraCircle());
            e.setManaCost(e.getManaCost() * d.costMultiplier());
        });
    }

    /** A hit: mana sickness, then the target's stains react with the spell's school. */
    static void onDamage(SpellDamageEvent e) {
        var source = e.getSpellDamageSource();
        LivingEntity caster = source.getEntity() instanceof LivingEntity l ? l : null;
        float damage = FallenStars.afterSickness(caster, e.getAmount());
        Optional<School> s = source.spell() == null ? Optional.empty() : school(source.spell().getSchoolType());
        if (s.isPresent()) damage = Stains.spellHit(e.getEntity(), s.get(), damage);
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
