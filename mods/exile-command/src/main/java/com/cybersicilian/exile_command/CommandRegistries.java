package com.cybersicilian.exile_command;

import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.post.CommandPostBlock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class CommandRegistries {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCommand.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCommand.MODID);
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
        ATTACHMENTS.register(modBus);
    }
}
