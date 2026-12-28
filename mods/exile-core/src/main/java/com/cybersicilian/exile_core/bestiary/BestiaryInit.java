package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers the Artificer's Bestiary (#19): the loader of every mod's pages, the per-player studies, the sketching
 * kit and the book, the kill hook, the world's range ({@link WorldRange}), every creature's
 * traits and ecology ({@link BestiaryNature}) and the config. The Ledger shows it ({@code LedgerView}); the book item opens the
 * Ledger on its page.
 */
public final class BestiaryInit {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** Studies per creature; kept through death (a page you filled stays filled). */
    public static final Supplier<AttachmentType<BestiaryStudies>> STUDIES =
            ATTACHMENTS.register("bestiary_studies", () -> AttachmentType.serializable(BestiaryStudies::new).copyOnDeath().build());

    public static final DeferredItem<Item> SKETCHING_KIT = ITEMS.registerItem("sketching_kit", SketchingKitItem::new,
            new Item.Properties().durability(SketchingKitItem.USES));
    public static final DeferredItem<Item> ARTIFICERS_BESTIARY = ITEMS.registerItem("artificers_bestiary",
            ArtificersBestiaryItem::new, new Item.Properties().stacksTo(1));

    /** Set by the client init: opens the Ledger on its Bestiary page. Server code never calls it. */
    public static volatile Runnable openBook = () -> {};

    private BestiaryInit() {}

    public static void init(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, BestiaryConfig.SPEC, "exile_core-bestiary.toml");
        PlantLatin.init(modBus);
        SketchCue.init(modBus);
        BestiaryLectern.init(modBus);   // the book on a lectern opens the Bestiary (#242)
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(SKETCHING_KIT.get());
                e.accept(ARTIFICERS_BESTIARY.get());
            }
        });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(BestiaryGameTest.class);
            e.register(CritterCatchGameTest.class);
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(BestiaryBook.INSTANCE));
        NeoForge.EVENT_BUS.addListener(BestiaryInit::onDeath);
        NeoForge.EVENT_BUS.addListener(CritterCatch::onInteract);
        NeoForge.EVENT_BUS.addListener(CritterCatch::onAttack);
        NeoForge.EVENT_BUS.addListener(Diet::onInteract);
        NeoForge.EVENT_BUS.addListener(CritterCatch::settle);
        NeoForge.EVENT_BUS.addListener(WorldRange::onStarted);
        NeoForge.EVENT_BUS.addListener(WorldRange::onStopped);
        NeoForge.EVENT_BUS.addListener(WorldRange::onTags);
        NeoForge.EVENT_BUS.addListener(BestiaryNature::onStarted);   // after WorldRange, whose groups it uses
        NeoForge.EVENT_BUS.addListener(BestiaryNature::onStopped);
        NeoForge.EVENT_BUS.addListener(BestiaryNature::onTags);
        NeoForge.EVENT_BUS.addListener(BestiaryNature::onTick);
    }

    /** A player's kill is a study of what died; a player's own death records the creature that ended their Iteration (#3243). */
    static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer victim && !(victim instanceof FakePlayer)) {
            Bestiary.killedBy(victim, e.getSource());
            return;
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer killer) || killer instanceof FakePlayer || e.getEntity() instanceof Player) return;
        Bestiary.study(killer, e.getEntity(), BestiaryConfig.studiesPerKill());
    }
}
