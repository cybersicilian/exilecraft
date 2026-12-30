package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One batch being worked (docs/workshops-in-the-world.md): the recipe, the time left, who started it and the table
 * that planned it. A Core appliance holds it while it works (#1156); a batch whose appliances are all other mods'
 * stays on the table, as before. It runs down on its own in its full time; a stroke of hand work takes time off it
 * (#1158), so it can only ever finish sooner.
 *
 * <p>The lab is the first process hub (#2669, docs/process-command-centers.md): a batch is a {@link ProcessJob}. One an
 * appliance takes is carried there first by the hub's courier ({@link #carry}, at walking pace from the table), then
 * worked in the full time, then waits to be collected; the panel's Jobs band shows each stage. The carry adds time and
 * never takes any off the work.
 */
public final class Batch {
    private final ResourceLocation recipe;
    private final String domain;
    private final BlockPos table;
    /** The worker's id ({@link Characters#idOf}): a character's, or a townsperson's own. */
    @Nullable private final UUID worker;
    /** The work stage's full time. */
    private final int ticksTotal;
    /** The stages: a carry (once an appliance takes it), the work, the collect. */
    private ProcessJob job;
    // Null only for jobs saved before yield was fixed at the start of the batch.
    @Nullable private Integer bonusSlot;

    void reserveYield(WorkshopRecipes.Recipe r, @Nullable ServerPlayer player) {
        bonusSlot = yieldSlot(r, player);
    }

    private static int yieldSlot(WorkshopRecipes.Recipe r, @Nullable ServerPlayer player) {
        if (player == null || !r.perk(WorkshopRecipes.Perk.ONE_MORE, id -> ExileSkills.has(player, id))) return -1;
        if (!r.perks().containsKey("chemistry.clean_cupel")) return 0;
        var output = r.results();
        for (int i = 0; i < output.size(); i++) {
            if (BuiltInRegistries.ITEM.getKey(output.get(i).getItem()).getPath().equals("silver_nugget")) return i;
        }
        return -1;
    }

    private static void extra(List<ItemStack> output, int slot) {
        if (slot < 0 || slot >= output.size()) return;
        ItemStack stack = output.get(slot);
        if (stack.getCount() < stack.getMaxStackSize()) stack.grow(1);
        else output.add(stack.copyWithCount(1));
    }


    Batch(ResourceLocation recipe, String domain, BlockPos table, @Nullable UUID worker, int ticks) {
        this.recipe = recipe;
        this.domain = domain;
        this.table = table.immutable();
        this.worker = worker;
        this.ticksTotal = Math.max(1, ticks);
        this.job = ProcessJob.of(stages(0, station(recipe), ticksTotal));
    }

    private Batch(ResourceLocation recipe, String domain, BlockPos table, @Nullable UUID worker, int total, ProcessJob job) {
        this.recipe = recipe;
        this.domain = domain;
        this.table = table;
        this.worker = worker;
        this.ticksTotal = Math.max(1, total);
        this.job = job;
    }

    /** The stages of a batch: a carry of {@code carry} ticks (none at 0), the work at {@code station}, the collect. */
    private static List<ProcessJob.Stage> stages(int carry, String station, int work) {
        ProcessJob.Stage w = ProcessJob.Stage.work(station, work), c = ProcessJob.Stage.collect();
        return carry > 0 ? List.of(ProcessJob.Stage.carry(carry), w, c) : List.of(w, c);
    }

    /** The appliance kind the recipe needs first, naming the work stage on the board. */
    private static String station(ResourceLocation id) {
        WorkshopRecipes.Recipe r = WorkshopRecipes.WORKSHOPS.get(id);
        return r == null || r.needs().isEmpty() ? "work" : r.needs().get(0);
    }

    /** Its stages, for the stage board. */
    public ProcessJob job() { return job; }

    /** The hub's courier carries it to an appliance first: {@code ticks} of walking before the work starts. */
    void carry(int ticks) {
        if (ticks > 0 && !job.at(ProcessJob.Kind.CARRY)) job = job.withCarry(ticks);
    }

    /** Whether the courier is still carrying it to its appliance. */
    public boolean carrying() { return job.at(ProcessJob.Kind.CARRY); }

    @Nullable
    public WorkshopRecipes.Recipe recipe() {
        return WorkshopRecipes.WORKSHOPS.get(recipe);
    }

    public BlockPos table() { return table; }

    public String domain() { return domain; }

    /** Ticks of work left: all of it while it is carried, none once the work is done. */
    public int ticksLeft() {
        if (job.at(ProcessJob.Kind.WORK)) return job.left();
        return carrying() ? ticksTotal : 0;
    }

    /** How far the work is along, 0 to 1 (0 while it is carried). */
    public double progress() { return 1.0 - ticksLeft() / (double) ticksTotal; }

    /** One tick: the carry, then the work, running down on its own; true on the tick the work is done. */
    boolean tick() {
        ProcessJob.Stage ended = job.tick();
        return ended != null && ended.kind() == ProcessJob.Kind.WORK;
    }

    /** A stroke of hand work: takes {@code share} of the work's whole time off; false while it is carried or stopped. */
    boolean stroke(double share) { return job.stroke(share); }

    /** Stops it for {@code why} (an id under {@code exile_core.hub.why.}), or lets it run on; true when that changed. */
    boolean hold(@Nullable String why) {
        if (java.util.Objects.equals(why, job.stopped())) return false;
        if (why == null) job.resume();
        else job.stop(why);
        return true;
    }

    /** The products, with the worker's share: one more on the workshop's yield bonus or a perk, and the XP. */
    List<ItemStack> finish(ServerLevel level) {
        WorkshopRecipes.Recipe r = recipe();
        if (r == null) return List.of();
        if (level.isLoaded(table) && level.getBlockEntity(table) instanceof WorkshopTableBlockEntity t)
            com.cybersicilian.exile_core.multiblock.panel.MachineRecord.add(
                    com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost.store(t), 1);   // the room panel's Record (#2589)
        List<ItemStack> out = r.results();
        ServerPlayer p = worker == null ? null : Characters.awake(level.getServer(), worker);
        extra(out, bonusSlot != null ? bonusSlot : yieldSlot(r, p));
        if (p == null) return out;   // no online XP or secondary bonuses
        WorkshopDomains.Domain d = WorkshopDomains.INSTANCE.get(domain);
        if (d.yieldStat() != null && level.random.nextDouble() < ExileSkills.bonus(p, d.yieldStat())) extra(out, 0);
        // the table's tier (#2133): finer work wastes less, a chance of one more by the grade it gives this worker
        if (!out.isEmpty() && out.get(0).getMaxStackSize() > 1 && level.random.nextDouble() < StationLadder.extraChance(grade(level, table, p)))
            extra(out, 0);
        if (domain.equals("lab") && r.needs().stream().anyMatch(n -> n.equals("cupel") || n.equals("hearth") || n.equals("retort")))
            for (var item : out) com.cybersicilian.exile_core.chemistry.ChemistryPerks.stampAssay(p, item, 0);
        ForgeQuality made = grade(level, table, p);
        for (ItemStack o : out) com.cybersicilian.exile_core.storage.StorageGrade.stamp(o, made);   // a store comes out at the table's grade (#3436)
        List<String> skills = r.skills().isEmpty() ? d.skills() : r.skills();
        double xp = r.xp() != null ? r.xp() : 4 + 2 * r.ingredients().size();
        for (String s : skills) {
            Skill skill = Skill.named(s);
            ExileXp.award(p, skill, xp);
            if (r.firstXp() > 0) ExileXp.awardFirst(p, skill, r.firstXp(), "workshop/" + r.id());
        }
        return out;
    }

    /**
     * The grade a batch {@code p} works at the table at {@code table} comes out at (#2133, docs/crafting-stations.md):
     * the tier its room carries ({@code station_ladders/<family>.json}), no higher than their act allows, one grade
     * lower per ten levels short of the tier's skill. Plain for a table on no ladder.
     */
    static ForgeQuality grade(ServerLevel level, BlockPos table, ServerPlayer p) {
        if (!level.isLoaded(table)) return ForgeQuality.PLAIN;
        ResourceLocation station = BuiltInRegistries.BLOCK.getKey(level.getBlockState(table).getBlock());
        return StationTiers.at(level, table, station)
                .map(s -> s.ladder().grade(s.built(), s.usable(p), s.skillLevel(p)))
                .orElse(ForgeQuality.PLAIN);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("recipe", recipe.toString());
        if (bonusSlot != null) t.putInt("bonusSlot", bonusSlot);
        t.putString("domain", domain);
        t.put("table", NbtUtils.writeBlockPos(table));
        if (worker != null) t.putUUID("worker", worker);
        t.putInt("total", ticksTotal);
        t.putInt("left", job.left());
        t.putInt("stage", job.index());
        if (job.stages().get(0).kind() == ProcessJob.Kind.CARRY) t.putInt("carry", job.stages().get(0).ticks());
        if (job.stopped() != null) t.putString("stopped", job.stopped());
        return t;
    }

    @Nullable
    static Batch load(CompoundTag t) {
        ResourceLocation id = ResourceLocation.tryParse(t.getString("recipe"));
        if (id == null) return null;
        BlockPos table = NbtUtils.readBlockPos(t, "table").orElse(BlockPos.ZERO);
        int total = Math.max(1, t.getInt("total"));
        // A batch saved before the hub (#2669) has no stage: it is at its work, with "left" of it to go.
        ProcessJob job = ProcessJob.restore(stages(t.getInt("carry"), station(id), total), t.getInt("stage"), t.getInt("left"),
                t.getString("stopped"));
        Batch restored = new Batch(id, t.getString("domain"), table, t.hasUUID("worker") ? t.getUUID("worker") : null, total, job);
        if (t.contains("bonusSlot")) restored.bonusSlot = t.getInt("bonusSlot");
        return restored;
    }
}
