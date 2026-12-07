package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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
 */
public final class Batch {
    private final ResourceLocation recipe;
    private final String domain;
    private final BlockPos table;
    /** The worker's id ({@link Characters#idOf}): a character's, or a townsperson's own. */
    @Nullable private final UUID worker;
    private final int ticksTotal;
    private int ticksLeft;

    Batch(ResourceLocation recipe, String domain, BlockPos table, @Nullable UUID worker, int ticks) {
        this.recipe = recipe;
        this.domain = domain;
        this.table = table.immutable();
        this.worker = worker;
        this.ticksTotal = Math.max(1, ticks);
        this.ticksLeft = ticksTotal;
    }

    private Batch(ResourceLocation recipe, String domain, BlockPos table, @Nullable UUID worker, int total, int left) {
        this.recipe = recipe;
        this.domain = domain;
        this.table = table;
        this.worker = worker;
        this.ticksTotal = Math.max(1, total);
        this.ticksLeft = left;
    }

    @Nullable
    public WorkshopRecipes.Recipe recipe() {
        return WorkshopRecipes.WORKSHOPS.get(recipe);
    }

    public BlockPos table() { return table; }

    public String domain() { return domain; }

    public int ticksLeft() { return ticksLeft; }

    /** How far along it is, 0 to 1. */
    public double progress() { return 1.0 - ticksLeft / (double) ticksTotal; }

    /** One tick of work on its own; true when it is done. */
    boolean tick() { return --ticksLeft <= 0; }

    /** A stroke of hand work: takes {@code share} of the whole time off. */
    void stroke(double share) { ticksLeft = Workshop.afterStroke(ticksLeft, ticksTotal, share); }

    /** The products, with the worker's share: one more on the workshop's yield bonus or a perk, and the XP. */
    List<ItemStack> finish(ServerLevel level) {
        WorkshopRecipes.Recipe r = recipe();
        if (r == null) return List.of();
        if (level.isLoaded(table) && level.getBlockEntity(table) instanceof WorkshopTableBlockEntity t)
            com.cybersicilian.exile_core.multiblock.panel.MachineRecord.add(
                    com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost.store(t), 1);   // the room panel's Record (#2589)
        List<ItemStack> out = r.results();
        ServerPlayer p = worker == null ? null : Characters.awake(level.getServer(), worker);
        if (p == null) return out;   // a townsperson's batch, or a worker who left or sleeps: the products, no share
        WorkshopDomains.Domain d = WorkshopDomains.INSTANCE.get(domain);
        if (d.yieldStat() != null && level.random.nextDouble() < ExileSkills.bonus(p, d.yieldStat())) out.get(0).grow(1);
        if (r.perk(WorkshopRecipes.Perk.ONE_MORE, id -> ExileSkills.has(p, id))) out.get(0).grow(1);
        List<String> skills = r.skills().isEmpty() ? d.skills() : r.skills();
        double xp = r.xp() != null ? r.xp() : 4 + 2 * r.ingredients().size();
        for (String s : skills) {
            Skill skill = Skill.named(s);
            ExileXp.award(p, skill, xp);
            if (r.firstXp() > 0) ExileXp.awardFirst(p, skill, r.firstXp(), "workshop/" + r.id());
        }
        return out;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("recipe", recipe.toString());
        t.putString("domain", domain);
        t.put("table", NbtUtils.writeBlockPos(table));
        if (worker != null) t.putUUID("worker", worker);
        t.putInt("total", ticksTotal);
        t.putInt("left", ticksLeft);
        return t;
    }

    @Nullable
    static Batch load(CompoundTag t) {
        ResourceLocation id = ResourceLocation.tryParse(t.getString("recipe"));
        if (id == null) return null;
        BlockPos table = NbtUtils.readBlockPos(t, "table").orElse(BlockPos.ZERO);
        return new Batch(id, t.getString("domain"), table, t.hasUUID("worker") ? t.getUUID("worker") : null,
                t.getInt("total"), t.getInt("left"));
    }
}
