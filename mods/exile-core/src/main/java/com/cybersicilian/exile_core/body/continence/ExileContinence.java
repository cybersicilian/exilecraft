package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.client.ContinenceHud;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Continence, after Abiotic Factor's (part of the body system): the meter, night soil, the toilet, the Soiled effect, the HUD bar
 * and {@code /exilecontinence <fill>} for testing. Night soil closes the loop into farming: bone meal on crops, compost
 * in a composter, and the soil's nitrogen once N-P-K lands. {@link #init} is the one line ExileCore calls.
 */
public final class ExileContinence {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ExileCore.MODID);

    public static final Supplier<AttachmentType<ContinenceState>> STATE =
            ATTACHMENTS.register("continence", () -> AttachmentType.serializable(ContinenceState::new).build());

    public static final DeferredItem<NightSoilItem> NIGHT_SOIL =
            ITEMS.registerItem("night_soil", NightSoilItem::new);

    /** Fired clay, like the crock: formed on the clay table as {@link #UNFIRED_TOILET}, fired in the pit kiln. */
    public static final DeferredBlock<ToiletBlock> TOILET = BLOCKS.registerBlock("toilet", ToiletBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.8f)
                    .sound(SoundType.DECORATED_POT).noOcclusion());
    public static final DeferredItem<BlockItem> TOILET_ITEM = ITEMS.registerSimpleBlockItem(TOILET);
    static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    /** Only moves the night soil in the bowl (#1842); the count stays in the block's state. */
    public static final Supplier<net.minecraft.world.level.block.entity.BlockEntityType<ToiletBlockEntity>> TOILET_BE =
            BLOCK_ENTITIES.register("toilet", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(ToiletBlockEntity::new, TOILET.get()).build(null));
    public static final DeferredItem<Item> UNFIRED_TOILET =
            ITEMS.registerSimpleItem("unfired_toilet", new Item.Properties().stacksTo(16));

    /** Ground you can go on when there is no composter: dirt, sand and farmland by default. */
    public static final TagKey<Block> GROUND =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "latrine_ground"));

    /** After an accident: a tenth slower until you wash in water or rain (or it wears off). */
    public static final DeferredHolder<MobEffect, MobEffect> SOILED = EFFECTS.register("soiled",
            () -> new SoiledEffect().addAttributeModifier(Attributes.MOVEMENT_SPEED,
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "effect.soiled"),
                    -ContinenceEvents.CFG.soiledSlowdown(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** MobEffect's constructor is protected. */
    static final class SoiledEffect extends MobEffect {
        SoiledEffect() { super(MobEffectCategory.HARMFUL, 0x6B4A2B); }
    }

    private ExileContinence() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        EFFECTS.register(modBus);
        // pipes, funnels and hoppers take night soil out of the bottom (hoppers also through WorldlyContainerHolder)
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) -> side == null ? null
                        : new SidedInvWrapper(TOILET.get().getContainer(state, level, pos), side), TOILET.get()));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(ContinenceSync.TYPE,
                ContinenceSync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> ContinenceSync.clientFill = msg.fill())));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(NIGHT_SOIL.get());
                e.accept(UNFIRED_TOILET.get());
            }
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(TOILET_ITEM.get());
        });
        NeoForge.EVENT_BUS.register(new ContinenceEvents());
        NeoForge.EVENT_BUS.register(new LivestockNightSoil());
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("exilecontinence").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("fill", DoubleArgumentType.doubleArg(0, 1)).executes(c -> {
                            var p = c.getSource().getPlayerOrException();
                            ContinenceEvents.state(p).set(DoubleArgumentType.getDouble(c, "fill"));
                            ContinenceEvents.update(p);
                            c.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Continence %.2f", ContinenceEvents.state(p).meter().fill())), false);
                            return 1;
                        }))));
        if (FMLEnvironment.dist == Dist.CLIENT) ContinenceHud.init(modBus);
    }
}
