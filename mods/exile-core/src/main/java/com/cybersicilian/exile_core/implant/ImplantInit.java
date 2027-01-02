package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile.rules.implant.Appendages;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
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
 * Registers the one implant system (design bible: Body, movement and implants): the attachment, the implant frame, the mirror (#2967), the definition table, the settings file, events and the take-off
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
            () -> AttachmentType.serializable(ImplantData::new).copyOnDeath().sync(new ImplantData.Sync()).build());

    static final Supplier<AttachmentType<Appendages>> APPENDAGES = ATTACHMENTS.register("appendages",
            () -> AttachmentType.builder(() -> Appendages.NONE)
                    .serialize(Codec.intRange(0,Appendages.MAX_BITS).xmap(Appendages::new,Appendages::bits))
                    .copyOnDeath().sync((holder, to) -> com.cybersicilian.exile_core.net.ToClient.canSync(to),
                            ByteBufCodecs.VAR_INT.map(Appendages::new,Appendages::bits)).build());

    // Body shape is visible to observers. Do not expose the private frame or socket data.
    static final Supplier<AttachmentType<LimbState>> LIMBS = ATTACHMENTS.register("limbs",
            () -> AttachmentType.builder(() -> LimbState.WHOLE)
                    .serialize(Codec.intRange(0,LimbState.MAX_BITS).xmap(LimbState::new, LimbState::bits))
                    .copyOnDeath().sync((holder, to) -> com.cybersicilian.exile_core.net.ToClient.canSync(to),
                            ByteBufCodecs.VAR_INT.map(LimbState::new,LimbState::bits)).build());

    /** Fitted once by using it (Act 9): one more socket in every CelesTech zone the chair has not yet opened (#3389). */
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
            if (e.getTabKey() != CreativeSections.APPAREL) return;
            e.accept(IMPLANT_FRAME.get());
            e.accept(MIRROR_ITEM.get());
        });
        NeoForge.EVENT_BUS.register(new ImplantEvents());
        com.cybersicilian.exile_core.character.GraftVerbs.init();
        ImplantSync.init(modBus);   // what is fitted shows on the body to everyone who sees the wearer (#2967)
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.cybersicilian.exile_core.implant.client.ImplantWornLayer.init(modBus);
        }
        if (ModList.get().isLoaded("celestech")) CelestechImplants.init();   // its implants on Core's body (#939)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ImplantTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ImplantCommand.register(e.getDispatcher()));
    }
}
