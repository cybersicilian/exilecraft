package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HomeChests;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Your own crafting grid, for whichever menu hosts the inventory: 3x3 at most ({@link CraftGrid#HAND_MAX}), its
 * top-left {@code ring x ring} cells usable. It starts shut (ring 0, Ian 2026-12-02): Construction's carpentry perks
 * open and grow it ({@link #GRANT}), and until then the crafting stump is the only bench. It
 * makes what vanilla's grids make, by the same station rule ({@link StationAssignments#forOwnGrid}), and takes time
 * to: the work starts by itself once a recipe lies in the grid, and the result can be taken when it is done
 * ({@link CraftGrid#handTicks}; a shift-click makes one, not a stack's worth at once). The host adds
 * {@link #dataSlots()}, calls {@link #tick()} on the server each tick (from {@code broadcastChanges}), {@link #update}
 * from {@code slotsChanged} and {@link #removed} when it closes.
 */
public final class HandGrid {
    public static final int SIZE = 3;
    /** The perk grant that opens and grows your own grid (skills table, Construction's carpentry). */
    public static final String GRANT = "hand_grid.ring";

    private final AbstractContainerMenu menu;
    private final Player player;
    private int batchDepth;
    private int pendingResult = -1;
    private final CraftingContainer craft;
    private final ResultContainer result = new ResultContainer();
    private final DataSlot ring = DataSlot.standalone();
    /** Ticks worked on the current result, and the ticks it needs (0 when there is no result). */
    private final DataSlot worked = DataSlot.standalone(), needed = DataSlot.standalone();

    public HandGrid(AbstractContainerMenu menu, Player player) {
        this.menu = menu;
        this.player = player;
        this.craft = new TransientCraftingContainer(menu, SIZE, SIZE);
        ring.set(CraftGrid.HAND_START);
    }

    /** The ring and the work, computed on the server and synced to the client's screen. */
    public List<DataSlot> dataSlots() { return List.of(ring, worked, needed); }

    public int ringNow() { return ring.get(); }

    /** How far the work on the result is, 0 to 1 (1 with nothing to make). */
    public float progress() {
        return needed.get() <= 0 ? 1 : Math.min(1, worked.get() / (float) needed.get());
    }

    public boolean ready() { return worked.get() >= needed.get(); }

    /** Ticks the current result still needs, and needs in all (both 0 with nothing to make). */
    public int ticksLeft() { return Math.max(0, needed.get() - worked.get()); }

    public int ticksNeeded() { return needed.get(); }

    /** A menu that hosts your own grid, for the screens' controls and work indicators. */
    public interface Host {
        HandGrid handGrid();

        /** The grid's result slot. */
        Slot handResult();

        /** The grid's nine cells, top-left first. */
        List<Slot> handCells();
    }

    /** Each server tick: the ring from the perks taken, and a tick more of work on the result. */
    public void tick() {
        if (!(player instanceof ServerPlayer sp)) return;
        ring.set(CraftGrid.handRing(ExileSkills.granted(sp, GRANT)));
        if (worked.get() < needed.get()) worked.set(worked.get() + 1);
    }

    /** The result: taken only when the work is done; shut with the grid. */
    public ResultSlot resultSlot(int x, int y) {
        return new ResultSlot(player, craft, result, 0, x, y) {
            @Override
            public boolean isActive() { return ring.get() > 0; }

            @Override
            public boolean mayPickup(Player p) { return ready() && super.mayPickup(p); }

            @Override
            public void onTake(Player p, ItemStack stack) {
                batch(() -> {
                    if (!(p instanceof ServerPlayer sp) || !HomeChests.draws(sp, sp.blockPosition())) {
                        super.onTake(p, stack);
                        return;
                    }
                    var before = new java.util.ArrayList<ItemStack>(craft.getContainerSize());
                    for (int i = 0; i < craft.getContainerSize(); i++) before.add(craft.getItem(i).copy());
                    super.onTake(p, stack);
                    HomeChests.refill(sp, craft, before);
                });
                worked.set(0);   // the next one is worked from the start, even when it is the same thing
            }
        };
    }

    /** Cell (r, c), usable inside the ring and while {@code shut} is false. */
    public Slot cell(int r, int c, int x, int y, BooleanSupplier shut) {
        int cellRing = CraftGrid.ringOf(r, c);
        return new Slot(craft, r * SIZE + c, x, y) {
            @Override
            public boolean isActive() { return cellRing <= ring.get(); }

            @Override
            public boolean mayPlace(ItemStack stack) { return isActive() && !shut.getAsBoolean(); }
        };
    }

    public boolean owns(Container container) { return container == craft; }

    public boolean isResult(Slot slot) { return slot.container == result; }

    /**
     * Drag release and taking a result each write several cells, including remainders. Finish the outer operation
     * before matching so no partial pattern starts work or changes the client's menu state id.
     */
    public void batch(Runnable change) {
        batchDepth++;
        try {
            change.run();
        } finally {
            if (--batchDepth == 0 && pendingResult >= 0) {
                int index = pendingResult;
                pendingResult = -1;
                update(index);
            }
        }
    }

    /** Recomputes the result and sends it to the client, the result being the host's slot {@code resultIndex}. */
    public void update(int resultIndex) {
        if (!(player.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return;
        if (batchDepth > 0) {
            pendingResult = resultIndex;
            return;
        }
        CraftingInput input = craft.asCraftInput();
        Optional<RecipeHolder<CraftingRecipe>> found = StationAssignments.INSTANCE.forOwnGrid(level, input);
        ItemStack out = ItemStack.EMPTY;
        if (found.isPresent() && result.setRecipeUsed(level, sp, found.get())) {
            ItemStack made = found.get().value().assemble(input, level.registryAccess());
            if (made.isItemEnabled(level.enabledFeatures())) out = made;
        }
        // A take can already have emptied the output. Clear its timer even when there's nothing new to send.
        boolean changed = !ItemStack.matches(out, result.getItem(0));
        if (changed || out.isEmpty()) {
            worked.set(0);
            needed.set(out.isEmpty() ? 0 : CraftGrid.handTicks(StationAssignments.ingredients(found.orElseThrow())));
        }
        if (!changed) return;   // the normal menu sync still corrects any mispredicted click
        result.setItem(0, out);
        menu.setRemoteSlot(resultIndex, out);
        sp.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), resultIndex, out));
    }

    /** The menu closed: the grid's things go back to you, or fall if you're gone (vanilla's clearContainer). */
    public void removed(Player p) {
        if (p.level().isClientSide) return;   // the screen may come back (the Ledger closing): the result is the server's to clear
        result.clearContent();
        boolean gone = !p.isAlive() || p instanceof ServerPlayer sp && sp.hasDisconnected();
        for (int i = 0; i < craft.getContainerSize(); i++) {
            ItemStack stack = craft.removeItemNoUpdate(i);
            if (stack.isEmpty()) continue;
            if (gone) p.drop(stack, false);
            else p.getInventory().placeItemBackInInventory(stack);
        }
    }
}
