package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile_core.multiblock.form.SiteFrames;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile.rules.multiblock.Facing;
import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.FormedMultiblock;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The reusable half of a multiblock machine (#16): holds whether the structure around it is formed, which way it
 * faces and its addon counts, re-reads the shape on a slow interval ({@code recheck_ticks} of the definition) and
 * whenever {@link MultiblockWatcher} reports a block change in reach, and keeps the controller block's {@code formed}
 * and {@code facing} properties true. A machine subclasses this, names its definition, and overrides the three hooks:
 * {@link #onFormed}, {@link #onUpdated}, {@link #onUnformed}. The structure itself is data
 * ({@link MultiblockDefinition}); a controller block extends {@link MultiblockControllerBlock}.
 */
@KeepsState.Exempt("A controller is a fixture: what it holds is read back from the structure around it, so nothing travels on its item.")
public abstract class MultiblockControllerBlockEntity extends BlockEntity implements FormedMultiblock, MachineHost.Hosted, SiteFrames.Owner {
    private final SiteFrames.Binding frameSite=new SiteFrames.Binding(this);
    @Override public SiteFrames.Binding frameSite() { return frameSite; }
    @Override public void checkSiteSoon() { nextCheck=0; }
    /** An empty restriction keeps the unrestricted search for third-party building controllers. */
    protected java.util.Set<String> buildingUpgradeKinds() { return java.util.Set.of(); }

    private final ResourceLocation definitionId;
    private boolean formed;
    private final SavedMaterials installed = new SavedMaterials();
    private int rotation;
    private Map<String, Integer> addons = Map.of();
    /** The upgrades standing against the formed structure (read on every check; not saved, the first check re-reads them). */
    private UpgradeSearch.Result upgrades = UpgradeSearch.Result.NONE;
    /** Whether the hooks have run since this block entity loaded (the first good check after a load re-fires onFormed). */
    private boolean synced;
    private long nextCheck;

    /** Extra watch reach, so an upgrade set against the outside (or along an extender chain) wakes the controller. */
    private static final int UPGRADE_WATCH = 4;

    protected MultiblockControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, ResourceLocation definitionId) {
        super(type, pos, state);
        this.definitionId = definitionId;
    }

    // --- hooks -------------------------------------------------------------------------------------------------

    /**
     * The structure is complete: it just formed, or this is the first check after loading a formed one. May be called
     * again for the same structure, so keep it idempotent. Use {@link #match()}, {@link #cells} and {@link #definition()}.
     */
    protected void onFormed(MultiblockMatch match) {}

    /** The structure is still complete but changed shape or addons (the match is the new one). */
    protected void onUpdated(MultiblockMatch match) {}

    /** External structures lie outside the base pattern and can change independently. */
    protected boolean extensionsChanged() { return false; }

    /** The structure broke, or the controller was removed. Blocks the machine holds in the world stay there. */
    protected void onUnformed() {}

    // --- state -------------------------------------------------------------------------------------------------

    @Override
    public BlockPos controllerPos() { return worldPosition; }

    @Override
    public ResourceLocation definitionId() { return definitionId; }

    public Optional<MultiblockDefinition> definition() { return MultiblockTable.INSTANCE.get(definitionId); }

    @Override
    public boolean isFormed() { return formed; }

    @Override
    public Direction facing() { return Direction.valueOf(Facing.ofRotation(rotation).name()); }

    @Override
    public int addonCount(String kind) { return formed ? addons.getOrDefault(kind, 0) : 0; }

    @Override
    public Map<String, Integer> addons() { return formed ? addons : Map.of(); }

    @Override
    public UpgradeStats upgrades() { return formed ? upgrades.stats() : UpgradeStats.NONE; }

    /** Where the counted upgrades stand and which slots are open (for cues); empty when unformed. */
    public UpgradeSearch.Result upgradeSearch() { return formed ? upgrades : UpgradeSearch.Result.NONE; }

    /** The last good match as the rotation it was found in; only meaningful while formed. */
    protected MultiblockMatch match() {
        return new MultiblockMatch(rotation, Facing.ofRotation(rotation), addons, addons);
    }

    /** World positions of the cells a pattern key fills in the formed structure (empty if unformed or no such key). */
    protected List<BlockPos> cells(char key) {
        List<BlockPos> out = new ArrayList<>();
        Optional<MultiblockDefinition> def = definition();
        if (!formed || def.isEmpty()) return out;
        for (MultiblockPattern.Cell c : def.get().pattern().cellsOf(key, rotation)) out.add(worldPosition.offset(c.dx(), c.dy(), c.dz()));
        return out;
    }

    // --- checking ----------------------------------------------------------------------------------------------

    /** Called every tick by the controller block; re-reads the shape when the interval is up. */
    public void serverTick() {
        if (level == null) return;
        if (level.getGameTime() >= nextCheck) recheck();
        // Constructing a hall panel inspects its links. Stagger the work and skip empty districts.
        if (formed && Math.floorMod(level.getGameTime()+worldPosition.asLong(),MachinePlates.REFRESH_TICKS)==0
                && MachinePlates.watched(level,worldPosition)) machineHost().ifPresent(MachineHost::refreshPlate);
    }

    /** A variable structure can resolve its current dimensions before the normal shape check. */
    protected void survey(ServerLevel level) {}

    /** Maximum reach across all dimensions, including a structure that has yet to form. */
    protected int watchReach(int base) { return base; }

    /** Re-reads the shape now. Does nothing when the footprint is not all loaded (it cannot be judged). */
    public final void recheck() {
        if (!(level instanceof ServerLevel sl)) return;
        survey(sl);
        Optional<MultiblockDefinition> def = definition();
        if (def.isEmpty() || !MultiblockService.loaded(sl, worldPosition, def.get())) {
            frameSite.close();
            return;
        }
        nextCheck = sl.getGameTime() + def.get().recheckTicks();

        int first = (formed || installed.active()) ? rotation : Facing.valueOf(facingOfState().name()).rotation();
        var lookup = MultiblockService.lookup(sl, worldPosition);
        if (installed.active() && installed.survey(sl, worldPosition, def.get(), rotation,
                cell -> lookup.at(cell.dx(), cell.dy(), cell.dz()))) setChanged();
        var pattern = def.get().pattern();
        Optional<MultiblockMatch> m = installed.active()
                ? pattern.match(lookup, first, installed::allows) : pattern.match(lookup, first);
        var variant=m.isEmpty() ? SiteFrames.variant(definitionId) : null;
        if (variant!=null) m=variant.pattern().match(lookup,first)
                .filter(hit->SiteFrames.fits(sl,worldPosition,definitionId,hit.rotation()));
        if (m.isPresent() && installed.active() && (variant!=null || m.get().rotation()!=first)) {
            installed.clear();
            setChanged();
        }
        if (m.isEmpty()) {
            frameSite.close();
            if (formed) {
                formed = false;
                addons = Map.of();
                clearUpgrades(sl);
                BlockPlates.refresh(this,Optional.empty());
                setBlockState(sl, false, facingOfState());
                setChanged();
                onUnformed();
                sl.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            synced = true;
            return;
        }
        MultiblockMatch now = m.get();
        var allowed = buildingUpgradeKinds();
        var spec = def.get().upgrades();
        UpgradeSearch.Result ups = MachineUpgrades.read(sl, footprint(def.get(), now.rotation()), spec.slots(),
                spec.act(), kind -> allowed.isEmpty() || allowed.contains(kind));
        boolean upsChanged = !ups.found().equals(upgrades.found());
        boolean was = formed, changed = !was || now.rotation() != rotation || !now.addons().equals(addons) || upsChanged;
        if (upsChanged) {
            MachineUpgrades.mark(sl, upgrades, ups);
            upgrades = ups;
        }
        formed = true;
        rotation = now.rotation();
        addons = new LinkedHashMap<>(now.addons());
        setBlockState(sl, true, Direction.valueOf(now.facing().name()));
        if (changed) {
            setChanged();
            sl.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (!was || !synced) onFormed(now);
        else if (changed || extensionsChanged()) onUpdated(now);
        frameSite.select(variant==null ? null : definitionId,rotation);
        if ((changed || !synced) && MachinePlates.watched(sl,worldPosition)) panel().refreshPlate();
        synced = true;
    }

    /** The blocks the structure occupies in a rotation: the controller and every checked cell. */
    private List<BlockPos> footprint(MultiblockDefinition def, int rot) {
        List<BlockPos> out = new ArrayList<>();
        out.add(worldPosition);
        for (MultiblockPattern.Cell c : def.pattern().cells(rot)) out.add(worldPosition.offset(c.dx(), c.dy(), c.dz()));
        return out;
    }

    private void clearUpgrades(ServerLevel sl) {
        MachineUpgrades.mark(sl, upgrades, UpgradeSearch.Result.NONE);
        upgrades = UpgradeSearch.Result.NONE;
    }

    /** Block removed: the structure is no longer this controller's. */
    void dispose() {
        frameSite.close();
        if (level instanceof ServerLevel sl) MultiblockWatcher.untrack(sl, worldPosition);
        installed.clear();
        if (formed) {
            formed = false;
            addons = Map.of();
            if (level instanceof ServerLevel sl) clearUpgrades(sl);
            onUnformed();
        }
    }

    private Direction facingOfState() {
        BlockState s = getBlockState();
        return s.hasProperty(MultiblockControllerBlock.FACING) ? s.getValue(MultiblockControllerBlock.FACING) : Direction.SOUTH;
    }

    /** Sets the {@code formed} and {@code facing} properties without a neighbour update (so a check cannot wake itself). */
    private void setBlockState(ServerLevel sl, boolean isFormed, Direction facing) {
        BlockState s = getBlockState();
        if (!s.hasProperty(MultiblockControllerBlock.FORMED)) return;
        BlockState next = s.setValue(MultiblockControllerBlock.FORMED, isFormed).setValue(MultiblockControllerBlock.FACING, facing);
        if (next != s) sl.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
    }

    // --- lifecycle and saving ----------------------------------------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) definition().ifPresentOrElse(d -> MultiblockWatcher.track(sl, worldPosition, watchReach(d.reach()) + UPGRADE_WATCH),
                () -> MultiblockWatcher.track(sl, worldPosition, 8));
    }

    @Override public void onChunkUnloaded() {
        frameSite.close();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        frameSite.close();
        if (level instanceof ServerLevel sl) MultiblockWatcher.untrack(sl, worldPosition);
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("formed", formed);
        installed.save(tag);
        tag.putInt("rotation", rotation);
        CompoundTag a = new CompoundTag();
        addons.forEach(a::putInt);
        tag.put("addons", a);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean("formed");
        installed.load(tag, formed);
        rotation = Math.floorMod(tag.getInt("rotation"), 4);
        Map<String, Integer> read = new LinkedHashMap<>();
        CompoundTag a = tag.getCompound("addons");
        for (String k : a.getAllKeys()) read.put(k, a.getInt(k));
        addons = read;
        synced = false;
    }

    /** A live view of a building. Its actual footprint and act drive the same upgrade controls as a formed frame. */
    protected abstract MachineHost panel();

    @Override public Optional<MachineHost> machineHost() {
        return isFormed() && !isRemoved() && definition().isPresent() ? Optional.of(panel()) : Optional.empty();
    }

    protected abstract class BuildingPanel extends BlockEntityHost<MultiblockControllerBlockEntity> {
        protected BuildingPanel() { super(MultiblockControllerBlockEntity.this); }

        @Override protected Optional<BlockPlates.Placing> plateAt() {
            return Optional.of(new BlockPlates.Placing(BlockPos.ZERO,facingOfState()));
        }

        @Override public Component name() { return Component.translatable("exile_core.multiblock." + definitionId.getPath()); }
        @Override public MachinePanel.Era era() { return MachinePanel.Era.ofAct(definition().orElseThrow().act()); }
        @Override public java.util.Set<String> upgradeKinds() { return MultiblockControllerBlockEntity.this.buildingUpgradeKinds(); }
        @Override public MultiblockDefinition.UpgradeSpec upgradeSpec() { return definition().orElseThrow().upgrades(); }
        @Override public List<BlockPos> footprint() { return be.footprint(definition().orElseThrow(), rotation); }
    }
}
