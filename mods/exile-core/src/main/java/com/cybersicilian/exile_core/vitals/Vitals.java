package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What grows a character's three pools: limb health, stamina and mana. They grow from things, never from levels (Ian,
 * 2026-12-09: "health increases, stamina increases, and mana increases not done through level ups, but through items,
 * static improvements, etc. (like life crystals or armor bonuses)"). Two sources add up for each pool:
 * <ul>
 *   <li><b>Vessels</b>, counted as raises of an {@link Attribute} and worth a little less as they stack
 *       ({@link Attribute#worth}): Heart Containers and Stamina Vessels bought from Goddess Statues with Spirit Orbs
 *       (Paraglider's own counts, read through {@link #provideVessels} by {@code compat/movement}), and the three
 *       {@link PoolCrystal}s, kept per character in {@code Progress}, found only whole in the world
 *       ({@link Crystals}): Life on deep cave floors, Stamina high on mountains, Mana on open ground.</li>
 *   <li><b>Gear and implants</b>: flat points from {@link #LIMB_HEALTH} and {@link #MAX_STAMINA}, on every player, so
 *       anything that grants attributes grants them with no code of its own (Apotheosis affixes, implants, Curios,
 *       Tinkers modifiers). Mana's gear attribute is Iron's own max mana, which Iron's applies itself. A crystal can
 *       instead be set into Tinkers armour (Lifebound, Tireless, Starlit in Exile Tinkers) for more while worn.</li>
 * </ul>
 * The body ({@code ExileBody}), the stamina bar ({@code Stamina}) and the mana bar ({@code IronsResonance}) read their
 * bonus here and nowhere else.
 */
public final class Vitals {
    /** Most health every limb takes from gear, all pieces together (half-hearts). */
    public static final int MOST_LIMB_HEALTH = 40;
    /** Most stamina the bar takes from gear, all pieces together. */
    public static final int MOST_STAMINA = 400;

    private static final DeferredRegister<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, ExileCore.MODID);

    /** Health added to every limb by what is worn or fitted. */
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> LIMB_HEALTH =
            ATTRIBUTES.register("limb_health", () -> new RangedAttribute("attribute.exile_core.limb_health", 0, 0, MOST_LIMB_HEALTH).setSyncable(true));
    /** Stamina added to the bar by what is worn or fitted. */
    public static final DeferredHolder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.Attribute> MAX_STAMINA =
            ATTRIBUTES.register("max_stamina", () -> new RangedAttribute("attribute.exile_core.max_stamina", 0, 0, MOST_STAMINA).setSyncable(true));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredItem<Item> LIFE_CRYSTAL = crystal("life_crystal", Attribute.VITALITY);
    public static final DeferredItem<Item> STAMINA_CRYSTAL = crystal("stamina_crystal", Attribute.STAMINA);
    public static final DeferredItem<Item> MANA_CRYSTAL = crystal("mana_crystal", Attribute.FOCUS);

    private static DeferredItem<Item> crystal(String id, Attribute pool) {
        return ITEMS.registerItem(id, p -> new PoolCrystal(pool, p), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    }

    /** Vessels a player holds outside {@code Progress} (Paraglider's statue bargains), by attribute. */
    @FunctionalInterface
    public interface VesselSource {
        int vessels(Player player, Attribute pool);
    }

    private static volatile VesselSource outside = (p, a) -> 0;

    private Vitals() {}

    public static void init(IEventBus modBus) {
        ATTRIBUTES.register(modBus);
        ITEMS.register(modBus);
        Crystals.init(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            e.accept(LIFE_CRYSTAL.get());
            e.accept(STAMINA_CRYSTAL.get());
            e.accept(MANA_CRYSTAL.get());
        });
        modBus.addListener((EntityAttributeModificationEvent e) -> {
            if (!e.has(EntityType.PLAYER, LIMB_HEALTH)) e.add(EntityType.PLAYER, LIMB_HEALTH);
            if (!e.has(EntityType.PLAYER, MAX_STAMINA)) e.add(EntityType.PLAYER, MAX_STAMINA);
        });
    }

    /** A mod that keeps vessels of its own (Paraglider) says how many a player has. */
    public static void provideVessels(VesselSource source) { outside = source; }

    /** Every raise of {@code pool} the player has taken in: their character's items and the outside vessels. */
    public static int raises(ServerPlayer player, Attribute pool) {
        return ExileXp.of(player).progress().attribute(pool) + Math.max(0, outside.vessels(player, pool));
    }

    /** Health added to every limb: Heart Containers, gear, and vanilla max health from anything else. */
    public static int limbBonus(Player player) {
        if (!(player instanceof ServerPlayer sp)) return 0;
        return Attribute.points(raises(sp, Attribute.VITALITY), Attribute.VITALITY.limbHealth) + gear(player, LIMB_HEALTH)
                + vanillaHearts(player);
    }

    /**
     * Vanilla max health above the base, one point on every limb per heart (2 health), as a Heart Container gives
     * (#3109): First Aid ignores vanilla max health ({@code scaleMaxHealth = false}), so without this the Hearty affix,
     * species hearts and the Vigor flask gave the body nothing. Paraglider's own modifier is left out, since its Heart
     * Containers already count as vessels. Never below zero: a species with fewer hearts keeps the body's base.
     */
    static int vanillaHearts(Player player) {
        AttributeInstance inst = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (inst == null) return 0;
        double extra = inst.getValue() - inst.getBaseValue();
        for (var m : inst.getModifiers()) {
            if (m.id().getNamespace().equals("paraglider")
                    && m.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
                extra -= m.amount();
            }
        }
        return (int) Math.max(0, Math.floor(extra / 2 + 1e-6));
    }

    /** Stamina added to the bar: Stamina Vessels and gear. */
    public static int staminaBonus(Player player) {
        if (!(player instanceof ServerPlayer sp)) return 0;
        return Attribute.points(raises(sp, Attribute.STAMINA), Attribute.STAMINA.stamina) + gear(player, MAX_STAMINA);
    }

    /** Mana and Resonance capacity the vessels add to the bar (Mana Crystals); gear's mana is Iron's own attribute. */
    public static int focusBonus(ServerPlayer player) {
        int r = raises(player, Attribute.FOCUS);
        return Attribute.points(r, Attribute.FOCUS.mana) + Attribute.points(r, Attribute.FOCUS.resonance);
    }

    /** Takes in one vessel the character keeps (a crystal): true when it counted, false at {@link Attribute#MOST}. */
    public static boolean takeIn(ServerPlayer player, Attribute pool) {
        return ExileXp.of(player).progress().raise(pool);
    }

    private static int gear(Player player, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        AttributeInstance inst = player.getAttribute(attribute);
        return inst == null ? 0 : (int) Math.max(0, Math.floor(inst.getValue() + 1e-6));
    }
}
