package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Encode from the Ledger without squeezing the recipe through the terminal's nine ghost slots. */
public final class AssemblyEncoder {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredItem<Item> PATTERN = ITEMS.register("assembly_pattern",
            () -> PatternDetailsHelper.encodedPatternItemBuilder(AssemblyPattern::new).build());

    private AssemblyEncoder() {}

    record Encode(int menu, ResourceLocation recipe) implements CustomPacketPayload {
        static final Type<Encode> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "encode_assembly"));
        static final StreamCodec<FriendlyByteBuf, Encode> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Encode::menu, ResourceLocation.STREAM_CODEC, Encode::recipe, Encode::new);
        @Override public Type<Encode> type() { return TYPE; }
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1")
                .playToServer(Encode.TYPE, Encode.CODEC, (request, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) encode(player, request);
                })));
    }

    private static void encode(ServerPlayer player, Encode request) {
        if (!(player.containerMenu instanceof PatternEncodingTermMenu menu) || menu.containerId != request.menu()
                || !menu.stillValid(player) || player.isSpectator()) return;
        var node = menu.getGridNode();
        if (node == null || !node.isActive()) return;
        Slot output = menu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst();
        if (output.hasItem()) {
            player.displayClientMessage(Component.translatable("exile_core.assembly_pattern.occupied"), true);
            return;
        }
        var level = player.serverLevel();
        var holder = level.getRecipeManager().byKey(request.recipe()).orElse(null);
        var grid = node.getGrid();
        var stock = grid.getStorageService().getCachedInventory();
        var pattern = pattern(level, holder, key -> {
            long stored = stock.get(key);
            return stored > 0 ? stored : grid.getCraftingService().isCraftable(key) ? 0 : -1;
        });
        if (pattern.isEmpty()) {
            player.displayClientMessage(Component.translatable("exile_core.assembly_pattern.unavailable"), true);
            return;
        }
        menu.refillBlank();
        Slot blank = menu.getSlots(SlotSemantics.BLANK_PATTERN).getFirst();
        if (!AEItems.BLANK_PATTERN.is(blank.getItem())) {
            player.displayClientMessage(Component.translatable("exile_core.assembly_pattern.blank"), true);
            return;
        }
        blank.set(blank.getItem().copyWithCount(blank.getItem().getCount() - 1));
        output.set(pattern);
        menu.broadcastChanges();
    }

    /** Choose one exact stock variant per ingredient, preferring stored, then craftable, then registry order. */
    static ItemStack pattern(Level level, RecipeHolder<?> holder, ToLongFunction<AEItemKey> rank) {
        if (!AssemblyPattern.supports(holder)) return ItemStack.EMPTY;
        var recipe = (GridShapedRecipe) holder.value();
        List<ItemStack> cells = new ArrayList<>();
        for (var part : recipe.getIngredients()) {
            ItemStack chosen = ItemStack.EMPTY;
            long best = Long.MIN_VALUE;
            if (!part.isEmpty()) {
                for (var candidate : part.getItems()) {
                    if (candidate.isEmpty() || !part.test(candidate)) continue;
                    long score = rank.applyAsLong(AEItemKey.of(candidate));
                    if (score > best) {
                        best = score;
                        chosen = candidate.copyWithCount(1);
                    }
                }
                if (chosen.isEmpty()) return ItemStack.EMPTY;
            }
            cells.add(chosen);
        }
        var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), cells);
        if (!recipe.matches(input, level)) return ItemStack.EMPTY;
        var result = recipe.assemble(input, level.registryAccess());
        if (result.isEmpty()) return ItemStack.EMPTY;
        ItemStack encoded = new ItemStack(PATTERN.get());
        encoded.set(AEComponents.ENCODED_CRAFTING_PATTERN,
                new EncodedCraftingPattern(List.copyOf(cells), result, holder.id(), false, false));
        // Require the same decoder used by providers and persisted jobs to accept it before spending a blank.
        return PatternDetailsHelper.decodePattern(encoded, level) instanceof AssemblyPattern ? encoded : ItemStack.EMPTY;
    }
}
