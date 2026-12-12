package com.cybersicilian.exile.compat.minetorio;

import com.projectreddog.minetorio.logistics.LogisticRole;
import com.projectreddog.minetorio.registry.ModBlocks;
import com.projectreddog.minetorio.storage.ChestBlockEntity;
import com.projectreddog.minetorio.storage.LimitedItemHandler;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * A Create depot or weighted ejector standing in for one of MineTorio's cut logistic chests (#2369, #3399). MineTorio
 * types its whole bot network on {@link ChestBlockEntity}: the roboport lists chests in range, robots resolve their
 * source and destination by position. This is an unplaced chest entity at the depot's position, built on the cut
 * passive-provider or requester chest's state (MineTorio's constructor reads its slot count from a chest block, and the
 * state gives {@link #role()}), whose items are the depot's held stack ({@link HeldStack}).
 *
 * <p>An unfiltered depot <b>provides</b> what sits on it. A depot with a filtered Create funnel taking from it
 * <b>requests</b> one stack of the funnel's filter item: robots top it up and the funnel carries it on to the line
 * ({@link DepotEnds#read}). One request slot; expected deliveries are kept here, in memory (a reload forgets robots in
 * flight, which then deliver a little over the stack). {@link DepotEnds} keeps one instance per position, so overlapping
 * roboports list it once, and a role change or a broken depot retires it ({@link #isRemoved()}).
 */
public final class DepotEnd extends ChestBlockEntity {
    private final LogisticRole role;
    private final ItemStack request;
    private final HeldStack held;
    private final LimitedItemHandler automation;
    private int expected;
    private boolean retired;

    DepotEnd(ServerLevel level, BlockPos pos, ItemStack request) {
        super(pos.immutable(), (request.isEmpty() ? ModBlocks.LOGISTIC_CHEST_PASSIVE_PROVIDER : ModBlocks.LOGISTIC_CHEST_REQUESTER)
                .get().defaultBlockState());
        this.role = request.isEmpty() ? LogisticRole.PROVIDER : LogisticRole.REQUESTER;
        this.request = request.isEmpty() ? ItemStack.EMPTY : request.copyWithCount(1);
        this.held = new HeldStack(level, pos.immutable());
        this.automation = new LimitedItemHandler(held, () -> 1);
        setLevel(level);
    }

    /** Whether this end still says what the depot at its position says. */
    boolean matches(ItemStack wanted) {
        return wanted.isEmpty() ? role == LogisticRole.PROVIDER : ItemStack.isSameItemSameComponents(request, wanted);
    }

    void retire() {
        retired = true;
    }

    // --- what the network reads ---

    @Override
    public LogisticRole role() {
        return role;
    }

    @Override
    public boolean isRemoved() {
        return retired || !(getLevel() instanceof ServerLevel level) || !DepotEnds.isDepot(level, getBlockPos());
    }

    @Override
    public IItemHandlerModifiable menuItems() {
        return held;
    }

    @Override
    public LimitedItemHandler automationItems() {
        return automation;
    }

    @Override
    public int slotLimit() {
        return 1;
    }

    @Override
    public int count(ItemStack item) {
        ItemStack on = held.getStackInSlot(0);
        return ItemStack.isSameItemSameComponents(on, item) ? on.getCount() : 0;
    }

    @Override
    public int plainCount(Item item) {
        ItemStack on = held.getStackInSlot(0);
        return on.is(item) && on.getComponentsPatch().isEmpty() ? on.getCount() : 0;
    }

    @Override
    public List<ItemStack> takeContents() {
        ItemStack on = held.getStackInSlot(0).copy();
        held.setStackInSlot(0, ItemStack.EMPTY);
        return List.of(on);
    }

    // --- one request slot: the funnel's filter item, one stack ---

    @Override
    public ItemStack request() {
        return request;
    }

    @Override
    public int requestCount() {
        return request.isEmpty() ? 0 : request.getMaxStackSize();
    }

    @Override
    public ItemStack request(int slot) {
        return slot == 0 ? request() : ItemStack.EMPTY;
    }

    @Override
    public int requestCount(int slot) {
        return slot == 0 ? requestCount() : 0;
    }

    @Override
    public int requestsUsed() {
        return request.isEmpty() ? 0 : 1;
    }

    @Override
    public int requestFor(ItemStack item) {
        return !request.isEmpty() && ItemStack.isSameItemSameComponents(request, item) ? 0 : -1;
    }

    @Override
    public int requestRoom(ItemStack item) {
        return item.isEmpty() ? 64 : item.getMaxStackSize();
    }

    @Override
    public int expected(int slot) {
        return slot == 0 ? expected : 0;
    }

    @Override
    public void expect(ItemStack item, int change) {
        if (requestFor(item) == 0) expected = Math.max(0, expected + change);
    }

    @Override
    public boolean trashesUnrequested() {
        return false;
    }

    /** The request is the funnel's filter, not a circuit's; settings live on the funnel. */
    @Override
    public void requestsFromWires(ServerLevel server) {
    }

    @Override
    public ItemStack filter() {
        return ItemStack.EMPTY;
    }

    /** Never placed, so there is no chunk to mark and no comparator to wake. */
    @Override
    public void setChanged() {
    }
}
