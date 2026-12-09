package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Perks of the hearth and the stone (#2421):
 * <ul>
 *   <li><b>Firemaking's Bank the Fire</b>: a campfire you put out with a shovel is banked; for a day after, an empty
 *       hand on it lights it again.</li>
 *   <li><b>Masonry's Slab Split</b>: a stone block you break while holding a chisel in your off hand splits into two
 *       of its slabs, when it has a slab ({@code <block>_slab}, or {@code <brick>_slab} for a plural "bricks" or
 *       "tiles" block).</li>
 * </ul>
 */
public final class HearthPerks {
    public static final String BANK_THE_FIRE = "firemaking.bank_the_fire", SLAB_SPLIT = "masonry.slab_split";
    static final long BANKED_FOR = 24000;

    /** Bank the Fire: banked campfires and when each was banked. */
    private static final Map<GlobalPos, Long> BANKED = new ConcurrentHashMap<>();

    private HearthPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HearthPerks::onUse);
        NeoForge.EVENT_BUS.addListener(HearthPerks::onDrops);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !ExileSkills.has(p, BANK_THE_FIRE) || !NicheActs.real(p)) return;
        Level level = p.level();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CampfireBlock) || !state.hasProperty(CampfireBlock.LIT)) return;
        GlobalPos at = GlobalPos.of(level.dimension(), pos.immutable());
        long now = level.getGameTime();
        ItemStack held = p.getMainHandItem();
        if (state.getValue(CampfireBlock.LIT) && held.getItem() instanceof ShovelItem) {
            BANKED.put(at, now);   // the shovel puts it out as usual; it is banked
            BANKED.values().removeIf(t -> now - t > BANKED_FOR);
        } else if (!state.getValue(CampfireBlock.LIT) && held.isEmpty() && !state.getValue(CampfireBlock.WATERLOGGED)) {
            Long banked = BANKED.remove(at);
            if (banked == null || now - banked > BANKED_FOR) return;
            level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), 11);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !e.getState().is(BlockTags.MINEABLE_WITH_PICKAXE)
                || !chisel(p.getOffhandItem()) || !ExileSkills.has(p, SLAB_SPLIT) || !NicheActs.real(p)) return;
        Optional<Item> slab = slabOf(BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()));
        if (slab.isEmpty() || e.getState().is(Tags.Blocks.ORES)) return;
        BlockPos pos = e.getPos();
        e.getDrops().clear();
        e.getDrops().add(new ItemEntity(e.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(slab.get(), 2)));
    }

    static boolean chisel(ItemStack s) {
        return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("chisel");
    }

    /** The slab of a full block, by the usual naming: stone_slab, stone_brick_slab for stone_bricks. */
    static Optional<Item> slabOf(ResourceLocation block) {
        String path = block.getPath();
        String base = path.endsWith("bricks") || path.endsWith("tiles") ? path.substring(0, path.length() - 1) : path;
        for (String name : new String[] {base + "_slab", path + "_slab"}) {
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(block.getNamespace(), name));
            if (item.isPresent()) return item;
        }
        return Optional.empty();
    }
}
