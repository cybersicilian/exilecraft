package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.pollution.PollutionData;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
 * A workshop table's state: the recipe shown, and the recipe being made (docs/workshops.md). A recipe needs its
 * appliance kinds in the workshop and a grid ring the worker's skill reaches. Making it takes the ingredients from the
 * worker's inventory and the workshop's storage, spends calories, and when done pops the result and byproducts out on
 * top and trains the recipe's skills (or the workshop's). A smoky recipe puts its smoke into the chunk's air; a recipe's
 * perks halve its time or smoke or add one more result for a worker who holds them. The Cook's Table is the kitchen's version of this, with
 * cooking's grade and stamps on top.
 */
public final class WorkshopTableBlockEntity extends BlockEntity {
    @Nullable private ResourceLocation shown;
    @Nullable private ResourceLocation working;
    private int ticksLeft, ticksTotal;
    @Nullable private UUID worker;

    public WorkshopTableBlockEntity(BlockPos pos, BlockState state) { super(Workshops.TABLE_BE.get(), pos, state); }

    WorkshopDomains.Domain domain() {
        String id = getBlockState().getBlock() instanceof WorkshopTableBlock t ? t.domain() : "workshop";
        return WorkshopDomains.INSTANCE.get(id);
    }

    Workshop.Layout scan() {
        WorkshopDomains.Domain d = domain();
        return WorkshopScanner.scan(level, worldPosition, d.prefix(),
                s -> s.getBlock() instanceof WorkshopTableBlock t && t.domain().equals(d.id()), d.maxBlocks(), d.heat());
    }

    static int ringCap(ServerPlayer p, WorkshopDomains.Domain d) {
        return SkillRules.ringCap(ExileSkills.level(p, Skill.named(d.skill())));
    }

    /** What this workshop can make for this worker, in id order. */
    List<WorkshopRecipes.Recipe> makeable(Workshop.Layout workshop, int ringCap) {
        List<WorkshopRecipes.Recipe> out = new ArrayList<>();
        for (WorkshopRecipes.Recipe r : WorkshopRecipes.WORKSHOPS.all(domain().id())) {
            if (Workshop.check(workshop, r.needs(), r.ring(), ringCap) == Workshop.Verdict.OK) out.add(r);
        }
        return out;
    }

    // ---- Interaction ---------------------------------------------------------------------------------------

    /** Steps to the next recipe this workshop can make, and shows a ghost of it over the table (then what it lacks). */
    void browse(ServerPlayer player) {
        if (busy(player)) return;
        Workshop.Layout workshop = scan();
        List<WorkshopRecipes.Recipe> options = makeable(workshop, ringCap(player, domain()));
        if (options.isEmpty()) {
            Cue.no(player, worldPosition);
            return;
        }
        int at = -1;
        for (int i = 0; i < options.size(); i++) if (options.get(i).id().equals(shown)) at = i;
        WorkshopRecipes.Recipe next = options.get((at + 1) % options.size());
        shown = next.id();
        setChanged();
        List<ItemStack> ghost = new ArrayList<>(next.results());
        if (!WorkshopCraft.has(next, WorkshopScanner.sources(level, workshop, player))) ghost.addAll(WorkshopCraft.icons(next));
        Cue.show(player, worldPosition, ghost.toArray(ItemStack[]::new));
    }

    /** Shows this recipe without stepping through the others (GameTests). */
    void choose(ResourceLocation id) {
        shown = id;
        setChanged();
    }

    /** Makes the recipe shown. */
    void make(ServerPlayer player) {
        if (busy(player)) return;
        WorkshopRecipes.Recipe r = shown == null ? null : WorkshopRecipes.WORKSHOPS.get(shown);
        if (r == null) {
            browse(player);
            return;
        }
        WorkshopDomains.Domain d = domain();
        Workshop.Layout workshop = scan();
        if (Workshop.check(workshop, r.needs(), r.ring(), ringCap(player, d)) != Workshop.Verdict.OK) {
            Cue.no(player, worldPosition);   // an appliance is missing, or the grid is too big for the worker's skill
            return;
        }
        List<IItemHandler> sources = WorkshopScanner.sources(level, workshop, player);
        if (!WorkshopCraft.has(r, sources)) {
            Cue.want(player, worldPosition, WorkshopCraft.icons(r).toArray(ItemStack[]::new));
            return;
        }
        if (!ExileXp.of(player).calories().trySpend(r.calories())) {
            Cue.spent(player);
            return;
        }
        WorkshopCraft.take(r, sources, false, rem -> player.getInventory().placeItemBackInInventory(rem), got -> {});
        working = r.id();
        double seconds = Workshop.workSeconds(r.seconds(), workshop, d.speedPerKind(), d.minTimeFactor());
        if (r.perk(WorkshopRecipes.Perk.HALF_TIME, id -> ExileSkills.has(player, id))) seconds /= 2;
        ticksLeft = (int) Math.ceil(seconds * 20);
        double smoke = r.smoke() * (r.perk(WorkshopRecipes.Perk.HALF_SMOKE, id -> ExileSkills.has(player, id)) ? 0.5 : 1);
        if (smoke > 0 && level instanceof ServerLevel sl) PollutionData.get(sl).add(ChunkPos.asLong(worldPosition), smoke);
        ticksTotal = Math.max(1, ticksLeft);
        worker = player.getUUID();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5f, 1.0f);
    }

    private boolean busy(ServerPlayer player) {
        if (working == null) return false;
        WorkshopRecipes.Recipe r = WorkshopRecipes.WORKSHOPS.get(working);
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, 1.0 - ticksLeft / (double) Math.max(1, ticksTotal),
                r == null ? ItemStack.EMPTY : r.result());
        return true;
    }

    // ---- Ticking -------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorkshopTableBlockEntity be) {
        if (be.working == null) return;
        if (be.ticksLeft % 20 == 0 && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
        if (--be.ticksLeft > 0) return;
        WorkshopRecipes.Recipe r = WorkshopRecipes.WORKSHOPS.get(be.working);
        if (r != null) {
            ServerPlayer p = be.worker == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(be.worker);
            List<ItemStack> out = r.results();
            if (p != null) {
                be.finish(p, r, out);
                if (level instanceof ServerLevel sl) Cue.done(sl, pos);
            }
            for (ItemStack s : out) Block.popResourceFromFace(level, pos, Direction.UP, s);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4f, 1.4f);
        }
        be.working = null;
        be.worker = null;
        be.ticksLeft = 0;
        be.setChanged();
    }

    /** The worker's share: one more result on the workshop's yield bonus, and the XP. A worker who left gets neither. */
    private void finish(ServerPlayer p, WorkshopRecipes.Recipe r, List<ItemStack> out) {
        WorkshopDomains.Domain d = domain();
        if (d.yieldStat() != null && level.random.nextDouble() < ExileSkills.bonus(p, d.yieldStat())) out.get(0).grow(1);
        if (r.perk(WorkshopRecipes.Perk.ONE_MORE, id -> ExileSkills.has(p, id))) out.get(0).grow(1);
        List<String> skills = r.skills().isEmpty() ? d.skills() : r.skills();
        double xp = r.xp() != null ? r.xp() : 4 + 2 * r.ingredients().size();
        for (String s : skills) {
            Skill skill = Skill.named(s);
            ExileXp.award(p, skill, xp);
            if (r.firstXp() > 0) ExileXp.awardFirst(p, skill, r.firstXp(), "workshop/" + r.id());
        }
    }

    // ---- Saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (shown != null) tag.putString("shown", shown.toString());
        if (working != null) {
            tag.putString("working", working.toString());
            tag.putInt("ticks", ticksLeft);
            tag.putInt("total", ticksTotal);
            if (worker != null) tag.putUUID("worker", worker);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        working = tag.contains("working") ? ResourceLocation.tryParse(tag.getString("working")) : null;
        ticksLeft = tag.getInt("ticks");
        ticksTotal = Math.max(ticksLeft, tag.getInt("total"));
        worker = tag.hasUUID("worker") ? tag.getUUID("worker") : null;
    }
}
