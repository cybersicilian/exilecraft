package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers the one implant system (design bible: Body, movement and implants): the attachment, Core's example
 * implants, the implant frame, the mirror (#2967), the definition table, the settings file, events and the take-off
 * command. CelesTech's implants sit in CelesTech's own zones and are scaled by Core's part health
 * ({@link CelestechImplants}).
 */
public final class ImplantInit {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);

    /**
     * Installed implants and the frame. Kept through death: an implant is surgery, part of the body, not something the
     * player carries (the respawned body is whole again, so its implants simply work at full strength).
     */
    public static final Supplier<AttachmentType<ImplantData>> IMPLANTS = ATTACHMENTS.register("implants",
            () -> AttachmentType.serializable(ImplantData::new).copyOnDeath().build());

    public static final DeferredItem<Item> OPTIC_LENS = ITEMS.registerSimpleItem("optic_lens", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> CORE_REGULATOR = ITEMS.registerSimpleItem("core_regulator", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SERVO = ITEMS.registerSimpleItem("servo", new Item.Properties().stacksTo(1));
    /** Fitted once by using it (Act 9): one more slot in every body part. */
    public static final DeferredItem<Item> IMPLANT_FRAME = ITEMS.registerSimpleItem("implant_frame", new Item.Properties().stacksTo(1));
    /** The standing mirror (#2967): read and take off implants by the part of the reflection used. */
    public static final DeferredBlock<ImplantMirrorBlock> MIRROR = BLOCKS.registerBlock("implant_mirror", ImplantMirrorBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredItem<BlockItem> MIRROR_ITEM = ITEMS.registerSimpleBlockItem(MIRROR);

    private ImplantInit() {}

    public static void init(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, ImplantSettings.SPEC, "exile_core-implants.toml");
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ImplantGameTest.class));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.COMBAT) return;
            e.accept(OPTIC_LENS.get());
            e.accept(CORE_REGULATOR.get());
            e.accept(SERVO.get());
            e.accept(IMPLANT_FRAME.get());
            e.accept(MIRROR_ITEM.get());
        });
        NeoForge.EVENT_BUS.register(new ImplantEvents());
        if (ModList.get().isLoaded("celestech")) CelestechImplants.init();   // its implants on Core's body (#939)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ImplantTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ImplantCommand.register(e.getDispatcher()));
    }
}
