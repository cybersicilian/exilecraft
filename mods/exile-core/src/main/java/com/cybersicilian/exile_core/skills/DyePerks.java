package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Dyeing by colour name (#1819, #1821). A thing is dyeable when its id names a colour and the same id with another
 * colour exists ({@code red_wool} to {@code blue_wool}, {@code white_stained_glass_pane}, a mod's own
 * {@code <colour>_tiles}); a few undyed bases (terracotta, glass, glass pane, candle) take a colour too.
 * <ul>
 *   <li><b>Dyeing's Dip</b>: sneak-use a water cauldron (the dye vat) holding a dyeable stack, with a dye in the off
 *       hand: the whole stack takes the colour, one dye for every {@link #PER_DYE} items, and the vat loses a level.</li>
 *   <li><b>Tailoring's Dye Vats</b>: sneak-use a dyeable block in the world with a dye in hand and it takes the colour
 *       where it stands, one dye a block. Blocks that keep a block entity (beds, banners, boxes) are left alone.</li>
 * </ul>
 */
public final class DyePerks {
    public static final String DIP = "dyeing.dip", DYE_VATS = "tailoring.dye_vats";
    static final int PER_DYE = 8;
    /** Vanilla's undyed bases and the stem their dyed kin share. */
    static final Map<String, String> UNDYED = Map.of("terracotta", "terracotta", "glass", "stained_glass",
            "glass_pane", "stained_glass_pane", "candle", "candle");

    private DyePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DyePerks::onUseBlock);
    }

    static @Nullable DyeColor dyeOf(ItemStack s) {
        return s.getItem() instanceof DyeItem d ? d.getDyeColor() : null;
    }

    /** The id of {@code id} in {@code colour}, when it names a colour (or is an undyed base) and that id exists. */
    static Optional<ResourceLocation> recoloured(ResourceLocation id, DyeColor colour, java.util.function.Predicate<ResourceLocation> exists) {
        String path = id.getPath(), stem = null;
        int longest = 0;
        for (DyeColor c : DyeColor.values()) {
            String prefix = c.getName() + "_";
            if (path.startsWith(prefix) && prefix.length() > longest) {
                longest = prefix.length();
                stem = path.substring(longest);
            }
        }
        if (stem == null && id.getNamespace().equals("minecraft")) stem = UNDYED.get(path);
        if (stem == null) return Optional.empty();
        ResourceLocation to = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), colour.getName() + "_" + stem);
        return to.equals(id) || !exists.test(to) ? Optional.empty() : Optional.of(to);
    }

    static Optional<Item> recoloured(Item item, DyeColor colour) {
        return recoloured(BuiltInRegistries.ITEM.getKey(item), colour, BuiltInRegistries.ITEM::containsKey).map(BuiltInRegistries.ITEM::get);
    }

    static Optional<Block> recoloured(Block block, DyeColor colour) {
        return recoloured(BuiltInRegistries.BLOCK.getKey(block), colour, BuiltInRegistries.BLOCK::containsKey).map(BuiltInRegistries.BLOCK::get);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !NicheActs.real(p)) return;
        BlockPos pos = e.getPos();
        BlockState state = p.level().getBlockState(pos);
        if (state.is(Blocks.WATER_CAULDRON)) {
            if (dip(p, pos, state)) done(e, p, pos);
        } else if (inPlace(p, pos, state)) {
            done(e, p, pos);
        }
    }

    private static void done(PlayerInteractEvent.RightClickBlock e, ServerPlayer p, BlockPos pos) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        p.level().playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    /** Dip: the stack in hand takes the off hand's colour in the vat. */
    private static boolean dip(ServerPlayer p, BlockPos pos, BlockState vat) {
        ItemStack stack = p.getMainHandItem(), dye = p.getOffhandItem();
        DyeColor colour = dyeOf(dye);
        if (colour == null || stack.isEmpty() || !ExileSkills.has(p, DIP)) return false;
        Optional<Item> to = recoloured(stack.getItem(), colour);
        int cost = (stack.getCount() + PER_DYE - 1) / PER_DYE;
        if (to.isEmpty() || dye.getCount() < cost) return false;
        p.setItemInHand(InteractionHand.MAIN_HAND, stack.transmuteCopy(to.get(), stack.getCount()));
        if (!p.getAbilities().instabuild) dye.shrink(cost);
        LayeredCauldronBlock.lowerFillLevel(vat, p.level(), pos);
        return true;
    }

    /** Dye Vats: the block takes the colour of the dye in hand where it stands. */
    private static boolean inPlace(ServerPlayer p, BlockPos pos, BlockState state) {
        ItemStack dye = p.getMainHandItem();
        DyeColor colour = dyeOf(dye);
        if (colour == null || state.hasBlockEntity() || !ExileSkills.has(p, DYE_VATS)) return false;
        Optional<Block> to = recoloured(state.getBlock(), colour);
        if (to.isEmpty()) return false;
        p.level().setBlock(pos, to.get().withPropertiesOf(state), Block.UPDATE_ALL);
        if (!p.getAbilities().instabuild) dye.shrink(1);
        return true;
    }
}
