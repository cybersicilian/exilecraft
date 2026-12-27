package com.cybersicilian.exile_core.client;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.tutorial.TutorialSteps;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Client-only setup. The pack's screens are drawn for GUI scale 3 (design bible: UI kit), so the first launch sets
 * it once. A marker file means a player's own later choice is never overwritten. Vanilla's tutorial is always off.
 * The HUD is {@code hud/client/HudPlate}, which also hides the vanilla bars it replaces, the XP bar and level number
 * among them (the pack has no vanilla XP, {@code event/VanillaXpRemoval}).
 */
public final class ExileClient {
    public static final int DEFAULT_GUI_SCALE = 3;

    private ExileClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            applyFirstLaunchDefaults();
            noTutorial();
        }));
        com.cybersicilian.exile_core.ui.client.GhostIcons.init(modBus);
        com.cybersicilian.exile_core.client.perf.PerfClient.init();
        com.cybersicilian.exile_core.client.perf.FrameWatch.init();   // a stalled frame's stack goes to the log
        ArrivalHush.init();   // no toasts while a character spawns in
        NagScreens.init();    // other mods' tours and warnings never open (Punchy)
        com.cybersicilian.exile_core.sky.client.ClientSky.init();   // the sky over the camera (docs/sky.md)
        com.cybersicilian.exile_core.client.keys.KeyContexts.init(modBus);
        com.cybersicilian.exile_core.client.wiki.WikiLookup.init(modBus);
        com.cybersicilian.exile_core.cue.client.CueRenderer.init();
        com.cybersicilian.exile_core.cue.client.TellRenderer.init();   // a looked-at block's dial and next step, for the looker (docs/diegetic-tells.md)
        com.cybersicilian.exile_core.cue.client.MadeRenderer.init();   // a station's pieces gather and what they made pops up
        com.cybersicilian.exile_core.cue.client.HandedRenderer.init();   // what you take off a station flies to your hand (#3571)
        com.cybersicilian.exile_core.cue.client.SpeechRenderer.init();
        com.cybersicilian.exile_core.client.prep.LoadingDiscoveries.init();
        com.cybersicilian.exile_core.hints.client.HintCards.init();   // a process's how-to, once, as a card in the world
        com.cybersicilian.exile_core.hints.client.HintJournal.init(modBus);   // the last hints, at the screen's left edge
        com.cybersicilian.exile_core.hints.client.HowToKey.init(modBus);   // H stands a looked-at block's cards again
        com.cybersicilian.exile_core.ui.client.board.WorldBoards.init();
        com.cybersicilian.exile_core.part.client.CoreWorks.init(modBus);   // working blocks' moving parts (#1838)
        com.cybersicilian.exile_core.cue.client.TalkScreen.install();
        com.cybersicilian.exile_core.chemistry.client.MakeupTooltips.init(modBus);
        com.cybersicilian.exile_core.bestiary.client.TaxonTooltips.init(modBus);
        com.cybersicilian.exile_core.ui.client.SketchFrame.init(modBus);
        com.cybersicilian.exile_core.ui.client.IconLine.init(modBus);
        com.cybersicilian.exile_core.tongue.client.TongueLines.init(modBus);   // tongues' own line files
        com.cybersicilian.exile_core.process.client.Processes.init(modBus);   // the process registry: cards, tooltips, Ledger
        com.cybersicilian.exile_core.ui.client.BuffTray.init();
        com.cybersicilian.exile_core.ui.client.ConnectCancel.init();
        com.cybersicilian.exile_core.ui.client.dusk.DuskText.init();
        com.cybersicilian.exile_core.ui.client.dusk.DuskCard.init();
        com.cybersicilian.exile_core.ui.client.dusk.CardFold.init();
        com.cybersicilian.exile_core.ui.client.dusk.CardInk.init();
        com.cybersicilian.exile_core.ui.client.dusk.CardStack.init();
        com.cybersicilian.exile_core.ui.client.dusk.GearCompare.init();
        com.cybersicilian.exile_core.skills.client.PreciseCards.init();   // figures on cards read at your Precision
        com.cybersicilian.exile_core.skills.client.RuleOfThumb.init();   // sneak-look distances, Precision (#2141)
        com.cybersicilian.exile_core.inventory.client.InventoryPlate.init();
        com.cybersicilian.exile_core.hud.client.HudPlate.init(modBus);
        com.cybersicilian.exile_core.combat.client.AimSway.init();   // the crosshair shows a shot's stray by skill (#2473)
        com.cybersicilian.exile_core.combat.client.CombatMoves.init();   // combat and magic on the body (#2885)
        com.cybersicilian.exile_core.survey.client.InstrumentRoll.init(modBus);
        com.cybersicilian.exile_core.survey.client.InstrumentGauges.init();   // carried instruments read on the HUD plate (#1174)
        com.cybersicilian.exile_core.stamina.client.StaminaClient.init();
        com.cybersicilian.exile_core.inventory.client.InventoryClient.init(modBus);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) -> e.register(
                com.cybersicilian.exile_core.vehicle.HoldMenu.TYPE.get(), com.cybersicilian.exile_core.vehicle.client.HoldScreen::new));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) -> e.register(
                com.cybersicilian.exile_core.loot.find.Finds.MENU.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new));
        // a spread find's things, laid on the table top (#3324)
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(
                com.cybersicilian.exile_core.loot.find.Finds.ENTITY.get(), com.cybersicilian.exile_core.loot.find.client.SpreadRenderer::new));
        if (net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")) {
            com.cybersicilian.exile_core.compat.client.IronsSpellbooksCompat.init();
        }
        if (net.neoforged.fml.ModList.get().isLoaded("ars_nouveau")) {
            com.cybersicilian.exile_core.compat.client.ArsManaCompat.init();   // Ars' bar joins the plate
        }
        com.cybersicilian.exile_core.fire.client.FuelTooltip.init();
        com.cybersicilian.exile_core.measure.client.MeasureClient.init(modBus);   // part-full buckets' bar and figure
        com.cybersicilian.exile_core.house.client.FurnitureTooltip.init();
        com.cybersicilian.exile_core.house.client.RoomPanel.init(modBus);   // the room you stand in, top left
        com.cybersicilian.exile_core.skills.FishRelease.initClient();
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            com.cybersicilian.exile_core.compat.client.CuriosCompat.init();
            modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                    com.cybersicilian.exile_core.elytra.client.ElytraBackRenderer::register));
            modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                    com.cybersicilian.exile_core.gadget.client.WornGadgets::register));   // wings and packs on the wearer
        }
        if (net.neoforged.fml.ModList.get().isLoaded("firstaid")) {
            com.cybersicilian.exile_core.body.compat.client.FirstAidStatus.init();
        }
        if (net.neoforged.fml.ModList.get().isLoaded("sophisticatedbackpacks")) {
            com.cybersicilian.exile_core.compat.pack.client.PackClient.init(modBus);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) com.cybersicilian.exile_core.compat.ae2.Ae2Screens.init();
        if (net.neoforged.fml.ModList.get().isLoaded("immersive_weathering")) {
            com.cybersicilian.exile_core.recipes.RecipeBook.add(com.cybersicilian.exile_core.compat.weathering.WeatheringPages::write);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            com.cybersicilian.exile_core.compat.client.ClipboardLists.init();
            com.cybersicilian.exile_core.part.client.CoreWorks.heater(modBus);
            com.cybersicilian.exile_core.compat.belt.client.DrivePulleyRenderer.register(modBus);   // the drive pulley's drums (#2680)
        }
        if (net.neoforged.fml.ModList.get().isLoaded("ponder")) {
            com.cybersicilian.exile_core.compat.ponder.ExilePonderPlugin.init();   // the processes' scenes, hold W (#2544)
        }
    }

    /**
     * Vanilla's tutorial toasts ("Move with W, A, S and D", "Punch a tree") are expository on-screen text, which the
     * pack doesn't show (docs/feedback.md); the Wake Hall and the Ledger's Notes teach instead. Every start, not once.
     */
    static void noTutorial() {
        Options options = Minecraft.getInstance().options;
        if (options.tutorialStep == TutorialSteps.NONE) return;
        options.tutorialStep = TutorialSteps.NONE;
        options.save();
    }

    static void applyFirstLaunchDefaults() {
        Path marker = FMLPaths.CONFIGDIR.get().resolve(ExileCore.MODID).resolve("defaults-applied");
        if (Files.exists(marker)) return;
        Options options = Minecraft.getInstance().options;
        options.guiScale().set(DEFAULT_GUI_SCALE);
        options.save();
        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "guiScale=" + DEFAULT_GUI_SCALE + "\n");
        } catch (IOException ex) {
            ExileCore.LOGGER.warn("Could not write {}: {}", marker, ex.getMessage());
        }
    }
}
