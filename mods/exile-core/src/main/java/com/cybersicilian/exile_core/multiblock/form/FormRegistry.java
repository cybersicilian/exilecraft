package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.InfoPanelBlock;
import com.cybersicilian.exile_core.multiblock.panel.InfoPanelEntity;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Forming's registrations (#2298): the part and master blocks (no items: they only ever stand in a formed machine),
 * their block entities, the {@code form} table, the strike and the client renderer.
 */
public final class FormRegistry {
    private FormRegistry() {}

    /** The tools every {@code "form"} block defaults to: any hammer (docs/multiblocks.md). */
    public static final TagKey<Item> FORMING_HAMMERS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "forming_hammers"));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<FormedPartBlock> PART = BLOCKS.registerBlock("formed_part", FormedPartBlock::new, props());
    public static final DeferredBlock<FormedMasterBlock> MASTER = BLOCKS.registerBlock("formed_master", FormedMasterBlock::new, props());

    public static final DeferredBlock<FrameSocket> SOCKET = BLOCKS.registerBlock("fitted_machine_frame", FrameSocket::new, props());

    // Grade is the actual placed item and block. Breaking or picking a remote
    // display must return exactly its paid tier, even after unloading the chunk.
    private static final java.util.Map<PanelGrade,DeferredBlock<InfoPanelBlock>> PANELS =
            new java.util.EnumMap<>(PanelGrade.class);
    static {
        for (var grade : PanelGrade.values()) {
            PANELS.put(grade, BLOCKS.registerBlock(grade.item(FrameSocket.Role.PANEL), InfoPanelBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f,4.0f)
                            .sound(grade==PanelGrade.PRIMITIVE ? SoundType.WOOD : SoundType.COPPER)
                            .noOcclusion().pushReaction(PushReaction.BLOCK)));
        }
    }
    static DeferredBlock<InfoPanelBlock> info(PanelGrade grade) { return PANELS.get(grade); }
    public static final DeferredBlock<InfoPanelBlock> INFO = info(PanelGrade.BRASS);
    public static final Supplier<BlockEntityType<InfoPanelEntity>> INFO_BE = BLOCK_ENTITIES.register("operator_panel",
            () -> BlockEntityType.Builder.of(InfoPanelEntity::new,
                    PANELS.values().stream().map(DeferredBlock::get).toArray(InfoPanelBlock[]::new)).build(null));

    public static final Supplier<BlockEntityType<FormedPartBlockEntity>> PART_BE = BLOCK_ENTITIES.register("formed_part",
            () -> BlockEntityType.Builder.of(FormedPartBlockEntity::new, MachineFrame.hosts()).build(null));
    public static final Supplier<BlockEntityType<FormedMasterBlockEntity>> MASTER_BE = BLOCK_ENTITIES.register("formed_master",
            () -> BlockEntityType.Builder.of(FormedMasterBlockEntity::new, MASTER.get()).build(null));

    /** Digs like the block it was (FormedBlock); these are the fallbacks. Pistons can't split a machine. */
    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.STONE)
                .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK);
    }

    public static void init(IEventBus modBus) {
        WorkingParts.init(modBus);
        MachineFrame.init(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(FormTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener(FormEvents::onRightClickBlock);
        com.cybersicilian.exile_core.cue.Tells.source(FormService::tellAt);   // formed parts tell at rest (#2624)
        com.cybersicilian.exile_core.multiblock.panel.MachinePanels.init(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.multiblock.form.client.FormClient.init(modBus);
    }
}
