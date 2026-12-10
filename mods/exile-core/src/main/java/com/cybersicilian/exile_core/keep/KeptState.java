package com.cybersicilian.exile_core.keep;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.carry.Carrying;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * How {@link KeepsState} blocks (and other mods' types named in {@link KeepsStateTable}) keep their state on the
 * item, for every mod of the pack at once:
 * <ul>
 *   <li>Survival: a global loot modifier ({@code exile_core:keep_state}) writes the state onto the block's own item
 *   in whatever its loot table drops, so loot tables need nothing extra.</li>
 *   <li>Creative: breaking skips loot, so the break event drops the item itself, but only when it carries
 *   something (breaking a plain block in creative still just removes it).</li>
 *   <li>Placing: the state rides as vanilla {@code minecraft:block_entity_data} (plus the block entity's own item
 *   components), which {@link BlockItem} loads back into the new block entity.</li>
 *   <li>A block whose removal rewrites its state before a player's loot runs ({@link KeepsState#changedByRemoval})
 *   has it read at the break event, after every other listener, and the loot takes that reading.</li>
 * </ul>
 */
public final class KeptState {
    private KeptState() {}

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    static {
        LOOT_MODIFIERS.register("keep_state", () -> KeepStateModifier.CODEC);
    }

    /** States read at the break event for blocks their removal rewrites, taken by the loot that follows. */
    private static final Map<BlockEntity, CompoundTag> AT_BREAK = new WeakHashMap<>();

    public static void init(IEventBus modBus) {
        LOOT_MODIFIERS.register(modBus);
        NeoForge.EVENT_BUS.addListener(KeptState::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, KeptState::readAtBreak);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent e) -> e.addListener(KeepsStateTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener(KeptState::onTooltip);
    }

    /** The state that travels: everything saved except the spilled keys, or null when it matches a fresh block. */
    @Nullable
    public static CompoundTag kept(BlockEntity be, HolderLookup.Provider registries) {
        KeepsState keeps = KeepsStateTable.of(be);
        if (keeps == null) return null;
        if (be.isRemoved() && keeps.changedByRemoval()) {
            // Removal has rewritten it: only the reading taken at the break counts (none: nothing travels, no dupe).
            CompoundTag atBreak = AT_BREAK.remove(be);
            return atBreak == null || atBreak.isEmpty() ? null : atBreak;
        }
        CompoundTag tag = keeps.travelling(be, strip(be.saveCustomOnly(registries), keeps), registries);
        if (tag == null) return null;
        BlockEntity fresh = be.getType().create(be.getBlockPos(), be.getBlockState());
        boolean componentsChanged = !be.collectComponents().isEmpty();
        if (fresh != null && strip(fresh.saveCustomOnly(registries), keeps).equals(tag) && !componentsChanged) return null;
        return tag;
    }

    private static CompoundTag strip(CompoundTag tag, KeepsState keeps) {
        for (String key : keeps.spilledKeys()) tag.remove(key);
        return tag;
    }

    /** Writes a block entity's kept state onto a stack of its block's item; false if there was nothing to keep. */
    public static boolean writeTo(ItemStack stack, BlockEntity be, HolderLookup.Provider registries) {
        CompoundTag tag = kept(be, registries);
        if (tag == null) return false;
        BlockItem.setBlockEntityData(stack, be.getType(), tag);
        stack.applyComponents(be.collectComponents());
        return true;
    }

    /** The block's item carrying its state, or empty when there is nothing to keep. */
    public static ItemStack stackFor(BlockEntity be, HolderLookup.Provider registries) {
        Item item = be.getBlockState().getBlock().asItem();
        if (item == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        return writeTo(stack, be, registries) ? stack : ItemStack.EMPTY;
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getPlayer().isCreative() || !(event.getLevel() instanceof ServerLevel level)) return;
        if (Carrying.moving(event.getPlayer())) return; // lifted whole, nothing drops
        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        KeepsState keeps = be == null ? null : KeepsStateTable.of(be);
        if (keeps == null || keeps.dropsInCreative()) return;
        ItemStack stack = stackFor(be, level.registryAccess());
        if (stack.isEmpty()) return;
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }

    /** Reads the state a block's removal will rewrite, while it still stands (last, so a cancelled break reads nothing). */
    private static void readAtBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockEntity be = level.getBlockEntity(event.getPos());
        KeepsState keeps = be == null ? null : KeepsStateTable.of(be);
        if (keeps == null || !keeps.changedByRemoval()) return;
        CompoundTag tag = kept(be, level.registryAccess());
        AT_BREAK.put(be, tag == null ? new CompoundTag() : tag);
    }

    /** A carried block says so; the stump names its cells itself, so it gets no second line. */
    private static void onTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.has(DataComponents.BLOCK_ENTITY_DATA) || !(stack.getItem() instanceof BlockItem)) return;
        if (stack.has(com.cybersicilian.exile_core.crafting.CraftingRegistry.CELLS.get())) return;
        event.getToolTip().add(net.minecraft.network.chat.Component.translatable("exile_core.keeps_state.tip")
                .withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    /** Puts the kept state on the block's own item wherever a block's loot drops it. */
    static final class KeepStateModifier extends LootModifier {
        static final MapCodec<KeepStateModifier> CODEC =
                RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, KeepStateModifier::new));

        KeepStateModifier(LootItemCondition[] conditions) { super(conditions); }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            BlockEntity be = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
            KeepsState keeps = be == null ? null : KeepsStateTable.of(be);
            if (keeps == null || keeps.dropsItselfInCode()) return loot;
            Item own = be.getBlockState().getBlock().asItem();
            for (ItemStack stack : loot) {
                if (stack.is(own) && stack.getCount() == 1) {
                    writeTo(stack, be, context.getLevel().registryAccess());
                    break;
                }
            }
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
    }
}
