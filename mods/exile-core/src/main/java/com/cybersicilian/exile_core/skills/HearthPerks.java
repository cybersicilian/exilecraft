package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Optional;
import net.minecraft.core.BlockPos;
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

    /** Keep the expiry on this particular hearth, so it follows neither a replacement block nor a different world. */
    private static final String BANKED = "exile_core:bank_until";

    private HearthPerks() {}

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.chisel",
                HearthPerks::chisel);
        NeoForge.EVENT_BUS.addListener(HearthPerks::onUse);
        NeoForge.EVENT_BUS.addListener(HearthPerks::onDrops);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !ExileSkills.has(p, BANK_THE_FIRE) || !NicheActs.real(p)) return;
        Level level = p.level();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CampfireBlock) || !state.hasProperty(CampfireBlock.LIT)
                || !BuilderPlans.mayEdit(p,pos) || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.CampfireBlockEntity fire)) return;
        var fuel = fire.getPersistentData();
        long now = level.getGameTime();
        ItemStack held = p.getMainHandItem();
        if (state.getValue(CampfireBlock.LIT) && held.getItem() instanceof ShovelItem) {
            Beats.beat(p, WorkBeat.TILL, "field");
            fuel.putLong(BANKED,now+BANKED_FOR);
            fire.setChanged();
        } else if (!state.getValue(CampfireBlock.LIT) && held.isEmpty() && !state.getValue(CampfireBlock.WATERLOGGED)) {
            if (fuel.getLong(BANKED)<=now || !level.setBlock(pos,state.setValue(CampfireBlock.LIT,true),11)) return;
            fuel.remove(BANKED);
            fire.setChanged();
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
        Beats.beat(p, WorkBeat.TAP, "masonry");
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
