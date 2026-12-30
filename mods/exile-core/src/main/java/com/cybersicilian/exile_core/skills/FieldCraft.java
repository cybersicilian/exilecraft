package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pottery.ClaySeams;
import com.cybersicilian.exile_core.pottery.PotteryStorageBlock;
import com.cybersicilian.exile_core.pottery.PotteryStorageBlockEntity;
import com.cybersicilian.exile_core.compat.fd.FarmersPot;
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
import com.cybersicilian.exile_core.hunt.pelt.SaltRecipe;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_core.skills.FieldLab.item;

public final class FieldCraft {
    private static final String MEAT="(beef|chicken|rabbit|porkchop|mutton|venison|cod|salmon)";
    private static boolean wipe(PerkAction c) {
        var food = FoodStacks.food(c.h);
        if (food == null) return false;
        var bowl = c.o.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA,bowl,t -> t.remove("exile_crumbs"));
        bowl.set(DataComponents.ITEM_NAME,Items.BOWL.getDefaultInstance().get(DataComponents.ITEM_NAME));
        c.o.shrink(1);
        if (c.o.isEmpty()) c.p.setItemInHand(InteractionHand.OFF_HAND,bowl);
        else give(c.p,bowl);
        var before = c.h.copy();
        var eaten = c.h.finishUsingItem(c.l,c.p);
        c.p.setItemInHand(InteractionHand.MAIN_HAND,
                net.neoforged.neoforge.event.EventHooks.onItemUseFinish(c.p,before,0,eaten));
        Cue.done(c.l,c.b);
        return true;
    }

    static void init() {
        Workshop.init();
        NeoForge.EVENT_BUS.addListener(FieldCraft::fire);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("arson.tinder_bundle", "grass, straw or wheat and string, then optionally three logs", "Tie grass, straw or wheat with off-hand string. Use the bundle to light a campfire, or combine it with three off-hand logs to make a campfire.",
                c -> marked(c.h,"dry_bundle") ? c.o.is(ItemTags.LOGS) && c.o.getCount()>=3
                        : c.hand(".*grass|.*straw|wheat") && c.o.is(Items.STRING), c -> {
            if (marked(c.h,"dry_bundle")) {
                c.o.consume(3,c.p);
                return c.make(new ItemStack(Items.CAMPFIRE));
            }
            var bundle=named(Items.STICK,"Tinder bundle");
            mark(bundle,"tinder","1");
            mark(bundle,"dry_bundle","1");
            c.o.consume(1,c.p);
            return c.make(bundle);
        });
        add("cooking.laid_ready", "ingredients on the ground beside a cooking pot", "Stir in the next item in drop order.",
                c -> c.edit() && c.at(".*cooking_pot"), FieldCraft::load);
        add("cooking.render", "fat or raw pork and a heat source", "Render fat or pork at a hot fire, stove or pan. Hold the dripping with raw meat off hand and use the heat again to fry one portion.",
                c -> heat(c) && (c.hand(".*fat|porkchop") || marked(c.h,"fat") && c.off(MEAT)), c -> {
            if(!marked(c.h,"fat")) return product(c,Items.HONEYCOMB,"Dripping","fat");
            var id=BuiltInRegistries.ITEM.getKey(c.o.getItem());
            var meal=item(id.getNamespace()+":cooked_"+id.getPath());
            if (meal.isEmpty() || FoodStacks.food(meal)==null) return false;
            var portion = List.of(c.o.copyWithCount(1));
            GrownWhere.carry(meal,portion);
            com.cybersicilian.exile_core.contamination.LandContamination.carryFrom(meal,portion);
            c.o.shrink(1); return c.make(Cooking.dishCooked(c.p,meal,c.l,null));
        });
        add("cooking.wax_seal", "wax and a filled jar or crock", "Cap the vessel. Use an empty hand to break the seal.",
                c -> marked(c.h,"sealed") && FoodStacks.food(c.h)!=null || c.edit()
                        && (c.h.is(PotteryStorageBlock.WAX) || c.h.is(Items.HONEYCOMB))
                        && c.l.getBlockEntity(c.b) instanceof PotteryStorageBlockEntity jar && !jar.sealed() && jar.holdsFood(),
                FieldCraft::seal);
        add("cooking.salt_down", "raw meat or fish and off-hand salt", "Salt one Fresh or Good portion. Keep it cool and cook it before it turns.",
                c -> (c.hand(MEAT) || c.h.is(SaltRecipe.RAW_MEAT) || c.h.is(SaltRecipe.RAW_FISH))
                        && SaltRecipe.isSalt(c.o) && !c.h.has(Pelts.SALTED.get()), c -> cure(c,false));
        add("cooking.dinner_bell", "a bell beside your table", "Call the party to the meal.",
                c -> c.edit() && c.s.getBlock() instanceof BellBlock && laidTable(c)!=null, FieldCraft::ring);
        add("cooking.stock_pot", "bone and off-hand meat scraps, or bone broth",
                "Load a hot empty pot. Serve the broth, then use it to start soup with one ingredient covered.",
                c -> c.edit() && (c.h.is(Items.BONE) && isItem(c.o,"garnished:meat_scraps") || isItem(c.h,"farmersdelight:bone_broth") || marked(c.h,"stock"))
                        && FarmersPot.heated(c.l,c.b) && FarmersPot.isEmpty(c.l,c.b), FieldCraft::stock);
        add("digging.sift", "gravel and off-hand iron bars, mesh, net or sieve", "Sift one gravel into flint.",
                c -> c.h.is(Items.GRAVEL) && (c.o.is(Items.IRON_BARS) || c.off("(?:.*_)?(?:mesh|net|sieve)")), c -> c.make(new ItemStack(Items.FLINT)));
        add("dyeing.swatch", "a dye and off-hand paper or dyeable gear", "Preview the dye on paper or its blend with the gear’s colour. Check whether the shade suits local camouflage.",
                c -> c.h.getItem() instanceof DyeItem && (c.o.is(Items.PAPER) || c.o.is(ItemTags.DYEABLE)), DyePerks::swatch);
        add("dyeing.tie_dye", "dyeable gear and off-hand dye", "Apply one dye. If the cloth is already coloured, mix the old and new shades in equal parts.",
                c -> c.h.is(ItemTags.DYEABLE) && c.h.getCount()==1 && c.o.getItem() instanceof DyeItem, DyePerks::dyeCloth);
        add("dyeing.colourfast", "gear dyed twice with Tie Dye and an empty off hand", "Turn the garment inside out to switch between the last two shades without spending dye. The active shade survives repairs.",
                c -> c.h.is(ItemTags.DYEABLE) && c.o.isEmpty() && tag(c.h).contains(DyePerks.LINING_RGB), c -> DyePerks.reverse(c.h));
        add("eating.clean_plate", "bread and a used bowl in the other hand", "Wipe the bowl with bread. Eat the bread and crumbs and keep the clean bowl.",
                c -> c.h.is(Items.BREAD) && c.o.is(Items.BOWL) && marked(c.o,"crumbs")
                        && !c.o.has(DataComponents.FOOD) && c.p.canEat(false) && !c.p.isUsingItem(), FieldCraft::wipe);
        add("firemaking.feather_stick", "stick and off-hand knife or axe", "Shave instant tinder. Use on a campfire.",
                c -> c.h.is(Items.STICK) && (c.off(".*knife") || c.o.is(ItemTags.AXES)), c -> tinder(c,"Feather stick"));
        add("foraging.nibble_test", "food, flower, mushroom or herb", "Test the plant or food without consuming it.",
                WildSurvey::sample, WildSurvey::taste);
        add("foraging.season_sense", "empty main hand", "Find harvestable wild plants nearby and follow the nearest one.",
                c -> c.h.isEmpty(), WildSurvey::survey);
        add("foraging.bark_cup", "bark or stripped wood", "Fold a single-use cup and fill at water.",
                c -> (c.hand(".*bark|stripped_.*") || marked(c.h,"cup")) && byWater(c), c -> {
            var out=PotionContents.createItemStack(Items.POTION,Potions.WATER);
            sign(out,"Bark cup"); mark(out,"cup_water","1"); return c.make(out);
        });
        add("gemcutting.loupe", "rough gem and off-hand spyglass", "Inspect the stone’s flaws and purity before cutting.",
                c -> c.o.is(Items.SPYGLASS) && com.cybersicilian.exile_core.bestiary.GemStacks.gem(c.h).isPresent()
                        && !GemcuttingPerks.cut(c.h), GemcuttingPerks::inspect);
        add("gemcutting.tumble", "stone or cobblestone and a bank beside flowing water", "Start with stone or cobblestone beside a current. Return in ten minutes to collect it. Crouch-use the pebble on furniture for decor.",
                StreamStones::canTumble, StreamStones::tumble);
        add("gemcutting.pry", "a gem in a gold setting and an off-hand knife", "Use a knife to free the cut gem from its luck setting. The gold is lost.",
                c -> marked(c.h,"setting") && (c.o.is(HuntingPerks.KNIVES) || HandlerPerks.knife(c.o)), c -> {
                    var data = tag(c.h);
                    return c.make(data.contains("stone") ? ItemStack.parseOptional(c.p.registryAccess(), data.getCompound("stone"))
                            : item(read(c.h, "setting")));
                });
        add("gemcutting.test_fit", "a cut gem and off-hand gear", "Preview the socket effect without spending the stone. Right-click a cut gem with a gold nugget to make a setting instead. Hold the setting off hand for luck.",
                c -> GemcuttingPerks.cut(c.h) && !c.o.isEmpty(), GemcuttingPerks::testFit);
        add("gemcutting.streak_test", "a vein or gem-bearing rock and off-hand clay or unfired pottery", "Look at exposed ore with clay or unfired pottery off hand. Compare touching faces with the Heartstone threshold. Other gem-bearing rock shows a possible find.",
                c -> c.block && c.off("unfired_.*|clay_ball") && StreamStones.sample(c)!=null, StreamStones::streak);
        add("gemcutting.pan_for_chips", "twelve gravel, an off-hand bowl and flowing water", "Aim at the bank next to flowing water. Wash twelve gravel in your bowl for one shard. Smelt the shard for rough citrine.",
                StreamStones::canPan, StreamStones::pan);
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
        if(com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),e.getPos(),p)
                || !CampfireBlock.canLight(s) || !(marked(h,"tinder") || has(p,"survivor.last_match") && h.getCount()==1 && is(h,"stick|.*tinder|.*straw"))) return;
        if(p.level().setBlockAndUpdate(e.getPos(),s.setValue(CampfireBlock.LIT,true))) {
            h.shrink(1); e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }
    static boolean cure(PerkAction c,boolean fat) {
        ItemStack piece=c.h.copyWithCount(1);
        var food = FoodStacks.food(piece);
        long day = FoodStacks.today(c.l);
        if (food == null || FoodStacks.stage(piece, day).ordinal() > com.cybersicilian.exile.rules.Spoilage.Stage.GOOD.ordinal()
                || !FoodStacks.shelf(piece,food).rots()) return false;
        var stamp = piece.get(ExileFood.STAMP.get());
        piece.set(fat?ExileFood.CURED.get():Pelts.SALTED.get(),Unit.INSTANCE);
        var next = FoodStacks.shelf(piece, FoodStacks.food(piece));
        if (stamp != null) piece.set(ExileFood.STAMP.get(), stamp.afterSmoking(next,day));
        FoodStacks.preserved(c.p,piece);
        c.o.shrink(1); return c.make(piece);
    }
    static boolean seal(PerkAction c) {
        if(marked(c.h,"sealed")) { // Open portions kept from older saves.
            ItemStack out=c.h.copyWithCount(1);
            var stamp=out.get(ExileFood.STAMP.get());
            long age=tag(out).getLong("age");
            mark(out,"sealed","");
            if(stamp!=null) out.set(ExileFood.STAMP.get(),FoodStamp.of(FoodStacks.today(c.l)-age,
                    stamp.grade(),stamp.cookLevel(),FoodStacks.shelf(out,FoodStacks.food(out))));
            return c.make(out);
        }
        if(!(c.l.getBlockEntity(c.b) instanceof PotteryStorageBlockEntity jar))return false;
        jar.setSealed(true);
        if(!c.p.getAbilities().instabuild)c.h.shrink(1);
        Cue.burst(c.l,c.b.getCenter().add(0,.4,0),SoundEvents.HONEYCOMB_WAX_ON,1f,1f,ParticleTypes.WAX_ON,8);
        return true;
    }
    public static boolean sealed(ItemStack h) { return h.has(DataComponents.CUSTOM_DATA) && (marked(h,"sealed") || marked(h,"fleshed")); }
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
        var first=c.l.getEntitiesOfClass(ItemEntity.class,new AABB(c.b).inflate(1.5),
                i->i.isAlive() && i.getOwner()==c.p && (i.getTarget()==null || i.getTarget().equals(c.p.getUUID())))
                .stream().min(Comparator.comparingInt(ItemEntity::getAge).reversed().thenComparingInt(Entity::getId)).orElse(null);
        if(first==null || first.hasPickUpDelay())return false;
        var stack=first.getItem();
        // Repeated ingredients must occupy separate pot slots. Never leapfrog an earlier drop.
        for(int slot=0;slot<inputs.getSlots();slot++) {
            if(!inputs.getStackInSlot(slot).isEmpty() || !inputs.insertItem(slot,stack.copyWithCount(1),false).isEmpty())continue;
            if(stack.getCount()==1)first.discard();
            else first.setItem(stack.copyWithCount(stack.getCount()-1));
            Cue.burst(c.l,c.b.getCenter().add(0,.4,0),SoundEvents.BUCKET_EMPTY,0.4f,1.4f,ParticleTypes.SPLASH,4);
            return true;
        }
        return false;
    }

    private static boolean isItem(ItemStack stack,String id) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id);
    }

    static boolean stock(PerkAction c) {
        boolean boil=c.h.is(Items.BONE);
        var first=boil?c.h.copyWithCount(1):marked(c.h,"stock")?item("farmersdelight:bone_broth"):c.h.copyWithCount(1);
        if(first.isEmpty() || !boil && FoodStacks.stage(first,FoodStacks.today(c.l))==com.cybersicilian.exile.rules.Spoilage.Stage.ROTTEN)return false;
        first.set(DataComponents.ITEM_NAME,Component.literal(boil?"Stock Bone":"Soup Stock"));
        var portions=boil?List.of(first,c.o.copyWithCount(1)):List.of(first);
        if(!FarmersPot.load(c.l,c.b,portions,ItemStack.EMPTY))return false;
        c.h.shrink(1);
        if(boil)c.o.shrink(1);
        return true;
    }

    static BlockPos laidTable(PerkAction c) {
        for(var b:BlockPos.betweenClosed(c.b.offset(-2,-1,-2),c.b.offset(2,1,2))) {
            if(!c.l.hasChunkAt(b))continue;
            if(EatingPerks.hasSpread(c.l,b))return b.immutable();
            if(c.l.getBlockEntity(b) instanceof com.cybersicilian.exile_core.food.kitchen.CooksTableBlockEntity table
                    && table.hasMeal())return b.immutable();
            String type=name(c.l.getBlockState(b));
            if(!(type.equals("table") || type.endsWith("_table") && !type.endsWith("crafting_table")))continue;
            var food=c.l.getBlockState(b.above());
            if(food.getBlock() instanceof CakeBlock || name(food).endsWith("_feast")
                    || FoodStacks.food(new ItemStack(food.getBlock()))!=null)return b.immutable();
            for(var entity:c.l.getEntitiesOfClass(Entity.class,new AABB(b.above()).inflate(0,.2,0))) {
                var stack=entity instanceof ItemEntity drop?drop.getItem():
                        entity instanceof net.minecraft.world.entity.decoration.ItemFrame f?f.getItem():ItemStack.EMPTY;
                if(!stack.isEmpty() && FoodStacks.food(stack)!=null)return b.immutable();
            }
        }
        return null;
    }

    static boolean ring(PerkAction c) {
        var table=laidTable(c);
        if(table==null || !(c.s.getBlock() instanceof BellBlock bell) || !bell.attemptToRing(c.p,c.l,c.b,null))return false;
        FieldWays.party(c,table);
        for(var guest:Fellows.partyAwake(c.p))
            guest.displayClientMessage(Component.literal("Dinner · "+c.l.dimension().location().getPath()+" · "+table.toShortString()),false);
        return true;
    }
    static void tick(ServerPlayer p) {
        if(p.tickCount%100==0 && marked(p.getOffhandItem(),"setting")) fx(p,MobEffects.LUCK,120);
    }
}
