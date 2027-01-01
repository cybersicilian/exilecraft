package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.storage.StockpileCounter;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileWatcher;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The storehouse's brain (design bible: Storage, Multiblocks): while its structure is formed, the interior floor is a
 * stockpile in the one stockpile system ({@link StockpileData#addFixed}), so {@code ExileServices.stockpiles()} sees,
 * takes from and puts into it like any other; its density is the definition's {@code per_cell} plus the addons'. When
 * the structure breaks the stockpile is forgotten and the blocks piled in it stay where they are.
 */
@KeepsState.Exempt("The storehouse keeps its stockpile in the world (StockpileData) and its shape is re-read from the structure; nothing travels on its item.")
public final class StorehouseControllerBlockEntity extends MultiblockControllerBlockEntity implements Moves, PanelHost.SignalSource {
    public static final int BELL = 0, FILL = 1;
    public static final ResourceLocation DEFINITION = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "storehouse");

    private final PartState parts = new PartState(2);

    public StorehouseControllerBlockEntity(BlockPos pos, BlockState state) {
        super(StorehouseRegistry.CONTROLLER_BE.get(), pos, state, DEFINITION);
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        frameSite().close();
        super.loadAdditional(tag, registries);
        if (tag.contains("parts")) parts.read(tag);
    }

    /** The bell on the desk, when someone asks it to count. */
    void ring() {
        parts.pulse(this, BELL);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.5f, 1.6f);
    }

    /** A rack over the counter opens a sample order. Never look outside this fixed stockpile. */
    boolean order(net.minecraft.server.level.ServerPlayer who, net.minecraft.world.item.ItemStack sample) {
        if (!(level instanceof ServerLevel sl) || !isFormed() || !who.mayBuild()
                || !sl.mayInteract(who, worldPosition) || who.isSpectator()) return false;
        recheck();
        var def = definition().orElse(null);
        if (!isFormed() || def == null) return false;
        int limit = StorehouseConfig.orderLimit(def, sl.getBlockState(worldPosition.above()));
        if (limit == 0) return false;
        var stock = StockpileData.get(sl);
        var area = stock.byStake(worldPosition);
        if (area == null || !stock.isFixed(area) || stock.owner(area) != null) return false;
        var room = cells(StorehouseConfig.of(def).interiorKey());
        if (room.isEmpty()) return false;
        for (var at : room) {
            if (!sl.isLoaded(at) || !sl.mayInteract(who, at) || !area.equals(stock.containing(at))) return false;
        }
        int n = Math.min(sample.getMaxStackSize() - sample.getCount(), limit);
        if (n <= 0) return false;
        var goods = com.cybersicilian.exile_core.storage.StockpileService.INSTANCE.takeFixed(
                sl, room.getFirst(), room.getLast(),
                stack -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(sample, stack), n, false);
        if (!goods.isEmpty()) {
            sample.grow(goods.getCount());
            com.cybersicilian.exile_core.progress.OperatorCredit.award(who, "exile_core:storehouse");
            ring();
            com.cybersicilian.exile_core.cue.Cue.done(sl, worldPosition.above());
        } else com.cybersicilian.exile_core.cue.Cue.no(who, worldPosition.above(),
                com.cybersicilian.exile_core.cue.Why.MISSING, sample);
        return true;
    }

    /** How full its stockpile is ({@code StockpileWatcher} counts it): the beads show it. */
    public void tally(int used, int capacity, int kinds) {
        this.used = used;
        this.capacity = capacity;
        stockedKinds = kinds;
        parts.set(this, FILL, capacity <= 0 ? 0 : used / (float) capacity);
    }

    @Override
    protected void onFormed(MultiblockMatch match) { register(); }

    @Override
    protected void onUpdated(MultiblockMatch match) { register(); }

    @Override
    protected void onUnformed() {
        parts.set(this, FILL, 0);
        stockedKinds = used = capacity = 0;
        counter = null;
        if (level != null) level.invalidateCapabilities(worldPosition);
        if (level instanceof ServerLevel sl) StockpileData.get(sl).removeByStake(worldPosition);
    }

    private int bays;
    private int stockedKinds, used, capacity;
    @Nullable private StockpileCounter counter;

    public boolean stocked() { return isFormed() && stockedKinds >= 2; }

    private int warehouseBays() {
        return Bays.count(level, worldPosition, facing(), DEFINITION, "loft")
                + Bays.count(level, worldPosition, facing(), DEFINITION, "wing");
    }

    @Override
    protected boolean extensionsChanged() { return bays != warehouseBays(); }

    private void register() {
        if (!(level instanceof ServerLevel sl)) return;
        var def = definition();
        if (def.isEmpty()) return;
        StorehouseConfig cfg = StorehouseConfig.of(def.get());
        List<BlockPos> interior = cells(cfg.interiorKey());
        if (interior.isEmpty()) {
            ExileCore.LOGGER.error("Storehouse at {}: definition {} has no cells for interior key '{}'", worldPosition, DEFINITION, cfg.interiorKey());
            return;
        }
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : interior) {
            x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX());
            y0 = Math.min(y0, p.getY()); y1 = Math.max(y1, p.getY());
            z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
        }
        // Retain one addressable inventory and its owner. Shrinking limits deposits, never edits existing piles.
        bays = warehouseBays();
        int per = cfg.perCell(addons());
        var data = StockpileData.get(sl);
        var old = data.byStake(worldPosition);
        var owner = old == null ? null : data.owner(old);
        Stockpiles.Area area = data.addFixed(worldPosition, x0, z0, x1, z1, y0, y1 - y0 + 1,
                upgrades().scaled(per + per * bays / 2));
        if (owner != null) data.setOwner(area, owner);
        counter = new StockpileCounter(sl, worldPosition, area, interior, this::automationLimit);
        sl.invalidateCapabilities(worldPosition);
        StockpileWatcher.recompute(sl, area);
    }

    @Nullable IItemHandler counter() { return counter; }

    @Override public IItemHandler siteInventory() { return counter(); }

    private int orderLimit() {
        if (!isFormed() || isRemoved() || !(level instanceof ServerLevel sl) || !sl.isLoaded(worldPosition)) return 0;
        var data = StockpileData.get(sl);
        var area = data.byStake(worldPosition);
        if (area == null || !data.isFixed(area) || data.owner(area) != null) return 0;
        return definition().map(d -> StorehouseConfig.orderLimit(d, sl.getBlockState(worldPosition.above()))).orElse(0);
    }

    @Override public PanelHost.Input signalInput() {
        if (!isFormed() || isRemoved() || !(level instanceof ServerLevel sl)
                || definition().filter(def->MultiblockService.loaded(sl,worldPosition,def)).isEmpty())
            return PanelHost.Input.UNAVAILABLE;
        return frameSite().signalInput();
    }

    private int automationLimit() {
        int limit = orderLimit();
        return limit > 0 && MachineSettings.running(BlockEntityHost.store(this)) ? limit : 0;
    }

    @Override protected java.util.Set<String> buildingUpgradeKinds() {
        return java.util.Set.of("capacity", "extender");
    }

    @Override protected MachineHost panel() {
        return new BuildingPanel() {
            @Override public List<MachinePanel.Gauge> gauges() {
                return List.of(PanelReadings.count(Items.BARREL, used, capacity, "stored"),
                        PanelReadings.gauge(Cue.Gauge.FILL, Items.BUNDLE, stockedKinds, Math.max(1, used), "", "kinds"),
                        PanelReadings.gauge(Cue.Gauge.FILL, Items.CHEST, orderLimit(), 64, "", "order"));
            }

            @Override public MachinePanel.State state() {
                if (orderLimit() == 0) {
                    var rack = new ItemStack(StorehouseRegistry.RACK.get());
                    if (level().getBlockState(worldPosition.above()).is(StorehouseRegistry.RACK.get()))
                        return PanelReadings.state(MachinePanel.Kind.IDLE, "private");
                    return PanelReadings.state(MachinePanel.Kind.IDLE, "rack").pointing(worldPosition.above(), rack);
                }
                if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
                if (capacity > 0 && used >= capacity) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "warehouse_full");
                return PanelReadings.state(MachinePanel.Kind.IDLE, "order_ready", orderLimit());
            }

            @Override public List<MachinePanel.Port> ports() {
                return orderLimit() > 0 ? List.of(new MachinePanel.Port(MachinePanel.Link.ITEMS, worldPosition,
                        "counter", MachinePanel.Access.DIRECT, null)) : List.of();
            }

            @Override public List<MachineSettings.Def> settings() { return List.of(MachineSettings.TRANSFER); }

            @Override public MachinePanel.Flow flow() {
                if (orderLimit() <= 0) return MachinePanel.Flow.NONE;
                var sample = new MachinePanel.Buffer(new ItemStack(StorehouseRegistry.RACK.get()), 0f, 0, false,
                        Component.translatable("exile_core.machine.action.order", orderLimit()), MachinePanel.Buffer.ORDER);
                return new MachinePanel.Flow(List.of(sample), capacity > 0 ? used / (float) capacity : 0f, List.of());
            }

            @Override public boolean act(ServerPlayer player, String action, String arg, int value) {
                return MachinePanels.ORDER.equals(action) && MachinePanels.IN.equals(arg) && value == 0
                        && !player.isCreative() && !player.getMainHandItem().isEmpty() && order(player, player.getMainHandItem());
            }
        };
    }
}
