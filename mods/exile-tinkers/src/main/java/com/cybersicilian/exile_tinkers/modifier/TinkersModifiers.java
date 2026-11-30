package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;

/**
 * Modifier ids. {@code smash}, {@code tolling}, {@code cling}, {@code uplift} and {@code thunderstrike} are code (static);
 * the rest are data in
 * {@code data/exile_tinkers/tinkering/modifiers} and only declared here so a missing file is logged.
 */
public final class TinkersModifiers {
    public static final ModifierId SMASH = new ModifierId(ExileTinkers.id("smash"));
    public static final ModifierId TOLLING = new ModifierId(ExileTinkers.id("tolling"));
    /** Zanite's trait: a piton that stops a fall (#633). */
    public static final ModifierId CLING = new ModifierId(ExileTinkers.id("cling"));
    /** Gravitite's trait: full hits throw the target up (#633). */
    public static final ModifierId UPLIFT = new ModifierId(ExileTinkers.id("uplift"));
    public static final ModifierId THUNDERSTRIKE = new ModifierId(ExileTinkers.id("thunderstrike"));
    /** One Apotheosis socket per level; the bridge writes it to the stack's sockets component. */
    public static final ModifierId SOCKET = new ModifierId(ExileTinkers.id("socket"));
    /** The rawhide binding's trait: a tool used wet wears half as fast (data). */
    public static final ModifierId SHRINK_TIGHT = new ModifierId(ExileTinkers.id("shrink_tight"));
    public static final List<ModifierId> RARITIES = List.of(
            new ModifierId(ExileTinkers.id("rarity_uncommon")),
            new ModifierId(ExileTinkers.id("rarity_rare")),
            new ModifierId(ExileTinkers.id("rarity_epic")),
            new ModifierId(ExileTinkers.id("rarity_mythic")));

    private TinkersModifiers() {
    }

    static void registerStatic(ModifierManager.ModifierRegistrationEvent event) {
        event.registerStatic(SMASH, new SmashModifier());
        event.registerStatic(TOLLING, new TollingModifier());
        event.registerStatic(CLING, new ClingModifier());
        event.registerStatic(UPLIFT, new UpliftModifier());
        event.registerStatic(THUNDERSTRIKE, new ThunderstrikeModifier());
        if (net.neoforged.fml.ModList.get().isLoaded("botania")) {
            com.cybersicilian.exile_tinkers.compat.botania.BotaniaTraits.register(event);
        }
        event.registerExpected(SOCKET);
        event.registerExpected(SHRINK_TIGHT);
        event.registerExpected(Kindling.KINDLING);
        event.registerExpected(LeadLining.LEAD_LINED);
        event.registerExpected(Conduction.LIGHTNING_ROD);
        RARITIES.forEach(event::registerExpected);
    }

    public static void register(ModifierManager.ModifierRegistrationEvent event) {
        registerStatic(event);
    }
}
