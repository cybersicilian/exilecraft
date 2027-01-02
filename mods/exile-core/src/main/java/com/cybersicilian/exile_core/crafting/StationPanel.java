package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile.rules.station.StationTier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * A ladder station's panel (#2556, docs/multiblock-look-and-panels.md § Part 2): a workbench, engineering bench or
 * grand assembly table, opened from the slate on its flank ({@link CraftingStumpBlock#PLATE}). State is the tier its
 * room carries and, when the block could stand higher, what the next tier lacks (its workroom, or a part, ghosted at the
 * bench); the gauges are the tier and the grid it works to. Recipe holds what lies on the grid, else the last recipe
 * worked, which a click lays out again from reach. Upgrades are the station's own four slots
 * ({@link StationTiers.Standing#upgrades}), Crew the bench itself, Record the crafts made here. The hand verbs (the
 * grid, the side, the shelf) stay on the bench. The slate shows the two gauges in the world (#2589), read again with
 * the tier ({@link #refreshSlate}); {@link #ladderState} and {@link #tierGauge} serve any station on a ladder.
 */
public final class StationPanel extends BlockEntityHost<CraftingStumpBlockEntity> {
    static final String KEY = "exile_core.station.panel.";
    private final StationTiers.Standing standing;

    StationPanel(CraftingStumpBlockEntity be, StationTiers.Standing standing) {
        super(be);
        this.standing = standing;
    }

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(standing.tier().act()); }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        StationTier tier = standing.tier();
        List<MachinePanel.Gauge> out = new ArrayList<>(2);
        out.add(tierGauge(be.getBlockState().getBlock().asItem(), standing));
        if (be.kind().tray()) {
            out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, be.getBlockState().getBlock().asItem(), tier.places() / 36f,
                    String.valueOf(tier.places()), "", KEY + "gauge.places"));
        } else {
            out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, be.getBlockState().getBlock().asItem(), tier.ring() / 6f,
                    tier.ring() + "x" + tier.ring(), "", KEY + "gauge.ring"));
        }
        return out;
    }

    /** The slate on the bench's right flank ({@link CraftingStumpBlock#PLATE}: 6 texels square, its middle 7 up). */
    static final MachinePlates.Mount SLATE = MachinePlates.Mount.ofTexels(0.45f, 7, 0);

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.EAST, SLATE)); }

    /** Reads a station's slate again as its tier is read ({@link CraftingStumpBlockEntity#refreshTier}); off a ladder, none. */
    static void refreshSlate(CraftingStumpBlockEntity be, Optional<StationTiers.Standing> standing) {
        if (standing.isPresent()) new StationPanel(be, standing.get()).refreshPlate();
        else BlockPlates.refresh(be, Optional.empty());
    }

    @Override
    public MachinePanel.State state() {
        if (!be.result().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.laid", be.result().getHoverName()));
        return ladderState(be.getLevel(), be.getBlockPos(), standing);
    }

    /** The ladder's gauge for any station on one: the tier its room carries of the ladder's top (the smithy's too). */
    public static MachinePanel.Gauge tierGauge(Item icon, StationTiers.Standing standing) {
        int top = standing.ladder().top();
        return new MachinePanel.Gauge(Cue.Gauge.PROGRESS, icon, standing.built() / (float) top, standing.built() + "/" + top, "", KEY + "gauge.tier");
    }

    /**
     * The State band of any station on a ladder with nothing in hand (the benches here, the smithy's anvil in Exile
     * Tinkers, #2589): what the next tier the block could stand at lacks (its workroom, or a part, ghosted at the
     * station), else the tier it stands at.
     */
    public static MachinePanel.State ladderState(Level level, BlockPos at, StationTiers.Standing standing) {
        return ladderState(level, at, standing, false);
    }

    private static MachinePanel.State ladderState(Level level, BlockPos at, StationTiers.Standing standing, boolean compact) {
        StationLadder ladder = standing.ladder();
        if (standing.built() < standing.blockRank()) {
            StationTier next = ladder.tier(standing.built() + 1);
            if (next.workroom() && !standing.workroom())
                return MachinePanel.State.of(MachinePanel.Kind.STARVED, compact
                        ? Component.translatableWithFallback(KEY + "next.room", "Enclose a dedicated workroom")
                        : Component.translatable(KEY + "why.workroom", next.rank()))
                        .pointing(at, ItemStack.EMPTY);
            Set<String> missing = new TreeSet<>(next.parts());
            missing.removeAll(StationTiers.kinds(level, at, ladder));
            if (!missing.isEmpty()) {
                String first = missing.iterator().next();
                return MachinePanel.State.of(MachinePanel.Kind.STARVED,
                        compact ? Component.translatableWithFallback(KEY + "next.part", "Needs %s", name(ladder, first))
                                : Component.translatable(KEY + "why.parts", next.rank(), names(ladder, missing)))
                        .pointing(at, stack(ladder, first));
            }
        } else {
            var upgrade = ladder.upgrade(standing.tier().station());
            if (upgrade.isPresent()) {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(upgrade.get().station()));
                if (item != net.minecraft.world.item.Items.AIR)
                    return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatableWithFallback(
                            KEY + "why.upgrade", "Upgrade to %s", item.getDescription())).pointing(at, new ItemStack(item));
            }
        }
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.idle", standing.built(), ladder.top()));
    }

    /** Show the same next step as the slate, even when the target is several tiers away. */
    static void explainTier(ServerPlayer player, CraftingStumpBlockEntity be, int ring, int places) {
        int rank = TierWork.standing(be).map(s -> s.ladder().needs(ring, places).orElse(0)).orElse(0);
        explainTier(player, be, rank);
    }

    static void explainTier(ServerPlayer player, CraftingStumpBlockEntity be, int rank) {
        var standing = TierWork.standing(be);
        if (standing.isEmpty() || rank <= standing.get().built() || rank > standing.get().ladder().top()) {
            Cue.no(player, be.getBlockPos(), Why.PLACE);
            return;
        }
        var s = standing.get();
        MachinePanel.State next = ladderState(player.serverLevel(), be.getBlockPos(), s, true);
        Component label = Component.translatableWithFallback(KEY + "tier_gap", "Tier %s → %s  %s",
                s.built(), rank, next.why());
        Cue.upgrade(player, be.getBlockPos(), label, next.wanted());
    }

    @Override
    public MachinePanel.Recipe recipe() {
        if (!be.result().isEmpty()) return new MachinePanel.Recipe(List.of(be.result().copy()), false);
        ItemStack last = lastResult();
        return last.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(List.of(last), false, be.gridEmpty());
    }

    /** A click on the last recipe lays one set of it out from the player and the storage in reach. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.PICK.equals(action) || be.last() == null || !be.gridEmpty()) return false;
        boolean laid = RecipeRack.layOut(player, be, be.last(), 1) > 0;
        if (!laid) Cue.no(player, be.getBlockPos(), com.cybersicilian.exile_core.cue.Why.MISSING);
        return laid;
    }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() {
        return be.kind().tray()
                ? new MultiblockDefinition.UpgradeSpec(MachineUpgrades.DEFAULT_SLOTS, standing.tier().act())
                : NO_UPGRADES;
    }

    @Override
    public java.util.Set<String> upgradeKinds() {
        return StationTiers.TRAY_UPGRADE_KINDS;
    }

    @Override
    public Optional<BlockPos> workCell() { return Optional.of(be.getBlockPos()); }

    private ItemStack lastResult() {
        ResourceLocation id = be.last();
        if (id == null || be.getLevel() == null) return ItemStack.EMPTY;
        return be.getLevel().getRecipeManager().byKey(id)
                .map(h -> h.value().getResultItem(be.getLevel().registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }

    /** The missing parts' names, joined: a formed machine by its name, a part kind by the first block of its tag. */
    private static Component names(StationLadder ladder, Set<String> kinds) {
        MutableComponent out = Component.empty();
        boolean firstOne = true;
        for (String k : kinds) {
            if (!firstOne) out.append(", ");
            firstOne = false;
            out.append(name(ladder, k));
        }
        return out;
    }

    private static Component name(StationLadder ladder, String kind) {
        if (kind.startsWith(StationTiers.FORMED)) {
            ResourceLocation id = ResourceLocation.tryParse(kind.substring(StationTiers.FORMED.length()));
            if (id != null) return Component.translatable(id.getNamespace() + ".multiblock." + id.getPath());
        }
        if (kind.equals(StationTiers.OPEN_SKY)) return Component.translatableWithFallback(KEY + "part.open_sky", "open sky above it");
        Optional<Block> block = block(ladder, kind);
        return block.isPresent() ? block.get().getName() : Component.literal(kind.replace('_', ' '));
    }

    private static ItemStack stack(StationLadder ladder, String kind) {
        return block(ladder, kind).map(b -> new ItemStack(b)).orElse(ItemStack.EMPTY);
    }

    /** The first block of the part kind's tag ({@code exile_core:workshop/<domain>/<kind>}). */
    private static Optional<Block> block(StationLadder ladder, String kind) {
        if (kind.startsWith(StationTiers.FORMED)) return Optional.empty();
        TagKey<Block> tag = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + ladder.domain() + "/" + kind));
        return BuiltInRegistries.BLOCK.getTag(tag).flatMap(set -> set.stream().findFirst()).map(h -> h.value());
    }
}
