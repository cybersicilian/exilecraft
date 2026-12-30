package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pottery.ClaySeams;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.food.*;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_core.skills.FieldLab.item;

public final class FieldCraft {
    private static final String MEAT="(beef|chicken|rabbit|porkchop|mutton|venison|cod|salmon)";
    static void init() {
        Workshop.init();
        NeoForge.EVENT_BUS.addListener(FieldCraft::fire);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("arson.tinder_bundle", "grass or straw and off-hand string", "Tie a dry bundle to light a campfire even in rain.",
                c -> c.hand(".*grass|.*straw|wheat") && c.o.is(Items.STRING), c -> { c.o.shrink(1); return tinder(c,"Tinder bundle"); });
        add("cooking.laid_ready", "ingredients on the ground beside a cooking pot", "Stir in the next item in drop order.",
                c -> c.edit() && c.at(".*cooking_pot"), c -> {
            boolean inserted=false;
            for(int i=0;i<16 && load(c);i++) inserted=true;
            return inserted;
        });
        add("cooking.render", "fat or raw pork and a hot pan", "Render dripping. Use it with raw meat to fry.",
                c -> heat(c) && (c.hand(".*fat|porkchop") || marked(c.h,"fat") && c.off(MEAT)), c -> {
            if(!marked(c.h,"fat")) return product(c,Items.HONEYCOMB,"Dripping","fat");
            var meal=item("minecraft:cooked_"+name(c.o));
            if(meal.isEmpty()) return false;
            c.o.shrink(1); return c.make(Cooking.dishCooked(c.p,meal,c.l,null));
        });
        add("cooking.wax_seal", "food and off-hand honeycomb", "Seal one portion. Select again to open.",
                c -> FoodStacks.food(c.h)!=null && (c.o.is(Items.HONEYCOMB) || marked(c.h,"sealed")), c -> seal(c));
        add("cooking.salt_down", "raw meat and off-hand salt", "Salt one portion.",
                c -> c.hand(MEAT) && c.off(".*salt") && !c.h.has(Pelts.SALTED.get()), c -> cure(c,false));
        add("cooking.dinner_bell", "a bell beside your table", "Call the party to the meal.",
                c -> c.at(".*bell"), c -> { sound(c.p,SoundEvents.BELL_BLOCK,1); FieldWays.party(c,c.b); return true; });
        add("cooking.stock_pot", "bone and off-hand bowl or stock and a mushroom", "Boil stock, then add a mushroom to finish soup.",
                c -> heat(c) && (c.h.is(Items.BONE) && c.o.is(Items.BOWL) || marked(c.h,"stock") && c.off(".*mushroom")), c -> {
            c.o.shrink(1);
            return c.h.is(Items.BONE)?product(c,Items.BOWL,"Stock","stock"):c.make(new ItemStack(Items.MUSHROOM_STEW));
        });
        add("digging.sift", "gravel and off-hand mesh or net", "Sift for flint.",
                c -> c.h.is(Items.GRAVEL) && c.off(".*(mesh|net|sieve|bars)"), c -> c.make(new ItemStack(Items.FLINT)));
        add("dyeing.swatch", "dye and off-hand paper", "Preview a swatch without spending dye.",
                c -> c.h.getItem() instanceof DyeItem && c.o.is(Items.PAPER), c -> c.show(item("minecraft:"+((DyeItem)c.h.getItem()).getDyeColor().getName()+"_wool")));
        add("dyeing.tie_dye", "leather armour and off-hand dye", "Knot and dye a unique shade.",
                c -> c.h.is(ItemTags.DYEABLE) && c.o.getItem() instanceof DyeItem, c -> {
            int rgb=((DyeItem)c.o.getItem()).getDyeColor().getTextureDiffuseColor();
            c.h.set(DataComponents.DYED_COLOR,new net.minecraft.world.item.component.DyedItemColor((rgb&0xeeeeee)|c.p.getRandom().nextInt(0x111112),true));
            c.o.shrink(1); return true;
        });
        add("eating.clean_plate", "bread and off-hand bowl", "Wipe the bowl and eat the last crumbs.",
                c -> c.h.is(Items.BREAD) && c.o.is(Items.BOWL) && c.p.canEat(false), c -> { c.p.getFoodData().eat(1,.4f); return c.make(new ItemStack(Items.WHEAT_SEEDS)); });
        add("firemaking.feather_stick", "stick and off-hand knife or axe", "Shave instant tinder. Use on a campfire.",
                c -> c.h.is(Items.STICK) && (c.off(".*knife") || c.o.is(ItemTags.AXES)), c -> tinder(c,"Feather stick"));
        add("foraging.nibble_test", "a wild plant", "Sample the plant safely.",
                c -> c.h.is(ItemTags.FLOWERS) || c.hand(".*(mushroom|berry|berries|herb|root|fern|potato)"), c -> c.say(c.hand(".*(poison|red_mushroom|wither|belladonna).*")?"Poison":c.h.has(DataComponents.FOOD)?"Food":"Herb"));
        add("foraging.bark_cup", "bark or stripped wood", "Fold a single-use cup and fill at water.",
                c -> (c.hand(".*bark|stripped_.*") || marked(c.h,"cup")) && byWater(c), c -> {
            var out=PotionContents.createItemStack(Items.POTION,Potions.WATER);
            sign(out,"Bark cup"); mark(out,"cup_water","1"); return c.make(out);
        });
        add("gemcutting.loupe", "rough gem and off-hand spyglass", "Inspect cut and resonance.",
                c -> gem(c.h) && c.o.is(Items.SPYGLASS), c -> c.say((GemcuttingPerks.isCleaved(c.h)?"Cleaved":"Rough")+" · "+GemcuttingPerks.resonantPitch(c.h)));
        add("gemcutting.tumble", "rough stone and flowing water", "Set a stone tumbling. Return after a night.",
                c -> (c.data.contains("tumble") || c.hand(".*(stone|gem|quartz|shard)")) && byWater(c), c -> tumble(c));
        add("gemcutting.pry", "a set gem and off-hand knife", "Break the setting to remove the gem.",
                c -> marked(c.h,"setting") && c.off(".*knife"), c -> c.make(item(read(c.h,"setting"))));
        add("gemcutting.test_fit", "gem and an off-hand tool", "Preview a fit. Use an off-hand gold nugget to set it.",
                c -> gem(c.h) && !c.o.isEmpty(), c -> fit(c));
        add("gemcutting.streak_test", "raw ore and unfired pottery", "Make a streak test.",
                c -> c.hand("raw_.*|.*_ore") && c.off("unfired_.*|clay_ball"), c -> c.say(label(c.h)+" · "+SmithingMakePerks.sparkClass(c.h)));
        add("gemcutting.pan_for_chips", "gravel and off-hand bowl", "Pan for chips at water.",
                c -> c.h.is(Items.GRAVEL) && c.o.is(Items.BOWL) && byWater(c), c -> c.make(new ItemStack(c.p.getRandom().nextInt(12)==0?Items.AMETHYST_SHARD:Items.FLINT)));
        add("improvised_weapons.chair_leg", "a wooden chair", "Break the chair into a club.",
                c -> c.hand(".*chair"), c -> c.make(named(Items.WOODEN_SWORD,"Chair leg")));
        add("improvised_weapons.fling_a_drink", "a bottle and a foe", "Splash your drink in its face.",
                c -> c.h.is(Items.POTION) && c.mob!=null && !c.town(), c -> {
            fx(c.mob,MobEffects.BLINDNESS,60); c.mob.setTarget(null); c.mob.clearFire();
            Cue.motes(c.l,c.mob.getEyePosition(),ParticleTypes.SPLASH,15,.2);
            return c.make(new ItemStack(Items.GLASS_BOTTLE));
        });
        add("licking.salt_lick", "stone", "Taste the rock for salt.",
                c -> c.block && c.s.isSolid(), c -> c.say(name(c.s).contains("salt")?"Salty":"Plain"));
        add("pottery.wedge_the_clay", "three clay balls on a board", "Knead a flowerpot blank. Join two wedged blanks to fire immediately.",
                c -> c.h.is(Items.CLAY_BALL) && c.h.getCount()>=3 && c.edit() && (c.s.is(BlockTags.PLANKS) || c.at(".*board")), c -> {
            var blank=item("exile_core:unfired_flower_pot");
            if(blank.isEmpty()) return false;
            ClaySeams.wedge(blank);
            c.h.shrink(2); return c.make(blank);
        });
        add("pottery.slip", "an unfired flowerpot in each hand", "Join with slip. Let the seam dry for 30 seconds unless both pots were wedged.",
                c -> c.hand("unfired_flower_pot") && c.off("unfired_flower_pot") && byWater(c), c -> {
                    var pot=item("exile_core:unfired_cooking_pot");
                    if(pot.isEmpty())return false;
                    if(!ClaySeams.join(pot,c.h,c.o,c.now))c.say("Wet seam · Dry for 30 seconds before firing.");
                    c.o.shrink(1);
                    return c.make(pot);
                });
        add("preserving.hang_to_dry", "herbs or peppers and a wooden beam", "Hang to dry. Collect after a day.",
                c -> c.edit() && (c.s.is(BlockTags.LOGS) || c.at(".*beam")) && (c.hand(".*(herb|pepper|herbs)") || c.h.isEmpty()), c -> dry(c));
        add("preserving.pot_in_fat", "cooked meat and off-hand dripping or fat", "Pack a portion under fat.",
                c -> c.hand("cooked_.*") && (marked(c.o,"fat") || c.off(".*fat")) && !c.h.has(ExileFood.CURED.get()), c -> cure(c,true));
        add("salvage.pull_nails", "four planks and an off-hand hammer", "Salvage nails from planks.",
                c -> c.h.is(ItemTags.PLANKS) && c.h.getCount()>=4 && c.off(".*hammer") && c.o.isDamageableItem(), c -> {
            c.h.shrink(3); c.o.hurtAndBreak(1,c.p,EquipmentSlot.OFFHAND);
            return c.make(TradePerks.reclaimed(named(Items.IRON_NUGGET,"Reclaimed nails")));
        });
        add("salvage.strip_wire", "a broken machine", "Salvage one length of wire.",
                c -> BrokenGear.isBroken(c.h) || c.hand("broken_.*(motor|machine|generator)"), c -> c.make(TradePerks.reclaimed(item("createaddition:copper_wire","immersiveengineering:wire_copper","exile_core:red_wire"))));
        add("survivor.make_do", "a stick, bone or flint", "Use one piece for an axe, shovel, pick or shears stroke at a station.",
                c -> c.edit() && c.hand("stick|bone|flint") && c.l.getBlockEntity(c.b) instanceof com.cybersicilian.exile_core.work.Workable.Station, c -> {
            var station=(com.cybersicilian.exile_core.work.Workable.Station)c.l.getBlockEntity(c.b);
            for(Item i:List.of(Items.STONE_AXE,Items.STONE_SHOVEL,Items.STONE_PICKAXE,Items.SHEARS))
                if(station.stroke(com.cybersicilian.exile_core.work.Worker.of(c.p),new ItemStack(i))) { c.h.shrink(1); return true; }
            return false;
        });
        add("tailoring.darn", "a bone and shears, then a damaged garment and string",
                "Shape a bone needle with off-hand shears. Keep it in your pack and darn with off-hand string.",
                TextileWork::canDarn,TextileWork::darn);
        add("tailoring.flesh_the_hide", "fresh hide on a log", "Scrape the hide clean to keep until tanning.",
                c -> c.edit() && ForagePerks.isRawHide(c.h) && !marked(c.h,"fleshed") && c.s.is(BlockTags.LOGS),
                TextileWork::flesh);
        add("tailoring.waxed_cloth", "coat and off-hand honeycomb", "Wax your coat against rain.",
                c -> TextileWork.clothGear(c.h) && c.o.is(Items.HONEYCOMB) && !marked(c.h,"waxed"), c -> { mark(c.h,"waxed","1"); c.o.shrink(1); return true; });
        add("tailoring.take_it_in", "a garment cut for another body", "Refit the garment to restore its warmth on your body.",
                c -> TextileWork.clothing(c.h) && (!marked(c.h,"fitted") || !TextileWork.fits(c.p,c.h)),
                c -> { mark(c.h,"fitted",TextileWork.cut(c.p)); return true; });
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Finish e)->{
            if(marked(e.getItem(),"cup_water")) e.setResultStack(ItemStack.EMPTY);
        });
    }
    static boolean gem(ItemStack h) { return h.is(TagsGem.GEMS) || is(h,".*(gem|crystal|quartz|shard|ruby|sapphire)"); }
    private interface TagsGem { TagKey<Item> GEMS=net.neoforged.neoforge.common.Tags.Items.GEMS; }
    public static boolean waxed(ServerPlayer p) {
        return TextileWork.waterproof(p);
    }
    static boolean byWater(PerkAction c) {
        if(c.p.isInWater()) return true;
        for(Direction d:Direction.values()) if(c.l.getFluidState(c.b.relative(d)).is(FluidTags.WATER)) return true;
        return false;
    }
    static boolean heat(PerkAction c) { return c.at(".*(pan|stove|fire|pot|skillet)") && com.cybersicilian.exile_core.body.BodyTemperature.fireNear(c.l,c.b); }
    static boolean product(PerkAction c,Item i,String title,String key) {
        ItemStack s=named(i,title); mark(s,key,"1"); return c.make(s);
    }
    static boolean tinder(PerkAction c,String title) { return product(c,Items.STICK,title,"tinder"); }
    static void fire(PlayerInteractEvent.RightClickBlock e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !allowed(p,e.getPos())) return;
        var h=e.getItemStack(); var s=p.level().getBlockState(e.getPos());
        if(s.is(Blocks.TERRACOTTA) && h.is(Items.GRAY_DYE) && marked(h,"offcut")
                && !com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),e.getPos(),p)){
            if(p.level().setBlockAndUpdate(e.getPos(),Blocks.GRAY_TERRACOTTA.defaultBlockState())){
                h.shrink(1);
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            }
            return;
        }
        if(!CampfireBlock.canLight(s) || !(marked(h,"tinder") || has(p,"survivor.last_match") && h.getCount()==1 && is(h,"stick|.*tinder|.*straw"))) return;
        if(p.level().setBlockAndUpdate(e.getPos(),s.setValue(CampfireBlock.LIT,true))) {
            h.shrink(1); e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }
    static boolean cure(PerkAction c,boolean fat) {
        ItemStack piece=c.h.copyWithCount(1);
        piece.set(fat?ExileFood.CURED.get():Pelts.SALTED.get(),Unit.INSTANCE);
        c.o.shrink(1); return c.make(piece);
    }
    static boolean seal(PerkAction c) {
        ItemStack out=c.h.copyWithCount(1);
        var stamp=out.get(ExileFood.STAMP.get());
        long today=FoodStacks.today(c.l);
        if(marked(out,"sealed")) {
            long age=tag(out).getLong("age"); mark(out,"sealed","");
            if(stamp!=null) out.set(ExileFood.STAMP.get(),FoodStamp.of(today-age,stamp.grade(),stamp.cookLevel(),FoodStacks.shelf(out,FoodStacks.food(out))));
        } else {
            mark(out,"sealed","1");
            CustomData.update(DataComponents.CUSTOM_DATA,out,d->d.putLong("age",stamp==null?0:today-stamp.batchDay()));
            c.o.shrink(1);
        }
        return c.make(out);
    }
    public static boolean sealed(ItemStack h) { return h.has(DataComponents.CUSTOM_DATA) && (marked(h,"sealed") || marked(h,"fleshed")); }
    static boolean fit(PerkAction c) {
        if(c.o.getCount()==1 && c.o.is(Items.GOLD_NUGGET)) {
            var ring=named(Items.GOLD_NUGGET,label(c.h)+" setting");
            mark(ring,"setting",BuiltInRegistries.ITEM.getKey(c.h.getItem()).toString());
            c.o.shrink(1); return c.make(ring);
        }
        return c.say(label(c.o)+" · "+GemcuttingPerks.resonantPitch(c.h));
    }
    static boolean tumble(PerkAction c) {
        var d=c.data;
        if(d.contains("tumble")) {
            if(!d.getString("tumbleWorld").equals(c.l.dimension().location().toString()) || d.getLong("tumble")!=c.b.asLong() || active(c.p,"smooth")) return false;
            d.remove("tumble"); give(c.p,named(Items.FLINT,"Tumbled pebble")); return true;
        }
        d.putString("tumbleWorld",c.l.dimension().location().toString()); d.putLong("tumble",c.b.asLong()); c.h.shrink(1); return c.buff("smooth",12000);
    }
    static boolean dry(PerkAction c) {
        if(c.data.contains("beam")) {
            if(!c.data.getString("beamWorld").equals(c.l.dimension().location().toString()) || c.data.getLong("beam")!=c.b.asLong() || active(c.p,"drying")) return false;
            c.data.remove("beam"); give(c.p,item("exile_core:dried_herbs")); return true;
        }
        if(c.h.isEmpty() || c.hand("dried_herbs")) return false;
        c.data.putString("beamWorld",c.l.dimension().location().toString()); c.h.shrink(1); c.data.putLong("beam",c.b.asLong()); return c.buff("drying",24000);
    }
    static boolean load(PerkAction c) {
        var inputs=c.l.getCapability(Capabilities.ItemHandler.BLOCK,c.b,Direction.UP);
        if(inputs==null) return false;
        var items=c.l.getEntitiesOfClass(ItemEntity.class,new AABB(c.b).inflate(1.5));
        items.sort(Comparator.comparingInt(Entity::getId));
        for(var i:items) if(!i.hasPickUpDelay() && i.getOwner()==c.p && !i.getItem().isEmpty() && i.getItem().has(DataComponents.FOOD)
                && ItemHandlerHelper.insertItemStacked(inputs,i.getItem().copyWithCount(1),false).isEmpty()) {
            i.setItem(i.getItem().copyWithCount(i.getItem().getCount()-1)); return true;
        }
        return false;
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%100==0 && marked(p.getOffhandItem(),"setting")) fx(p,MobEffects.LUCK,120);
    }
}
