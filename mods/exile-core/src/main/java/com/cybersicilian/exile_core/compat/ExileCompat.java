package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Wires the roster's third-party mods into Exile Core's systems (design bible: One mod feel, and Skills and perks tab:
 * every action trains exactly one skill). Most wiring is data: skill XP, weapon tags, furniture and machine XP files
 * under {@code data/exile_core/}. The classes here are the small event glue, one per mod, each loaded only when its
 * mod is. The full map is docs/wiring.md.
 */
public final class ExileCompat {
    public static final String CREATE = "create";
    public static final String AE2 = "ae2";
    public static final String ORITECH = "oritech";
    public static final String DYNAMIC_TREES = "dynamictrees";
    public static final String APOTHEOSIS = "apotheosis";
    public static final String TINKERS = "tconstruct";
    /** Ender IO: the energy conduits, as four wire colours (compat/enderio). */
    public static final String ENDERIO = "enderio";
    /** Curios: the accessory slots, and the ammo slots (compat/curios, gear/AmmoSlots). */
    public static final String CURIOS = "curios";
    public static final String SOPHISTICATED_BACKPACKS = "sophisticatedbackpacks";
    public static final String CARRY_ON = "carryon";
    /** Weather, Storms &amp; Tornadoes: the weather engine behind Core's {@code Sky} (compat/weather2). */
    public static final String WEATHER2 = "weather2";
    /** Serene Seasons: the season, for the weather rules (compat/sereneseasons). */
    public static final String SERENE_SEASONS = "sereneseasons";
    /** Botania: mana pools get a Liquid Resonance face (compat/botania, #384). */
    public static final String BOTANIA = "botania";

    private ExileCompat() {}

    /** Called once from Exile Core's constructor. */
    public static void init(IEventBus modBus) {
        CompatAttachments.TYPES.register(modBus);
        IEventBus game = NeoForge.EVENT_BUS;
        game.register(new MachineBuilding());
        game.addListener((AddReloadListenerEvent e) -> e.addListener(MachineXpTable.INSTANCE));

        ModList mods = ModList.get();
        if (mods.isLoaded(CREATE)) CreateCompat.init(game);
        if (mods.isLoaded(AE2)) Ae2Compat.init(game);
        if (mods.isLoaded(ORITECH)) OritechCompat.init(game);
        if (mods.isLoaded(DYNAMIC_TREES)) DynamicTreesCompat.init(game);
        if (mods.isLoaded(APOTHEOSIS)) ApotheosisCompat.init(game);
        if (mods.isLoaded(TINKERS)) TinkersCompat.init(game);
        if (mods.isLoaded(CURIOS)) com.cybersicilian.exile_core.compat.curios.CuriosAmmo.init();
        if (mods.isLoaded(ENDERIO)) com.cybersicilian.exile_core.compat.enderio.EnergyWires.init(modBus);
        if (mods.isLoaded(CURIOS)) {
            CuriosAccessories.init();
            CuriosPool.init();
            modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(CuriosAccessoryGameTest.class));
        }
        if (mods.isLoaded(SOPHISTICATED_BACKPACKS)) SophisticatedPacks.init(modBus);
        if (mods.isLoaded(CARRY_ON)) CarryOnCompat.init(game);
        if (mods.isLoaded(WEATHER2)) com.cybersicilian.exile_core.compat.weather2.Weather2Compat.init(modBus, game);
        if (mods.isLoaded(SERENE_SEASONS)) com.cybersicilian.exile_core.compat.sereneseasons.Seasons.init();
        // Liquid Resonance is CEI's fluid, so the faces need it too (compat/resonance).
        boolean resonance = mods.isLoaded(com.cybersicilian.exile_core.compat.resonance.LiquidResonance.MOD);
        if (resonance && mods.isLoaded(BOTANIA)) com.cybersicilian.exile_core.compat.botania.ManaPools.init(modBus);
        ExileCore.LOGGER.info("Exile Core compat: machine namespaces {}", MachineBuilding.watched());
    }
}
