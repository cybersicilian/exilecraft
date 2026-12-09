package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/**
 * Tidying's Dust Off (#2421): standing in your own home ({@link Houses#inHome}), an item you pick up flies to a
 * container in the home within 8 blocks that already holds its kind, as much as fits; the rest comes to your hand.
 */
public final class TidyPerks {
    public static final String DUST_OFF = "tidying.dust_off";
    static final int REACH = 8;

    private TidyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TidyPerks::onPickup);
    }

    private static void onPickup(ItemEntityPickupEvent.Pre e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !Houses.inHome(p, p.blockPosition())
                || !ExileSkills.has(p, DUST_OFF)) return;
        ItemEntity item = e.getItemEntity();
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) return;
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-REACH, -REACH / 2, -REACH), at.offset(REACH, REACH / 2, REACH))) {
            if (!(p.level().getBlockEntity(q) instanceof Container box) || !holds(box, stack) || !Houses.inHome(p, q)) continue;
            ItemStack left = HopperBlockEntity.addItem(null, box, stack.copy(), null);
            if (left.getCount() == stack.getCount()) continue;
            p.serverLevel().sendParticles(ParticleTypes.CLOUD, q.getX() + 0.5, q.getY() + 1.1, q.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0);
            if (left.isEmpty()) {
                item.discard();
                e.setCanPickup(TriState.FALSE);
                return;
            }
            stack = left;
            item.setItem(left);
        }
    }

    private static boolean holds(Container box, ItemStack stack) {
        for (int i = 0; i < box.getContainerSize(); i++) {
            if (ItemStack.isSameItemSameComponents(box.getItem(i), stack)) return true;
        }
        return false;
    }
}
