package com.cybersicilian.exile_command;

import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.post.AlarmBellBlock;
import com.cybersicilian.exile_command.post.AlarmBellBlockEntity;
import com.cybersicilian.exile_command.post.CommandPostBlock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class CommandRegistries {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCommand.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCommand.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCommand.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ExileCommand.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCommand.MODID);

    /** The whole unit contract: a mob in this tag can be ordered from a post. */
    public static final TagKey<EntityType<?>> COMMANDABLE = TagKey.create(Registries.ENTITY_TYPE, ExileCommand.id("commandable"));
    /** Blocks a post sees through: glass, panes, bars. */
    public static final TagKey<Block> SEE_THROUGH = TagKey.create(Registries.BLOCK, ExileCommand.id("see_through"));

    public static final DeferredBlock<CommandPostBlock> COMMAND_POST = BLOCKS.register("command_post",
            () -> new CommandPostBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F)
                    .sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> COMMAND_POST_ITEM =
            ITEMS.register("command_post", () -> new BlockItem(COMMAND_POST.get(), new Item.Properties()));

    /**
     * The spotter's glass (#2983, Act 8; the Starfall Muster's drop): fitted to a command post, its view can mark a spot
     * that every fire control in range shells.
     */
    public static final DeferredItem<Item> SPOTTERS_GLASS = ITEMS.register("spotters_glass",
            () -> new Item(new Item.Properties().stacksTo(1)));

    /** How far the alarm bell's toll carries (blocks): across a town. */
    public static final float TOLL_RANGE = 96;
    /** The alarm bell (#1922): hung on a wall, rung by hand, arrow, wire or a guard, it calls the town to arms. */
    public static final DeferredBlock<AlarmBellBlock> ALARM_BELL = BLOCKS.register("alarm_bell",
            () -> new AlarmBellBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F)
                    .sound(SoundType.LANTERN).requiresCorrectToolForDrops().noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> ALARM_BELL_ITEM =
            ITEMS.register("alarm_bell", () -> new BlockItem(ALARM_BELL.get(), new Item.Properties()));
    /** The alarm bell's swing as it tolls. */
    public static final Supplier<BlockEntityType<AlarmBellBlockEntity>> ALARM_BELL_BE = BLOCK_ENTITIES.register("alarm_bell",
            () -> BlockEntityType.Builder.of(AlarmBellBlockEntity::new, ALARM_BELL.get()).build(null));
    /**
     * The alarm bell's toll, heard across a town ({@link #TOLL_RANGE} blocks). Its own sound, not the village bell's, so
     * an alarm never counts toward the Long Toll that summons an invasion.
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> ALARM_BELL_RING = SOUNDS.register("block.alarm_bell.ring",
            () -> SoundEvent.createFixedRangeEvent(ExileCommand.id("block.alarm_bell.ring"), TOLL_RANGE));
    /** A unit's standing order; saved with the mob, absent when it follows its own routine. */
    public static final Supplier<AttachmentType<Order>> ORDER = ATTACHMENTS.register("order",
            () -> AttachmentType.builder(() -> Order.hold(net.minecraft.core.BlockPos.ZERO)).serialize(Order.CODEC).build());

    /** A unit's role once a commander has set one; absent means the data default ({@code role.RoleDefaults}). */
    public static final Supplier<AttachmentType<com.cybersicilian.exile_command.role.RoleKind>> ROLE = ATTACHMENTS.register("role",
            () -> AttachmentType.builder(() -> com.cybersicilian.exile_command.role.RoleKind.CIVILIAN)
                    .serialize(com.cybersicilian.exile_command.role.RoleKind.CODEC).build());
    /** The station a worker was given (role WORKER, a WORK order); absent for every other unit. */
    public static final Supplier<AttachmentType<net.minecraft.core.BlockPos>> STATION = ATTACHMENTS.register("station",
            () -> AttachmentType.builder(() -> net.minecraft.core.BlockPos.ZERO).serialize(net.minecraft.core.BlockPos.CODEC).build());
    /** What a unit is doing now, for the roster; not saved. */
    public static final Supplier<AttachmentType<com.cybersicilian.exile_command.role.Task>> TASK = ATTACHMENTS.register("task",
            () -> AttachmentType.builder(() -> com.cybersicilian.exile_command.role.Task.IDLE).build());

    private CommandRegistries() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        ATTACHMENTS.register(modBus);
        com.cybersicilian.exile_command.role.growth.Settlements.register(modBus); // settlements laid out at generation (#131)
    }
}
