package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.bestiary.BestiaryInit;
import com.cybersicilian.exile_core.bestiary.client.SketchHud;
import com.cybersicilian.exile_core.ledger.ChartPage;
import com.cybersicilian.exile_core.ledger.FishingPage;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_core.ledger.LastPage;
import com.cybersicilian.exile_core.ledger.RealmPage;
import com.cybersicilian.exile_core.ledger.ResearchPage;
import com.cybersicilian.exile_core.ledger.TonguesPage;
import com.cybersicilian.exile_core.ledger.WantedPage;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.ledger.LedgerSections;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.page.CorePages;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger on the client: its key (J), the pages the server sends, its button on the inventory ({@link LedgerButton}). The
 * Ledger's part of the HUD plate is {@link LedgerHud}. The pause menu's and title screen's Options open the book's back, its settings.
 */
public final class LedgerClient {
    public static final KeyMapping OPEN = new KeyMapping("key.exile_core.ledger", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.exile_core");

    static LedgerView latest;
    public static LedgerBlueprints blueprints;

    public static void openBlueprint(net.minecraft.resources.ResourceLocation id) {
        MultiblocksPage.focus(id);
        LedgerScreen.lastSpread = LedgerScreen.Spread.MULTIBLOCKS;
        open();
    }

    private static LedgerSections pages = new LedgerSections();

    private LedgerClient() {}

    private static void resourcesChanged(net.minecraft.server.packs.resources.ResourceManager manager) {
        RoomSketch.clearFailures();
        AdvancementRecipes.clear();
        AdvancementGuide.clear();
        AdvancementTracker.invalidate();
        if (Minecraft.getInstance().screen instanceof LedgerScreen ledger) ledger.reloadGuides();
    }

    static void disconnected() {
        pages = new LedgerSections();
        AdvancementTracker.clear();
        LedgerHud.hud = Ledger.Hud.EMPTY;
        HomeLevels.clear();
        RoomSketch.clearFailures();
        AdvancementRecipes.clear();
        AdvancementGuide.clear();
        AdvancementTracker.invalidate();
        if (latest == null) return;
        latest = null;
        FishingPage.latest = FishingPage.EMPTY;
        ChartPage.latest = ChartPage.EMPTY;
        HistoryPage.latest = HistoryPage.EMPTY;
        TonguesPage.latest = new TonguesPage(java.util.List.of());
        RealmPage.latest = RealmPage.EMPTY;
        WantedPage.latest = WantedPage.EMPTY;
        ResearchPage.accept(ResearchPage.EMPTY);
        LastPage.latest = LastPage.Snapshot.EMPTY;
    }

    public static void init(IEventBus modBus) {
        com.cybersicilian.exile_core.multiblock.FrameGuide.onList = rows -> {
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) {
                s.multiblocks.yard.accept(java.util.List.of());
                s.multiblocks.mounts(java.util.Map.of());
                s.multiblocks.accept(rows);
            }
        };
        com.cybersicilian.exile_core.multiblock.form.MountBook.onList = kits -> {
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.multiblocks.mounts(kits);
        };
        com.cybersicilian.exile_core.multiblock.service.YardArchive.onList = rows -> {
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.multiblocks.yard.accept(rows);
        };
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)
                        LedgerClient::resourcesChanged));
        WorksPage.install();   // the Works page's lists (#2553)
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        com.cybersicilian.exile_core.ledger.DiarySync.receive = part -> {
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.diaryPage.accept(part);
        };
        Ledger.onPages = p -> {
            var data = pages.apply(p.base(), p.revision(), p.data());
            if (data == null) {
                pages = new LedgerSections();
                requestPages();
                return;
            }
            boolean full = p.base() == 0 || latest == null;
            if (full || p.data().getAllKeys().stream().anyMatch(k -> !k.equals(ResearchPage.KEY))) {
                latest = LedgerView.read(data, full || p.data().contains("skills") ? null : latest.skills());
            }
            if (full || p.data().contains("fishing")) FishingPage.latest = FishingPage.read(data.getCompound("fishing"));
            if (full || p.data().contains(ChartPage.KEY)) ChartPage.latest = ChartPage.read(data.getCompound("chart"));
            if (full || p.data().contains(HistoryPage.KEY)) HistoryPage.latest = HistoryPage.read(data.getCompound("history"));
            if (full || p.data().contains(TonguesPage.KEY)) TonguesPage.latest = TonguesPage.read(data);
            if (full || p.data().contains(RealmPage.KEY)) RealmPage.latest = RealmPage.read(data.getCompound(RealmPage.KEY));
            if (full || p.data().contains(WantedPage.KEY)) WantedPage.latest = WantedPage.read(data.getCompound(WantedPage.KEY));
            if (full || p.data().contains(ResearchPage.KEY)) ResearchPage.accept(ResearchPage.read(data.getCompound(ResearchPage.KEY)));
            if (full || p.data().contains(LastPage.KEY)) LastPage.latest = LastPage.read(data.getCompound(LastPage.KEY));
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.update(latest);
        };
        BestiaryInit.openBook = LedgerClient::openBestiary;
        Ledger.onGain = LedgerHud::gain;
        Ledger.onNoted = LedgerHud::noted;
        Ledger.onHud = LedgerHud::hud;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            // Sneaking at another player, the key reaches out to them instead (docs/companies.md): offer or accept.
            // Sneaking with nobody in view, it turns the quest tracker's view (#2683).
            while (OPEN.consumeClick()) {
                if (mc.player == null || mc.screen != null) continue;
                if (blueprints != null && blueprints.confirm()) continue;
                if (FrameProjection.confirm(mc) || com.cybersicilian.exile_core.company.client.CompanyClient.reached(mc)) continue;
                if (mc.player.isShiftKeyDown()) com.cybersicilian.exile_core.ask.client.QuestTracker.turn();
                else {
                    if (Screen.hasAltDown()) LedgerScreen.lastSpread = LedgerScreen.Spread.MEALS;
                    open();
                }
            }
        });
        LedgerButton.init();
        LevelBanner.init(modBus);
        SketchHud.init(modBus);
        NearbyPanel.init();
        BodyPlates.init(modBus);
        RecipeKeys.init(modBus);
        AdvancementTracker.init(modBus);
        PinnedList.init(modBus);
        RecipeBook.add(CorePages::write);
        com.cybersicilian.exile_core.compat.jei.JeiHold.init();   // JEI starts when the Craft spreads first want it (#3009)
        NeoForge.EVENT_BUS.addListener(LedgerClient::optionsInBook);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LedgerClient::advancementsInBook);
    }

    /**
     * The advancements key (L) and the pause menu's Advancements button open the Ledger at its Advancements page, the
     * tree drawn in the book (Ian, 2026-12-12: "the advancement view should be reconfigured to be in the journal
     * completely"). Last in line, so any other mod's replacement tree screen is turned back into the book as well. From
     * the pause menu the book goes back to it on close.
     */
    static void advancementsInBook(ScreenEvent.Opening e) {
        Screen next = e.getNewScreen();
        if (!(next instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen)
                && !next.getClass().getName().startsWith("betteradvancements.")) return;
        if (Minecraft.getInstance().player == null) return;
        LedgerScreen.lastSpread = LedgerScreen.Spread.TREE;
        Screen from = e.getCurrentScreen();
        e.setNewScreen(LedgerScreen.over(from instanceof LedgerScreen l ? l.parent() : from));
        requestPages();
    }

    /**
     * The pause menu's Options and the title screen's open the back of the Ledger, where the settings are written (from
     * the title screen the book holds only its Settings chapter). Options opened from anywhere else stay vanilla's.
     */
    static void optionsInBook(ScreenEvent.Opening e) {
        if (e.getNewScreen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen
                && (e.getCurrentScreen() instanceof net.minecraft.client.gui.screens.PauseScreen
                        || e.getCurrentScreen() instanceof net.minecraft.client.gui.screens.TitleScreen)) {
            e.setNewScreen(LedgerScreen.settings(e.getCurrentScreen()));
        }
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new LedgerScreen(latest));
        requestPages();
    }

    /** The Ledger open over another screen, which it goes back to when it closes. */
    static LedgerScreen over(Screen parent) {
        LedgerScreen s = LedgerScreen.over(parent);
        Minecraft.getInstance().setScreen(s);
        requestPages();
        return s;
    }

    /** Called when the Ledger shows its Diary. */
    static void notesRead() { LedgerHud.notesRead(); }

    /** The Artificer's Bestiary in hand: the Ledger, opened on its Bestiary spread. */
    public static void openBestiary() {
        LedgerScreen.lastSpread = LedgerScreen.Spread.BESTIARY;
        open();
    }

    /** The Bestiary the server last sent with the Ledger's pages; empty until it has sent any. */
    public static com.cybersicilian.exile_core.bestiary.BestiaryView bestiary() {
        LedgerView view = latest;
        return view == null ? com.cybersicilian.exile_core.bestiary.BestiaryView.EMPTY : view.bestiary();
    }

    /** Asks the server for the Ledger's pages without opening the book, for in-world devices that show them. */
    public static void requestPages() {
        PacketDistributor.sendToServer(new Ledger.Open(pages.revision(), false));
    }

    static void requestResearch() {
        if (pages.revision() != 0) PacketDistributor.sendToServer(new Ledger.Open(pages.revision(), true));
    }

    /** Called when the Ledger shows its Places page. */
    static void placesRead() { LedgerHud.placesRead(); }
}
