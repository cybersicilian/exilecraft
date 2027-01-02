package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** A hanging bag stays in the world. The return site, drainage and departure belong to a character. */
public final class CampSkills {
    private CampSkills() {}
    static final String BAG = "bearBag";
    private static final String CAMP = "wildCamp", DRAIN = "campDrain", HIDDEN = "campExit";

    static boolean use(ServerPlayer p, BlockPos at, BlockState block, ItemStack held) {
        if (held.isEmpty() || !allowed(p, at) || Locks.keepsOut(p.serverLevel(), at, p)) return false;
        if (held.has(DataComponents.FOOD) && (block.is(BlockTags.LOGS) || block.is(BlockTags.LEAVES))
                && has(p, "bushcraft.bear_bag") && !p.getAbilities().instabuild) {
            var saved = held.save(p.registryAccess());
            if (!FieldSites.mark(p, at, BAG)) return false;
            FieldMarks.get(p.serverLevel()).sites.get(at.asLong()).put("food", saved);
            held.setCount(0);
            credit(p, at, BAG);
            return true;
        }
        if (held.is(ItemTags.SHOVELS) && bed(block) && has(p, "bushcraft.trench_the_tent")) {
            if (drained(p) && state(p).getCompound(DRAIN).getLong("site") == at.asLong()) return false;
            var drain = location(p, at);
            drain.putLong("until", p.level().getGameTime() + 24000);
            state(p).put(DRAIN, drain);
            Beats.beat(p, WorkBeat.TILL, "field");
            held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            credit(p, at, DRAIN);
            return true;
        }
        return CampfireBlock.isLitCampfire(block) && has(p, "bushcraft.camp_kitchen") && cook(p, at, block, held);
    }

    static boolean bag(ServerLevel level, BlockPos at, BlockState block, CompoundTag site) {
        if (!name(block).equals(site.getString("block"))) {
            Block.popResource(level, at, ItemStack.parseOptional(level.registryAccess(), site.getCompound("food")));
            return false;
        }
        if (level.getGameTime() % 60 == 0 && Characters.awake(level.getServer(), site.getUUID("owner")) instanceof ServerPlayer p
                && p.level() == level && p.blockPosition().closerThan(at, 10))
            Cue.show(p, at, ItemStack.parseOptional(level.registryAccess(), site.getCompound("food")));
        return true;
    }

    static boolean take(ServerPlayer p, BlockPos at, CompoundTag site) {
        ServerLevel level = p.serverLevel();
        if (!Characters.is(p, site.getUUID("owner")) || !allowed(p, at) || Locks.keepsOut(level, at, p)
                || !name(level.getBlockState(at)).equals(site.getString("block"))) return false;
        var food = ItemStack.parseOptional(level.registryAccess(), site.getCompound("food"));
        var marks = FieldMarks.get(level);
        if (food.isEmpty() || !marks.sites.remove(at.asLong(), site)) return false;
        marks.setDirty();
        p.getInventory().placeItemBackInInventory(food);
        Cue.done(level, at);
        return true;
    }

    private static boolean bed(BlockState block) {
        return block.is(NicheActs.BEDROLLS) || block.is(BlockTags.BEDS);
    }

    private static CompoundTag location(ServerPlayer p, BlockPos at) {
        CompoundTag tag = new CompoundTag();
        tag.putString("world", p.level().dimension().location().toString());
        tag.putLong("site", at.asLong());
        return tag;
    }

    private static boolean nearby(ServerPlayer p, CompoundTag tag, BlockPos at, int radius) {
        return p.level().dimension().location().toString().equals(tag.getString("world"))
                && BlockPos.of(tag.getLong("site")).distSqr(at) <= radius * radius;
    }

    /** Only excludes new rain exposure. Water and drying times still use BodyTemperature. */
    public static boolean drained(ServerPlayer p) {
        var d = state(p).getCompound(DRAIN);
        if (p.level().getGameTime() >= d.getLong("until") || !nearby(p, d, p.blockPosition(), 3)) return false;
        var at = BlockPos.of(d.getLong("site"));
        return p.level().hasChunkAt(at) && bed(p.level().getBlockState(at));
    }

    /** One dish occupies one of four grill slots. Debit its share of burn time before handing it over. */
    static int fuel(int ticks, int ticksPerUnit) {
        return Math.max(1, (int)Math.ceil(ticks / (4.0 * Math.max(1, ticksPerUnit))));
    }

    private static boolean cook(ServerPlayer p, BlockPos at, BlockState block, ItemStack held) {
        var level = p.serverLevel();
        if (!(level.getBlockEntity(at) instanceof CampfireBlockEntity fire) || held.hasCraftingRemainingItem()
                || FoodStacks.stage(held, FoodStacks.today(level)) == Spoilage.Stage.ROTTEN) return false;
        var one = new SingleRecipeInput(held.copyWithCount(1));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, one, level);
        if (recipe.isEmpty()) return false;
        var dish = recipe.get().value().assemble(one, level.registryAccess());
        if (dish.isEmpty() || !dish.has(DataComponents.FOOD) || ItemStack.isSameItem(dish, held)) return false;
        var store = CampfireFuel.of(fire);
        int cost = fuel(recipe.get().value().getCookingTime(), FuelTable.campfireTicksPerUnit());
        if (store.exile$fuel() < cost) return false;
        if (!p.getAbilities().instabuild) {
            held.shrink(1);
            store.exile$setFuel(store.exile$fuel() - cost);
            if (store.exile$fuel() == 0) CampfireFuel.goOut(level, at, block, fire);
            else CampfireFuel.sync(level, at, block);
        }
        p.getInventory().placeItemBackInInventory(Cooking.dishCooked(p, dish, level, null));
        level.sendParticles(ParticleTypes.SMOKE, at.getX()+.5, at.getY()+.8, at.getZ()+.5, 6, .2, .2, .2, .02);
        credit(p, at, "campKitchen");
        return true;
    }

    public static void rest(ServerPlayer p, BlockPos bed) {
        var old = state(p).getCompound(CAMP);
        boolean same = nearby(p, old, bed, 12);
        long day = LocalSky.localDayAt(p.serverLevel(), bed);
        var camp = location(p, same ? BlockPos.of(old.getLong("site")) : bed);
        int nights = same ? old.getInt("nights") : 0;
        if (!same || day != old.getLong("day")) nights++;
        camp.putInt("nights", Math.min(3, nights));
        camp.putLong("day", day);
        camp.putBoolean("packed", same && day == old.getLong("day") && old.getBoolean("packed"));
        state(p).put(CAMP, camp);
    }

    static void haunt(ServerPlayer p) {
        var camp = state(p).getCompound(CAMP);
        if (camp.getInt("nights") < 3 || camp.getBoolean("packed") || !nearby(p, camp, p.blockPosition(), 12)) return;
        var at = BlockPos.of(camp.getLong("site"));
        for (Animal a : near(p, Animal.class, 14)) {
            if (a instanceof OwnableEntity pet && pet.getOwnerUUID() != null || a.isLeashed() || a.isPassenger()
                    || a.isVehicle() || a.getTarget() != null || a.getLastHurtByMob() != null
                    || a.hasCustomName() || a.isInLove() || !a.blockPosition().closerThan(at, 16)) continue;
            if (!a.blockPosition().closerThan(at, 5)) a.getNavigation().moveTo(at.getX()+.5, at.getY(), at.getZ()+.5, .9);
        }
    }

    static void strike(ServerPlayer p, BlockPos pos, BlockState block) {
        if (!(bed(block) || block.is(BlockTags.CAMPFIRES)) || !allowed(p, pos)) return;
        var camp = state(p).getCompound(CAMP);
        if (!nearby(p, camp, pos, 12) || camp.getBoolean("packed")) return;
        var level = p.serverLevel();
        var server = level.getServer();
        var at = pos.immutable();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount() + 1, () -> {
            if (!p.isAlive() || p.serverLevel() != level || !level.hasChunkAt(at) || level.getBlockState(at).is(block.getBlock())
                    || !camp.equals(state(p).getCompound(CAMP)) || camp.getBoolean("packed")) return;
            camp.putBoolean("packed", true);
            start(p, HIDDEN, 2400);
            for (Mob m : near(p, Mob.class, 24)) if (m.getTarget() == p && hidden(p, m)) m.setTarget(null);
            credit(p, at, "leaveNoTrace");
        }));
    }

    static boolean hidden(ServerPlayer p, Mob mob) {
        return active(p, HIDDEN) && has(p, "bushcraft.leave_no_trace") && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    static void reveal(ServerPlayer p) {
        if (active(p, HIDDEN)) state(p).remove(HIDDEN);
    }

    private static void credit(ServerPlayer p, BlockPos at, String key) {
        Cue.done(p.serverLevel(), at);
        ExileXp.awardFirst(p, Skill.named("bushcraft"), 4, key + ":" + LocalSky.localDayAt(p.serverLevel(), at));
    }
}
