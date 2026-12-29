package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile.rules.StackSpread;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.GridPlacement;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Hold Use to paint a pattern. Only release commits it. Keep vanilla taps, side uses and inlay purchases. */
final class GridDrag {
    @Nullable private static GridDrag active;
    private final CraftingStumpBlockEntity grid;
    private final BlockHitResult start;
    private final ItemStack held;
    private final int slot;
    private final boolean sneak;
    private long cells;
    private int limit;
    private boolean adjusted;
    private StackSpread spread = StackSpread.NONE;

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, GridDrag::use);
        bus.addListener(EventPriority.LOWEST, GridDrag::scroll);
        bus.addListener((ClientTickEvent.Post e) -> update(true));
        // Hit results change between ticks, especially when sweeping the small cells on a 6x6.
        bus.addListener((RenderFrameEvent.Post e) -> update(false));
        bus.addListener(GridCounts::hud);
    }

    @Nullable
    static BlockHitResult top(Minecraft mc) {
        return mc.screen == null && mc.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP ? hit : null;
    }

    static int cell(CraftingStumpBlockEntity grid, @Nullable BlockHitResult hit) {
        if (hit == null || !hit.getBlockPos().equals(grid.getBlockPos())) return -1;
        int[] rc = CraftingStumpBlock.cellAt(grid.getBlockState(), grid.getBlockPos(), hit.getLocation());
        return rc == null ? -1 : rc[0] * grid.size() + rc[1];
    }

    private GridDrag(Minecraft mc, CraftingStumpBlockEntity grid, BlockHitResult hit, int first) {
        this.grid = grid;
        start = hit;
        held = mc.player.getMainHandItem().copy();
        slot = mc.player.getInventory().selected;
        sneak = mc.player.isShiftKeyDown();
        limit = sneak ? StackSpread.EVEN : 1;
        visit(first);
    }

    private static void use(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || e.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (active == null) {
            BlockHitResult hit = top(mc);
            if (hit == null || mc.player == null || mc.level == null || mc.player.isSpectator()
                    || !mc.options.keyUse.isDown() || mc.player.getMainHandItem().getCount() < 2
                    || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof CraftingStumpBlockEntity grid)) return;
            int first = cell(grid, hit);
            if (first < 0 || GridPlacement.room(grid, mc.player.getMainHandItem(), first) == 0) return;
            active = new GridDrag(mc, grid, hit, first);
        }
        // Suppress the normal four-tick repeat, including while passing a locked cell or the rim.
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    private void visit(int i) {
        if (i >= 0 && Long.bitCount(cells) < held.getCount() && GridPlacement.room(grid, held, i) > 0)
            cells |= 1L << i;
        spread = GridPlacement.plan(grid, held, cells, limit);
    }

    private static void scroll(InputEvent.MouseScrollingEvent e) {
        GridDrag drag = active;
        if (drag == null || e.getScrollDeltaY() == 0 || !Minecraft.getInstance().options.keyUse.isDown()) return;
        e.setCanceled(true);
        int max = drag.held.getCount() / Long.bitCount(drag.cells);
        int step = e.getScrollDeltaY() > 0 ? 1 : -1;
        drag.limit = Math.clamp(drag.spread.each() + step, 1, max);
        drag.adjusted = true;
        drag.visit(-1);
    }

    private static void update(boolean tick) {
        GridDrag drag = active;
        if (drag == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || !mc.isWindowActive()
                || mc.player.isSpectator() || !mc.player.isAlive() || drag.grid.isRemoved()
                || mc.level != drag.grid.getLevel() || mc.player.getInventory().selected != drag.slot
                || !ItemStack.matches(mc.player.getMainHandItem(), drag.held)) {
            active = null;
            mc.options.keyUse.setDown(false);
            return;
        }
        int i = cell(drag.grid, top(mc));
        boolean down = mc.options.keyUse.isDown();
        if (down && (tick || (i >= 0 && (drag.cells & (1L << i)) == 0))) drag.visit(i);
        if (down) return;
        active = null;
        if (i < 0 || mc.gameMode == null) return;
        drag.visit(i);
        if (drag.spread.used() == 0) return;
        if (!drag.adjusted && Long.bitCount(drag.cells) == 1 && drag.sneak == mc.player.isShiftKeyDown()) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, drag.start);
        } else {
            PacketDistributor.sendToServer(new GridPlacement(drag.grid.getBlockPos(), drag.slot,
                    BuiltInRegistries.ITEM.getKey(drag.held.getItem()), drag.cells, drag.spread.each()));
        }
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    @Nullable
    static GridDrag on(CraftingStumpBlockEntity grid) {
        return active != null && active.grid == grid ? active : null;
    }

    ItemStack held() { return held; }
    int left() { return held.getCount() - spread.used(); }
    int add(int i) {
        return (cells & (1L << i)) == 0 ? 0 : spread.amount(i, GridPlacement.room(grid, held, i));
    }
}
