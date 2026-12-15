package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.ExileCore;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.AutoSpellConfig;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * A card page of a tome, as Iron's sees it (#735). Iron's spell container holds Iron's spells only, so a page that
 * holds another mod's card (an Ars sentence) is one of these stand-ins: {@code exile_core:page_1} to {@code page_9},
 * one per page place, because a spellbook holds each spell once. It has no power, level or cost of its own; cast (from
 * the wheel, the spell bar or the cast key, as any page), it finds the caster's tome and plays the card kept at its
 * place ({@link IronsTomes#cast}), and that card's own mod charges the one bar. It is never loot and never inscribed:
 * it comes into a book only by setting a card on a page at the Arcana bench.
 *
 * <p>Written against Iron's Spells 3.16.4 without its jar on this machine. The shape is the one Iron's own spells have
 * ({@code @AutoSpellConfig}, a {@code DefaultConfig}, the cost fields, {@code onCast}); {@code allowLooting} and
 * {@code allowCrafting} are from memory of {@code AbstractSpell} and are the first things to check if this fails to compile.
 */
@AutoSpellConfig
public final class PageSpell extends AbstractSpell {
    private final int place;
    private final ResourceLocation id;
    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.COMMON)
            .setSchoolResource(SchoolRegistry.EVOCATION_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(1)
            .build();

    /** The stand-in for page place {@code place}, 0 to 8. */
    public PageSpell(int place) {
        this.place = place;
        this.id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name(place));
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 0;
        this.spellPowerPerLevel = 0;
        this.castTime = 0;
        this.baseManaCost = 0;   // the card on the page charges the bar itself
    }

    /** The registry path of page place {@code place}: {@code page_1} for place 0. */
    static String name(int place) { return "page_" + (place + 1); }

    /** Which page place this stands in for, 0 to 8. */
    public int place() { return place; }

    @Override
    public ResourceLocation getSpellResource() { return id; }

    @Override
    public DefaultConfig getDefaultConfig() { return defaultConfig; }

    @Override
    public CastType getCastType() { return CastType.INSTANT; }

    /** Never rolled as scroll loot. */
    @Override
    public boolean allowLooting() { return false; }

    /** Never offered at the scroll forge. */
    @Override
    public boolean allowCrafting() { return false; }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (entity instanceof ServerPlayer p) IronsTomes.cast(p, this);
        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }
}
