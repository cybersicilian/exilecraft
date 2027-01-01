package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RackHost;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.pollution.AirMixes;
import com.cybersicilian.exile_core.pollution.PollutionData;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A workshop's table (docs/workshops.md, docs/workshops-in-the-world.md). It plans every batch: a recipe needs its
 * appliance kinds in the room and a grid ring the worker's skill reaches; making it takes the ingredients from the
 * worker, the <i>in</i> crates touching the table and the room's storage, spends calories, and hands the batch to an
 * idle Core appliance it needs (#1156), which works it, takes strokes and shows when it is done. A batch whose
 * appliances are all other mods' stays on the table and pops out on top, as before. Right-click opens the recipe rack
 * (#1157); an empty hand on the retort on its top makes the last recipe again (#1842). The world speeds a batch through the
 * workshop's boosts (#1159), never slows it. A townsperson works it as a station (#1160): the lid sample of an
 * <i>out</i> crate touching the table names what to make. Upgrades standing against the table (it alone: the room
 * grows) shorten a batch and cut its smoke ({@link MachineUpgradeHost}, #2406). Under the top it keeps a {@link Shelf}
 * (#1863), drawn where its things stand and lent to the room as any container.
 */
@KeepsState.Exempt("A worksite: the recipe it last showed and a batch it holds belong to its room and appliances; its "
        + "panel's Run/Hold lives in the block entity's panel attachment; its shelf spills when it is broken.")
public final class WorkshopTableBlockEntity extends BlockEntity implements RackHost, Workable.Station, MachineHost.Hosted, MachineUpgradeHost,
        Shows, TableShelf.Host, com.cybersicilian.exile_core.part.Moves {
    /** The one moving part a table may have (#1842): the chemist's bench's retort, which hops as a batch starts. */
    public static final int RETORT = 0;
    static final Set<String> UPGRADE_KINDS = Set.of("speed", "efficiency", "extender");

    @Override
    public UpgradeSearch.Result readUpgrades(ServerLevel level) {
        return MachineUpgrades.read(level, upgradeFootprint(), upgradeSlots(), upgradeAct(), UPGRADE_KINDS::contains);
    }

    private final com.cybersicilian.exile_core.part.PartState parts = new com.cybersicilian.exile_core.part.PartState(1);
    /** A worker's ring cap when no worker is known yet (a townsperson's next step); {@link #start} checks the real one. */
    static final int ANY_RING = 6;
    /** How often the bench's plate is read again (#2589): it scans the room, so slower than a machine's. */
    private static final int PLATE_TICKS = 2 * MachinePlates.REFRESH_TICKS;

    @Nullable private ResourceLocation shown;
    @Nullable private Batch held;
    private final UpgradeWatch upgrades = new UpgradeWatch();
    /** The shelf under the top (#1863): saved, sent to clients and spilled when the table is broken. */
    private final Shelf shelf = new Shelf(TableShelf.ROUND, this::shelfChanged);

    public WorkshopTableBlockEntity(BlockPos pos, BlockState state) { super(Workshops.TABLE_BE.get(), pos, state); }

    @Override
    public com.cybersicilian.exile_core.part.PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    // ---- The shelf (#1863) ------------------------------------------------------------------------------------

    @Override
    public Shelf shelf() { return shelf; }

    @Override
    public List<Shown> shown() { return shelf.shown(); }

    /** Saved and sent: clients draw what stands on the shelf. */
    private void shelfChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Clients know only the shelf: the rest is the room's. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        shelf.save(tag, registries);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { shelf.load(tag, registries); }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider registries) {
        shelf.load(pkt.getTag(), registries);
    }

    WorkshopDomains.Domain domain() {
        String id = getBlockState().getBlock() instanceof WorkshopTableBlock t ? t.domain() : "workshop";
        return WorkshopDomains.INSTANCE.get(id);
    }

    Workshop.Layout scan() {
        WorkshopDomains.Domain d = domain();
        return WorkshopScanner.scan(level, worldPosition, d.prefix(),
                s -> s.getBlock() instanceof WorkshopTableBlock t && t.domain().equals(d.id()), d.maxBlocks(), d.heat());
    }

    static int ringCap(Worker who, WorkshopDomains.Domain d) {
        return SkillRules.ringCap(who.level(Skill.named(d.skill())));
    }

    /** What this workshop can make for a worker with this ring cap, in id order. */
    List<WorkshopRecipes.Recipe> makeable(Workshop.Layout workshop, int ringCap) {
        List<WorkshopRecipes.Recipe> out = new ArrayList<>();
        for (WorkshopRecipes.Recipe r : WorkshopRecipes.WORKSHOPS.all(domain().id())) {
            if (Workshop.check(workshop, r.needs(), r.ring(), ringCap) == Workshop.Verdict.OK) out.add(r);
        }
        return out;
    }

    // ---- The rack and the player's hand ---------------------------------------------------------------------

    void openRack(ServerPlayer player) {
        Workshop.Layout w = scan();
        WorkshopRack.open(player, worldPosition, makeable(w, ringCap(Worker.of(player), domain())),
                WorkshopScanner.sources(level, w, player, worldPosition));
    }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        choose(recipe);
        WorkshopRecipes.Recipe r = WorkshopRecipes.WORKSHOPS.get(recipe);
        if (r == null || !r.domain().equals(domain().id())) return;
        int started = 0;
        while (started < (max ? 16 : 1) && start(Worker.of(player), r, started == 0)) started++;
    }

    /** The room's panel (#2589, {@link WorkshopPanel}): opened from the plate on a free side of the bench. */
    @Override
    public Optional<MachineHost> machineHost() { return Optional.of(new WorkshopPanel(this)); }

    /** The table alone (#2406): the room is a flood fill that grows, so upgrades stand against the table. */
    @Override
    public java.util.Collection<BlockPos> upgradeFootprint() { return List.of(worldPosition); }

    /** A workshop's table is an Act 1 machine. */
    @Override
    public int upgradeAct() { return 1; }

    /** The upgrades as read when the last batch started (GameTests, the panel). */
    UpgradeStats upgrades() { return upgrades.stats(); }

    /** The last recipe picked here, or null. */
    @Nullable ResourceLocation showing() { return shown; }

    /** The batch the table works itself (no Core appliance holds it), or null. */
    @Nullable Batch held() { return held; }

    /** Whether the panel lets a townsperson start a batch (Run/Hold, #2589). */
    private boolean running() { return MachineSettings.running(BlockEntityHost.store(this)); }

    /** Private bench runs respect the same Run/Hold switch and never occupy an active work surface. */
    public boolean acceptsLabRun() { return held==null && running(); }

    /** Remembers a recipe as the one to make again (and for GameTests). */
    void choose(ResourceLocation id) {
        shown = id;
        setChanged();
    }

    /** Makes the last recipe again; with none yet, opens the rack. */
    void make(ServerPlayer player) {
        WorkshopRecipes.Recipe r = shown == null ? null : WorkshopRecipes.WORKSHOPS.get(shown);
        if (r == null) openRack(player);
        else start(Worker.of(player), r, true);
    }

    // ---- Starting a batch: the one path for a player and a townsperson ---------------------------------------

    /** Starts a batch of {@code r}; true when it started. {@code loud} shows why it can't (a shift-pick's later tries don't). */
    boolean start(Worker who, WorkshopRecipes.Recipe r, boolean loud) {
        if (!(level instanceof ServerLevel sl)) return false;
        WorkshopDomains.Domain d = domain();
        Workshop.Layout w = scan();
        if (Workshop.check(w, r.needs(), r.ring(), ringCap(who, d)) != Workshop.Verdict.OK) {
            if (loud) who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));   // an appliance is missing, or the grid is too big
            return false;
        }
        Optional<ServerPlayer> player = who.asPlayer();
        List<IItemHandler> sources = WorkshopScanner.sources(level, w, player.orElse(null), worldPosition);
        if (!WorkshopCraft.has(r, sources)) {
            if (loud) who.cue(p -> Cue.want(p, worldPosition, WorkshopCraft.icons(r).toArray(ItemStack[]::new)));
            return false;
        }
        ApplianceBlockEntity target = idleAppliance(w, r.needs());
        if (target == null && (hasCoreAppliance(w, r.needs()) || held != null)) {
            if (loud) who.cue(p -> Cue.no(p, worldPosition, Why.BUSY));   // every appliance it needs is busy
            return false;
        }
        if (player.isPresent() && !ExileXp.of(player.get()).calories().trySpend(r.calories())) {
            if (loud) Cue.spent(player.get());
            return false;
        }
        List<ItemStack> taken = new ArrayList<>();
        WorkshopCraft.take(r, sources, false, who::receive, taken::add);
        player.ifPresent(p -> com.cybersicilian.exile_core.skills.Precision.spareBatch(p, d.id(), taken, who::receive));   // Measure Twice
        double seconds = Workshop.workSeconds(r.seconds(), w, d.speedPerKind(), d.minTimeFactor())
                * Workshop.timeFactor(w, r.needs(), d.boosts());
        if (player.isPresent() && r.perk(WorkshopRecipes.Perk.HALF_TIME, id -> ExileSkills.has(player.get(), id))) seconds /= 2;
        UpgradeStats ups = upgrades.read(sl, this);   // standing against the table (#2406)
        seconds *= ups.workTime();
        double smoke = r.smoke() * ups.fuel() * Workshop.smokeFactor(w, r.needs(), d.boosts())
                * (player.isPresent() && r.perk(WorkshopRecipes.Perk.HALF_SMOKE, id -> ExileSkills.has(player.get(), id)) ? 0.5 : 1);
        if (smoke > 0) PollutionData.get(sl).add(ChunkPos.asLong(worldPosition), smoke, AirMixes.INSTANCE.worked(taken));   // what it works, #977
        Batch b = new Batch(r.id(), d.id(), worldPosition, Characters.idOf(who.body()), (int) Math.ceil(seconds * 20));
        b.reserveYield(r, player.orElse(null));
        if (target != null) target.begin(b, taken.isEmpty() ? r.result() : taken.get(0));
        else held = b;
        parts.pulse(this, RETORT);   // the retort hops: a batch is on (only the chemist's bench draws one)
        setChanged();
        sl.playSound(null, target != null ? target.getBlockPos() : worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5f, 1.0f);
        return true;
    }

    /** The Core appliances in the room, by position. */
    List<ApplianceBlockEntity> appliances(Workshop.Layout w, @Nullable List<String> ofKinds) {
        List<ApplianceBlockEntity> out = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : w.blocks().entrySet()) {
            if (ofKinds != null && ofKinds.stream().noneMatch(e.getValue()::contains)) continue;
            Pos p = e.getKey();
            if (level.getBlockEntity(new BlockPos(p.x(), p.y(), p.z())) instanceof ApplianceBlockEntity a) out.add(a);
        }
        return out;
    }

    /** An idle Core appliance of a kind the recipe needs, the first need first; null when there is none. */
    @Nullable
    private ApplianceBlockEntity idleAppliance(Workshop.Layout w, List<String> needs) {
        for (String need : needs) {
            for (ApplianceBlockEntity a : appliances(w, List.of(need))) if (!a.busy()) return a;
        }
        return null;
    }

    private boolean hasCoreAppliance(Workshop.Layout w, List<String> needs) { return !appliances(w, needs).isEmpty(); }

    // ---- A batch the table holds itself (no Core appliance to hold it) ---------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorkshopTableBlockEntity be) {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), PLATE_TICKS) == 0 && MachinePlates.watched(level, pos)) {
            new WorkshopPanel(be).refreshPlate();   // #2589; reading it scans the room, so only with someone near to see it
        }
        if (be.held == null || !(level instanceof ServerLevel sl)) return;
        if (be.held.ticksLeft() % 20 == 0) {
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
        if (!be.held.tick()) return;
        Batch b = be.held;
        be.held = null;
        List<ItemStack> made = b.finish(sl);
        Cue.made(sl, pos, made);   // what the batch made pops up over the table, then drops out on top
        for (ItemStack s : made) Block.popResourceFromFace(level, pos, Direction.UP, s);
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4f, 1.4f);
        Cue.done(sl, pos);
        be.setChanged();
    }

    // ---- A townsperson at the table (#1160) ------------------------------------------------------------------

    /** What an <i>out</i> crate touching the table asks for: the first recipe here that makes its lid sample. */
    @Nullable
    private WorkshopRecipes.Recipe order(Workshop.Layout w) {
        if (!(level instanceof ServerLevel sl)) return null;
        return WorkshopCraft.ordered(sl, worldPosition, makeable(w, ANY_RING)).orElse(null);
    }

    private boolean startable(WorkshopRecipes.Recipe r, Workshop.Layout w) {
        return WorkshopCraft.has(r, WorkshopScanner.sources(level, w, null, worldPosition))
                && (idleAppliance(w, r.needs()) != null || (!hasCoreAppliance(w, r.needs()) && held == null));
    }

    @Override
    public Step next() {
        Workshop.Layout w = scan();
        for (ApplianceBlockEntity a : appliances(w, null)) {
            if (!a.shownDone().isEmpty()) return new Step.Take(a.shownDone().get(0).copy());
        }
        WorkshopRecipes.Recipe order = running() ? order(w) : null;   // held from the panel: nothing new starts
        if (order != null && startable(order, w)) return Step.Stroke.bareHanded();   // the stroke starts it
        if (held != null || appliances(w, null).stream().anyMatch(ApplianceBlockEntity::working)) return Step.Stroke.bareHanded();
        if (order == null) return new Step.Blocked(List.of(worldPosition));   // no order, or held from the panel
        return WorkshopCraft.fetch(order);
    }

    /** Ingredients come from the <i>in</i> crates touching the table, not from the worker's hands. */
    @Override
    public boolean offer(Worker who, ItemStack held) { return false; }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        Workshop.Layout w = scan();
        WorkshopRecipes.Recipe order = running() ? order(w) : null;
        if (order != null && startable(order, w)) return start(who, order, true);
        for (ApplianceBlockEntity a : appliances(w, null)) if (a.working() && a.stroke(who, tool)) return true;   // a carried batch takes no stroke
        if (held != null) {
            held.stroke(domain().stroke());
            setChanged();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack take(Worker who) {
        for (ApplianceBlockEntity a : appliances(scan(), null)) {
            ItemStack s = a.takeOne();
            if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public Optional<Skill> skill() { return Optional.of(Skill.named(domain().skill())); }

    // ---- Saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (shown != null) tag.putString("shown", shown.toString());
        if (held != null) tag.put("held", held.save());
        shelf.save(tag, provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        held = tag.contains("held") ? Batch.load(tag.getCompound("held")) : null;
        shelf.load(tag, provider);
    }
}
