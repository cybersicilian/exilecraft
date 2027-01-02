package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.client.BodyClient;
import com.cybersicilian.exile_core.body.compat.FirstAidBackend;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers the body system (Design tab: The body: limbs that matter; Sickness): its attachment, the bandage and
 * splint, the HUD sync, and its events. Part health is First Aid New's when that mod is loaded (the pack's one health
 * mod); Core adds the design's penalties, treatments, rest, sickness and HUD on top.
 */
public final class BodyInit {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /** Wounds and sicknesses; not kept through death (a respawn starts whole and well). */
    public static final Supplier<AttachmentType<BodyData>> BODY =
            ATTACHMENTS.register("body", () -> AttachmentType.serializable(BodyData::new).build());

    public static final DeferredItem<Item> BANDAGE = ITEMS.registerItem("bandage",
            p -> new TreatmentItem.Dressing(p, Treatment.BANDAGE), new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> SPLINT = ITEMS.registerItem("splint",
            p -> new TreatmentItem.Dressing(p, Treatment.SPLINT), new Item.Properties().stacksTo(8));
    /** Clicks with the radiation dose where it is held (#1033). */
    public static final DeferredItem<Item> GEIGER_COUNTER = ITEMS.registerItem("geiger_counter",
            GeigerCounterItem::new, new Item.Properties().stacksTo(1));

    private BodyInit() {}

    public static void init(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        ExileBody.SETTINGS.register(container, modBus);
        ATTACHMENTS.register(modBus);
        HerbalMedicine.init();
        ITEMS.register(modBus);
        GeigerCounterItem.COMPONENTS.register(modBus);   // the dial's reading (#2769)
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(BodySync.TYPE, BodySync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> BodyClientState.set(msg))));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.TRAVEL) {
                e.accept(BANDAGE.get());
                e.accept(SPLINT.get());
                e.accept(GEIGER_COUNTER.get());
            }
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                HerbalMedicine.creative(e);
            }
        });
        if (ModList.get().isLoaded(FirstAidBackend.MODID)) {
            ExileBody.backend = FirstAidBackend.create();
            ExileCore.LOGGER.info("Exile Core body: part health from First Aid");
        } else {
            ExileCore.LOGGER.warn("Exile Core body: First Aid is not loaded; limbs are off, sickness still works");
        }
        NeoForge.EVENT_BUS.register(new BodyEvents());
        NeoForge.EVENT_BUS.register(new SicknessSources());
        NeoForge.EVENT_BUS.register(new EffectExposure());   // Alex's Caves' Irradiated becomes radiation sickness (#2953)
        NeoForge.EVENT_BUS.register(new MetalLoad());   // mercury and arsenic eaten (#981)
        ResonanceVisions.init();   // Resonance sickness's private hallucinations (#2421)
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent e) -> e.addListener(ExposureTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> BodyCommand.register(e.getDispatcher()));
        if (FMLEnvironment.dist == Dist.CLIENT) BodyClient.init(modBus);
    }
}
