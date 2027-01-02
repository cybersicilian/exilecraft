package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.chemistry.atoms.AtomBlocks.Kind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.Teaching;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

final class AtomMachine extends MultiblockControllerBlockEntity implements KeepsState {
    private static final Skill CHEMISTRY = Skill.named("chemistry");
    private static final int BUFFER = 131072;
    private static final int[] TARGETS = {0, 1, 8, 16, 32, 64};
    private static final MachineSettings.Def TARGET = new MachineSettings.Def("atom_target",
            net.minecraft.world.item.Items.CHEST, "exile_core.atoms.target", TARGETS.length);
    final Kind kind;
    final AtomInventory items = new AtomInventory(this);
    final IEnergyStorage energy = new Power();
    private final VaultShape shape = new VaultShape();
    private MultiblockDefinition expanded;
    private MultiblockDefinition checked;
    private int reach;
    private AtomStock stock = new AtomStock();
    private final Map<String, Integer> studies = new TreeMap<>();
    private String selected = "";
    private int grade;
    private int charge;
    private int remaining;
    private boolean running;
    private final java.util.Set<BlockPos> pending = new java.util.LinkedHashSet<>();
    private BlockPos lastServed;
    private String status = "idle";

    AtomMachine(Kind kind, BlockPos pos, BlockState state) {
        super(AtomBlocks.ENTITIES.get(kind).get(), pos, state, kind.id());
        this.kind = kind;
    }

    boolean isVault() { return kind == Kind.VAULT; }
    boolean separates() { return kind == Kind.ATOMIZER; }

    @Override public Optional<MultiblockDefinition> definition() {
        return expanded == null ? super.definition() : Optional.of(expanded);
    }

    @Override protected int watchReach(int base) { return isVault() ? Chamber.MAX : base; }

    @Override protected void survey(ServerLevel server) {
        if (isVault()) {
            var base = super.definition();
            expanded = base.map(def -> shape.resolve(server, worldPosition,
                    getBlockState().getValue(MultiblockControllerBlock.FACING), def)).orElse(null);
        }
        var active = definition().orElse(null);
        if (checked != active) {
            checked = active;
            reach = active == null ? 0 : active.reach();
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        checked = null;
        checkSiteSoon();
    }

    @Override public void onChunkUnloaded() {
        checked = null;
        super.onChunkUnloaded();
    }

    boolean online() {
        return checked != null && isFormed() && !isRemoved() && level instanceof ServerLevel server
                && server.hasChunkAt(worldPosition) && server.getBlockEntity(worldPosition) == this
                && MultiblockService.loaded(server, worldPosition, reach)
                && (!isVault() || shape.capacity() > 0);
    }

    BlockPos port(Kind consumer) {
        var dir = facing().getCounterClockWise();
        return worldPosition.relative(consumer == Kind.ATOMIZER ? dir.getOpposite() : dir, 2);
    }

    long receive(long amount, boolean simulate) {
        if (!online() || isVault() || amount <= 0) return 0;
        int accepted = (int) Math.min(BUFFER - charge, amount);
        if (!simulate && accepted > 0) {
            charge += accepted;
            setChanged();
        }
        return accepted;
    }

    private final class Power implements IEnergyStorage {
        public int receiveEnergy(int amount, boolean simulate) { return (int) receive(amount, simulate); }
        public int extractEnergy(int amount, boolean simulate) { return 0; }
        public int getEnergyStored() { return charge; }
        public int getMaxEnergyStored() { return BUFFER; }
        public boolean canExtract() { return false; }
        public boolean canReceive() { return online(); }
    }

    boolean allowsTransfer() {
        return separates() ? MachineSettings.feeds(panel()) : MachineSettings.ejects(panel());
    }

    boolean accepts(ItemStack stack) {
        var recipe = AtomCatalog.recipe(stack);
        return online() && recipe != null && recipe.grade() <= grade && (selected.isEmpty() || selected.equals(recipe.key()));
    }

    private AtomRecipe target() {
        int end = selected.indexOf('/');
        if (end < 0) return null;
        AtomRecipe recipe = AtomCatalog.recipe(selected.substring(0, end));
        return recipe != null && selected.equals(recipe.key()) ? recipe : null;
    }

    private int studied(AtomRecipe recipe) { return studies.getOrDefault(recipe.key(), 0); }

    private static int permit(ServerPlayer p) {
        int act = Acts.of(p);
        int skill = Teaching.level(p, CHEMISTRY);
        if (act >= 10 && skill >= 75) return 6;
        if (act >= 9 && skill >= 65) return 5;
        if (act >= 8 && skill >= 55) return 4;
        return act >= 7 && skill >= 46 ? 3 : 0;
    }

    private void study(ServerPlayer p, AtomRecipe recipe, ItemStack held) {
        int count = studied(recipe);
        if (count >= recipe.samples()) return;
        int taken = Math.min(held.getCount(), recipe.samples() - count);
        if (taken == 0) return;
        held.shrink(taken);
        studies.put(recipe.key(), count + taken);
        if (count + taken == recipe.samples()) {
            ExileXp.awardFirst(p, CHEMISTRY, 8, "fabricator:" + recipe.id());
        }
        setChanged();
    }

    void use(ServerPlayer player, ItemStack held) {
        if (!MachinePanels.inReach(player, worldPosition) || !player.serverLevel().mayInteract(player, worldPosition)) return;
        recheck();
        if (!online()) {
            tell(player, "structure");
            return;
        }
        if (isVault()) {
            report(player, held);
            if (held.isEmpty()) MachinePanels.open(player, worldPosition);
            return;
        }
        int allowed = permit(player);
        if (allowed == 0) {
            tell(player, "gate", 7, 46);
            return;
        }
        if (held.isEmpty()) {
            if (player.isShiftKeyDown()) {
                if (separates()) {
                    selected = "";
                    running = true;
                } else {
                    var recipe = target();
                    if (recipe == null || recipe.grade() > allowed || studied(recipe) < recipe.samples()) {
                        tell(player, "study_needed");
                        return;
                    }
                    running = !running;
                    remaining = -1;
                }
                grade = allowed;
                setChanged();
            } else if (!items.getStackInSlot(0).isEmpty()) {
                ItemStack out = items.getStackInSlot(0);
                items.setStackInSlot(0, ItemStack.EMPTY);
                MachinePanels.give(player, out);
            } else {
                MachinePanels.open(player, worldPosition);
                if (!separates()) {
                    for (var id : AtomCatalog.ids().stream().sorted().toList()) {
                        var recipe = AtomCatalog.recipe(id);
                        if (recipe != null && studied(recipe) > 0) {
                            tell(player, "template", AtomCatalog.output(recipe).getHoverName(),
                                    studied(recipe), recipe.samples());
                        }
                    }
                }
            }
            player.displayClientMessage(reading(), true);
            return;
        }
        AtomRecipe recipe = AtomCatalog.recipe(held);
        if (recipe == null) {
            tell(player, "unsupported");
            return;
        }
        if (recipe.grade() > allowed) {
            tell(player, "gate", recipe.act(), recipe.chemistry());
            return;
        }
        if (player.isShiftKeyDown()) {
            if (!separates() && studied(recipe) < recipe.samples()) {
                selected = recipe.key();
                running = false;
                grade = allowed;
                setChanged();
                preview(player, recipe);
                return;
            }
            grade = allowed;
            selected = recipe.key();
            running = separates() || studied(recipe) == recipe.samples();
            remaining = separates() ? -1 : held.getCount();
            setChanged();
        } else if (separates()) {
            grade = allowed;
            running = true;
            int count = held.getCount();
            ItemStack rest = items.feed(held.copy());
            held.shrink(count - rest.getCount());
            setChanged();
        } else {
            if (!running) selected = recipe.key();
            study(player, recipe, held);
        }
        preview(player, recipe);
    }

    private void preview(ServerPlayer player, AtomRecipe recipe) {
        var vault = AtomLink.vault(player.serverLevel(), this);
        long available = vault == null ? 0 : vault.stock.available(recipe);
        tell(player, "preview", AtomCatalog.output(recipe).getHoverName(), recipe.bill(),
                recipe.power(!separates()), available);
        if (!separates()) tell(player, "study", studied(recipe), recipe.samples());
        if (vault == null) {
            tell(player, "link");
        } else if (separates()) {
            tell(player, "space", Math.max(0, vault.shape.capacity() - vault.stock.used()));
        } else {
            for (var part : recipe.atoms().entrySet()) {
                long shortfall = part.getValue() - vault.stock.get(part.getKey());
                if (shortfall > 0) tell(player, "missing", part.getKey(), shortfall);
            }
        }
    }

    private void report(ServerPlayer player, ItemStack held) {
        player.sendSystemMessage(reading());
        AtomRecipe recipe = AtomCatalog.recipe(held);
        var counts = new TreeMap<>(stock.entries());
        if (recipe != null) {
            counts.keySet().retainAll(recipe.atoms().keySet());
            recipe.atoms().keySet().forEach(k -> counts.putIfAbsent(k, 0L));
        }
        counts.forEach((k, n) -> tell(player, "element", k, n));
    }

    private void tell(ServerPlayer p, String id, Object... args) {
        p.sendSystemMessage(Component.translatable("exile_core.atoms." + id, args));
    }

    @Override public void serverTick() {
        super.serverTick();
        if (!(level instanceof ServerLevel server)) return;
        long step = server.getGameTime() % 20;
        if (isVault()) {
            if (step == 1 && !pending.isEmpty() && online()) dispatch(server);
            return;
        }
        if (step != 0 || !running || !online() || !MachineSettings.running(panel())) return;
        if (separates() && items.getStackInSlot(0).isEmpty()) {
            status = "idle";
            return;
        }
        var vault = AtomLink.vault(server, this);
        if (vault == null) {
            status = "link";
            return;
        }
        vault.pending.add(worldPosition);
    }

    /** Give the next waiting controller first choice, independent of block entity tick order. */
    private void dispatch(ServerLevel server) {
        var turns = new java.util.ArrayList<>(pending);
        pending.clear();
        turns.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        int first = lastServed == null ? 0 : (turns.indexOf(lastServed) + 1) % turns.size();
        BlockPos winner = null;
        for (int i = 0; i < turns.size(); i++) {
            var pos = turns.get((first + i) % turns.size());
            if (!server.hasChunkAt(pos) || !(server.getBlockEntity(pos) instanceof AtomMachine machine)
                    || !machine.running || !machine.online() || !MachineSettings.running(machine.panel())
                    || AtomLink.vault(server, machine) != this) continue;
            machine.status = machine.cycle(this);
            if (!machine.separates() && machine.status.equals("working") && winner == null) winner = pos;
        }
        if (winner != null) {
            lastServed = winner;
            setChanged();
        }
    }

    // No job spans a tick. Check power, destination and the entire bill before any debit.
    String cycle(AtomMachine vault) {
        ItemStack stack = items.getStackInSlot(0);
        AtomRecipe recipe = separates() ? AtomCatalog.recipe(stack) : target();
        if (recipe == null || recipe.grade() > grade) return "idle";
        if (separates() && !accepts(stack)) return "filter";
        if (!separates() && studied(recipe) < recipe.samples()) return "study_needed";
        if (charge < recipe.power(!separates())) return "power";
        if (!vault.online()) return "link";
        if (separates()) {
            if (!vault.stock.deposit(recipe, vault.shape.capacity())) return "full";
            items.setStackInSlot(0, stack.copyWithCount(stack.getCount() - 1));
        } else {
            ItemStack result = AtomCatalog.output(recipe);
            if (!stack.isEmpty() && (!ItemStack.isSameItemSameComponents(stack, result)
                    || stack.getCount() >= stack.getMaxStackSize())) return "output";
            int desired = TARGETS[MachineSettings.get(panel(), TARGET)];
            if (desired > 0 && stack.getCount() >= desired) return "stocked";
            if (!vault.stock.withdraw(recipe)) return "shortage";
            items.finish(result);
            if (remaining > 0 && --remaining == 0) running = false;
        }
        vault.setChanged();
        charge -= recipe.power(!separates());
        setChanged();
        return "working";
    }

    private Component reading() {
        if (isVault()) return Component.translatable("exile_core.atoms.capacity", stock.used(), shape.capacity());
        var recipe = separates() && !items.getStackInSlot(0).isEmpty()
                ? AtomCatalog.recipe(items.getStackInSlot(0)) : target();
        Component product = recipe == null ? Component.translatable("exile_core.atoms.none")
                : AtomCatalog.output(recipe).getHoverName();
        return Component.translatable("exile_core.atoms.reading", product, charge,
                Component.translatable("exile_core.atoms." + (running ? status : "idle")));
    }

    @Override protected MachineHost panel() {
        return new BuildingPanel() {
            @Override public List<MachinePanel.Gauge> gauges() {
                var fill = com.cybersicilian.exile_core.cue.Cue.Gauge.FILL;
                long capacity = isVault() ? shape.capacity() : BUFFER;
                long value = isVault() ? stock.used() : charge;
                var label = isVault() ? "exile_core.atoms.stock" : "exile_core.atoms.charge";
                return List.of(new MachinePanel.Gauge(fill, getBlockState().getBlock().asItem(),
                        capacity == 0 ? 0 : Math.min(1, (float) value / capacity),
                        value + " / " + capacity, "", label));
            }

            @Override public MachinePanel.Flow flow() {
                if (isVault()) return MachinePanel.Flow.NONE;
                var stack = items.getStackInSlot(0);
                var buffer = new MachinePanel.Buffer(stack.copy(),
                        stack.isEmpty() ? 0 : (float) stack.getCount() / stack.getMaxStackSize(),
                        0xFF6FA8D8, false, reading());
                if (separates()) return new MachinePanel.Flow(List.of(buffer), 0, List.of());
                var recipe = target();
                if (recipe == null) return new MachinePanel.Flow(List.of(), 0, List.of(buffer));
                var template = new MachinePanel.Buffer(AtomCatalog.output(recipe), 1, 0xFF7AB85A, true,
                        Component.literal(recipe.bill()));
                return new MachinePanel.Flow(List.of(template), (float) studied(recipe) / recipe.samples(),
                        List.of(buffer));
            }
            @Override public List<MachineSettings.Def> settings() {
                if (isVault()) return List.of();
                if (separates()) return List.of(MachineSettings.RUN, MachineSettings.REDSTONE, MachineSettings.FEED);
                return List.of(MachineSettings.RUN, MachineSettings.REDSTONE, MachineSettings.EJECT, TARGET);
            }

            @Override public MachinePanel.State state() {
                if (!isVault() && !MachineSettings.running(this)) return MachineSettings.stopped(this);
                var mode = running && status.equals("working") ? MachinePanel.Kind.WORKING : MachinePanel.Kind.IDLE;
                return MachinePanel.State.of(mode, reading());
            }
        };
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (isVault()) {
            var contents = new CompoundTag();
            stock.entries().forEach(contents::putLong);
            tag.put("Atoms", contents);
            if (lastServed != null) tag.putLong("LastServed", lastServed.asLong());
        } else {
            var progress = new CompoundTag();
            studies.forEach(progress::putInt);
            tag.put("Studies", progress);
            tag.put("Inventory", items.serializeNBT(registries));
            tag.putString("Selected", selected);
            tag.putInt("Grade", grade);
            tag.putInt("Charge", charge);
            tag.putInt("Remaining", remaining);
            tag.putBoolean("Running", running);
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        checked = null;
        expanded = null;
        if (isVault()) {
            pending.clear();
            lastServed = tag.contains("LastServed") ? BlockPos.of(tag.getLong("LastServed")) : null;
            stock = new AtomStock();
            var contents = tag.getCompound("Atoms");
            for (var symbol : contents.getAllKeys()) stock.restore(symbol, contents.getLong(symbol));
        } else {
            studies.clear();
            var progress = tag.getCompound("Studies");
            for (var key : progress.getAllKeys()) studies.put(key, progress.getInt(key));
            items.deserializeNBT(registries, tag.getCompound("Inventory"));
            selected = tag.getString("Selected");
            grade = Math.clamp(tag.getInt("Grade"), 0, 6);
            charge = Math.clamp(tag.getInt("Charge"), 0, BUFFER);
            remaining = tag.getInt("Remaining");
            running = tag.getBoolean("Running");
        }
    }

    @Override public CompoundTag travelling(BlockEntity be, CompoundTag tag, HolderLookup.Provider registries) {
        tag.remove("formed");
        tag.remove("addons");
        tag.remove("rotation");
        tag.remove("Running");
        tag.remove("LastServed");
        tag.remove("Grade");
        return tag;
    }
}
