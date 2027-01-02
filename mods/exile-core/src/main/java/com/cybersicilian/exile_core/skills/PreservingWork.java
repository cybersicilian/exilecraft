package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.larder.CuringRack;
import com.cybersicilian.exile_core.hunt.pelt.SaltRecipe;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryStorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

/** The paid portion lives at the support. The display is only a view of that portion. */
final class PreservingWork {
    private static final String DRY = "beam_drying", BRINE = "fish_brine";
    private static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, ResourceLocation.parse("exile_core:tea_herbs"));
    private static final TagKey<Item> PEPPERS = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:crops/pepper"));

    static void init() {
        recipe("preserving.hang_to_dry", "herbs or peppers and a clear space beneath a log or beam",
                "Hang one bunch. Return empty-handed after a day to take it down.",
                c -> c.edit() && (c.s.is(BlockTags.LOGS) || c.at(".*beam")) &&
                        (c.h.isEmpty() ? ready(c,DRY) || legacy(c) : dryable(c.h) && c.l.isEmptyBlock(c.b.below())),
                c -> c.h.isEmpty() ? take(c,DRY) : leave(c,DRY,c.h,24000));
        recipe("preserving.brine", "a brine bucket, raw fish in the other hand and an empty cauldron",
                "Soak one fish. Return empty-handed after three days for the cured fish.",
                c -> c.edit() && c.s.is(Blocks.CAULDRON) && (c.h.isEmpty() ? ready(c,BRINE)
                        : c.h.is(Brine.BUCKET.get()) && c.o.is(SaltRecipe.RAW_FISH) && !c.o.has(ExileFood.CURED.get())),
                c -> c.h.isEmpty() ? take(c,BRINE) : leave(c,BRINE,c.o,(long)(24000*Curing.CURE_DAYS)));
        recipe("preserving.waxed_rind", "honeycomb and off-hand cheese or sausage",
                "Wax one portion. Hang it on a larder hook to pause spoilage in any room.",
                c -> c.h.is(Items.HONEYCOMB) && CuringRack.waxable(c.o) && !CuringRack.waxed(c.o) && soundFood(c.l,c.o),
                c -> {
                    ItemStack cut = GiftDelivery.stamped(c.l,c.o.split(1));
                    OddJobsWaveNinePerks.markPreserved(cut,OddJobsWaveNinePerks.WAXED_RIND_KEY);
                    c.h.shrink(1);
                    give(c.p,cut);
                    return true;
                });
        recipe("preserving.pot_in_fat", "cooked meat, off-hand fat and an empty crock",
                "Pack one portion under fat in the crock.",
                c -> c.edit() && c.s.is(PotteryRegistry.CROCK.get()) && c.h.is(Tags.Items.FOODS_COOKED_MEAT)
                        && (marked(c.o,"fat") || c.off(".*fat")) && !c.h.has(ExileFood.CURED.get()),
                c -> c.l.getBlockEntity(c.b) instanceof PotteryStorageBlockEntity crock && pot(c,crock));
    }

    private static boolean pot(PerkAction c, PotteryStorageBlockEntity crock) {
        var slots = crock.handler();
        for (int i=0;i<slots.getSlots();i++) if (!slots.getStackInSlot(i).isEmpty()) return false;
        var cut = FieldCraft.portion(c,true);
        if (cut.isEmpty() || !slots.insertItem(0,cut,true).isEmpty() || !slots.insertItem(0,cut,false).isEmpty()) return false;
        c.h.shrink(1);
        c.o.shrink(1);
        crock.setSealed(true);
        return true;
    }

    private static boolean soundFood(ServerLevel level, ItemStack portion) {
        return FoodStacks.stage(portion,FoodStacks.today(level)).ordinal() <= Spoilage.Stage.GOOD.ordinal();
    }

    private static boolean pepper(ItemStack s) {
        return s.is(PEPPERS) || is(s,"((chili|chilli|bell|red|green|yellow|hot|black|sweet)_)*pepper");
    }

    private static boolean dryable(ItemStack s) {
        return !marked(s,"dried") && (s.is(HERBS) || is(s,"(fresh_|wild_)?herbs?") || pepper(s));
    }

    static boolean batch(String kind) { return DRY.equals(kind) || BRINE.equals(kind); }

    private static boolean legacy(PerkAction c) {
        return c.data.contains("beam") && c.data.getString("beamWorld").equals(c.l.dimension().location().toString())
                && c.data.getLong("beam")==c.b.asLong() && !active(c.p,"drying");
    }

    private static boolean ready(PerkAction c,String kind) {
        var t = FieldMarks.get(c.l).sites.get(c.b.asLong());
        return t != null && kind.equals(t.getString("kind")) && Characters.is(c.p,t.getUUID("owner"))
                && name(c.s).equals(t.getString("block")) && c.now >= t.getLong("end");
    }

    private static boolean take(PerkAction c,String kind) {
        if (!ready(c,kind)) {
            if (!kind.equals(DRY) || !legacy(c)) return false;
            c.data.remove("beam");
            c.data.remove("beamWorld");
            give(c.p,new ItemStack(CampfireRegistry.DRIED_HERBS.get()));
            return true;
        }
        var marks = FieldMarks.get(c.l);
        var t = marks.sites.remove(c.b.asLong());
        marks.setDirty();
        tick(c.l,c.b,t);
        give(c.p,readPortion(c.l,t));
        return true;
    }

    private static boolean leave(PerkAction c,String kind,ItemStack input,long duration) {
        if (!soundFood(c.l,input)) return false;
        ItemStack cut = GiftDelivery.stamped(c.l,input.copyWithCount(1));
        var saved = cut.save(c.l.registryAccess());
        if (!FieldMarks.place(c,kind,1,duration)) return false;
        var t = FieldMarks.get(c.l).sites.get(c.b.asLong());
        t.put("portion",saved);
        if (kind.equals(BRINE)) {
            c.o.shrink(1);
            give(c.p,new ItemStack(Items.BUCKET));
        }
        var model = EntityType.ITEM_DISPLAY.create(c.l);
        if (model != null) {
            model.getSlot(0).set(cut);
            model.getPersistentData().putLong(GemAdornments.DISPLAY,c.b.asLong());
            model.setPos(c.b.getCenter().add(0,kind.equals(DRY) ? -.78 : .34,0));
            if (kind.equals(BRINE)) model.setXRot(90);
            if (c.l.addFreshEntity(model)) t.putUUID("entity",model.getUUID());
        }
        return true;
    }

    private static ItemStack readPortion(ServerLevel l,CompoundTag t) {
        return ItemStack.parseOptional(l.registryAccess(),t.getCompound("portion"));
    }

    static boolean tick(ServerLevel l,BlockPos pos,CompoundTag t) {
        if (!name(l.getBlockState(pos)).equals(t.getString("block"))) {
            Block.popResource(l,pos,readPortion(l,t));
            return false;
        }
        if (t.getBoolean("done") || l.getGameTime()<t.getLong("end")) return true;
        var cut = readPortion(l,t);
        if (cut.isEmpty()) return false;
        if (BRINE.equals(t.getString("kind"))) {
            cut.set(ExileFood.CURED.get(), Unit.INSTANCE);
            OddJobsWaveNinePerks.markPreserved(cut,OddJobsWaveNinePerks.BRINED_KEY);
        } else if (pepper(cut)) mark(cut,"dried","1");
        else cut = new ItemStack(CampfireRegistry.DRIED_HERBS.get());
        var stamp = cut.get(ExileFood.STAMP.get());
        var food = FoodStacks.food(cut);
        if (stamp != null && food != null)
            cut.set(ExileFood.STAMP.get(),stamp.withShelf(FoodStacks.shelf(cut,food)));
        t.put("portion",cut.save(l.registryAccess()));
        t.putBoolean("done",true);
        FieldMarks.get(l).setDirty();
        if (t.hasUUID("entity") && l.getEntity(t.getUUID("entity")) instanceof net.minecraft.world.entity.Display.ItemDisplay d)
            d.getSlot(0).set(cut);
        return true;
    }
}
