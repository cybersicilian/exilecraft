package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.Container;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.capabilities.Capabilities;

final class FieldObjects {
    static void init() {
        NeoForge.EVENT_BUS.addListener(CollectionBook::collect);
        NeoForge.EVENT_BUS.addListener(DocumentWork::tooltip);
        NeoForge.EVENT_BUS.addListener(FieldObjects::use);
        NeoForge.EVENT_BUS.addListener(FieldObjects::enchant);
        NeoForge.EVENT_BUS.addListener(FieldObjects::grind);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("collector.tick_it_off", "a find and an off-hand compass", "Trace this kind of item to your first pickup.",
                c -> c.o.is(Items.COMPASS) && !c.h.isEmpty(), CollectionBook::trace);
        add("collector.swap_doubles", "a duplicate, a free slot and a collector in your party", "Both offer a stack of spares within ten seconds. Trade one each, with space in both packs.",
                c -> c.ally() && c.h.getCount()>1 && has((ServerPlayer)c.target,"collector.swap_doubles"), CollectionBook::swap);
        add("collector.shelf_space", "an item, an off-hand item frame and a flat surface", "Set the piece on a shelf and hide the frame.",
                c -> c.edit() && c.face==Direction.UP && !c.h.isEmpty() && c.o.is(Items.ITEM_FRAME), c -> display(c));
        add("collector.missing_piece", "a piece of a set", "Open the missing piece’s Ledger page. Repeat to cycle through gaps.",
                c -> !c.h.isEmpty(), CollectionBook::missing);
        add("criminal.loose_board", "a plank floor", "Stash a stack underfoot. Return empty-handed.",
                c -> c.edit() && c.s.is(BlockTags.PLANKS), c -> cache(c,"board"));
        add("curating.label", "paper and a framed piece", "Write the origin on a card. For an unknown find, name the paper with its origin first.",
                c -> c.target instanceof ItemFrame f && !f.getItem().isEmpty() && c.h.is(Items.PAPER), CuratedFrames::card);
        add("curating.dust", "a cloth or brush", "Wipe a framed piece to restore its colour and mark the nearest matching exhibit in sight within twelve blocks.",
                c -> c.target instanceof ItemFrame f && !f.getItem().isEmpty() && c.hand(".*(brush|cloth|wool)"), CuratedFrames::dust);
        add("enchanting.makers_seal", "one enchanted item and the Arcana bench", "Seal an enchanted item at the Arcana bench or release your own seal before grinding.",
                c -> c.edit() && EnchantingPerks.arcanaBench(c.s) && BookWork.canSeal(c), BookWork::seal);
        add("enchanting.salt_ring", "salt and a cursed item off hand", "Place one salt ring on a block. Return with an empty hand and use that spot to recover the item.",
                c -> c.edit() && (c.data.contains("ring") ? atCache(c, "ring")
                        : com.cybersicilian.exile_core.hunt.pelt.SaltRecipe.isSalt(c.h) && CurseSight.cursed(c.o)), c -> ward(c,false));
        add("enchanting.bury_the_curse", "a cursed item and soil", "Bury it in soil. Return empty-handed to check the wait or dig it up once eight days pass.",
                c -> c.edit() && (c.data.contains("buried") ? atCache(c, "buried")
                        : c.s.is(BlockTags.DIRT) && CurseSight.cursed(c.h) && mayStrip(c.p,c.h)), c -> ward(c,true));
        add("enchanting.read_the_spines", "a bookshelf holding books", "Inspect each stored book and its pages without taking it.",
                c -> c.edit() && c.at(".*bookshelf"), BookWork::spines);
        add("enchanting.dog_ear", "an enchanted book and compatible off-hand gear", "Cycle pages away from the bench. At the Arcana bench, apply the marked page or the first compatible one to off-hand gear.",
                c -> c.h.is(Items.ENCHANTED_BOOK) && c.h.getCount() == 1 && mayStrip(c.p,c.h), BookWork::dogEar);
        add("forgery.trace", "blank paper or parchment and an unmarked signed book in the off hand", "Trace the signature. Crouch and use the tracing at a desk with your other hand empty.",
                c -> !DocumentWork.tracing(c.h,c.o).isEmpty(), c -> c.make(DocumentWork.tracing(c.h,c.o)));
        add("forgery.blot", "a recently edited book and quill and off-hand bread", "Check the wet page number on the book. Blot that page within a minute of saving.",
                DocumentWork::canBlot, c -> DocumentWork.blot(c.h,c.o,c.now));
        add("forgery.copyist", "a lawful filled map or signed book and off-hand blank paper or parchment", "Spend one sheet to copy it. A second-generation book cannot be copied.",
                c -> !DocumentWork.copy(c.h,c.o).isEmpty(), DocumentWork::copy);
        add("gift_giving.wrap", "one stack and off-hand blank paper or parchment", "Wrap a stack. Anyone can use the parcel to open it.",
                c -> !c.h.isEmpty() && GiftDelivery.wraps(c.o) && packable(c.h), FieldObjects::wrap);
        add("gift_giving.gift_card", "a wrapped gift and off-hand named paper or parchment", "Add the sheet’s line to the gift.",
                c -> gift(c.h) && !marked(c.h,"card") && GiftDelivery.card(c.o), c -> { mark(c.h,"card",label(c.o)); c.o.shrink(1); return true; });
        add("grave_robbing.read_the_stone", "a headstone or grave", "Read the grave goods.",
                c -> c.block && c.l.getBlockEntity(c.b) instanceof Undertaking.Grave, Undertaking::appraise);
        add("grave_robbing.sound_the_lid", "an accessible coffin, grave or chest", "Listen for a hollow, heavy or sealed lid without opening it.",
                c -> c.block && c.at(".*(coffin|chest|grave|sarcophagus).*") && !Locks.keepsOut(c.l,c.b,c.p)
                        && !Undertaking.reserved(c.l.getBlockEntity(c.b),c.p), c -> {
            var answer = lid(c.l.getBlockEntity(c.b));
            if (answer == null) return false;
            sound(c.p,SoundEvents.WOOD_HIT,answer.pitch);
            return c.say(answer.message);
        });
        add("hoarding.sit_on_it", "a store", "Count your hoard.",
                c -> c.edit() && c.l.getBlockEntity(c.b) instanceof Container, c -> contents(c));
        add("hoarding.squirrel_away", "soil", "Bury a stack. Return empty-handed to dig it up.",
                c -> c.edit() && c.s.is(BlockTags.DIRT), c -> cache(c,"soil"));
        add("logistics.manifest", "a parcel", "View its manifest.",
                c -> c.h.has(DataComponents.CONTAINER) || gift(c.h), c -> manifest(c));
        add("logistics.fragile", "a package", "Mark a single parcel fragile.",
                c -> c.h.getCount()==1 && (c.hand(".*(crate|package|parcel|box).*") || gift(c.h)), c -> { mark(c.h,"fragile","1"); c.h.set(DataComponents.MAX_STACK_SIZE,1); return true; });
        add("overachiever.gold_star", "an item made at mastery", "Affix a gold star.",
                c -> marked(c.h,"master") && !marked(c.h,"star")
                        && read(c.h,"maker").equals(Characters.id(c.p).toString()), c -> { mark(c.h,"star","1"); sign(c.h,"★ "+label(c.h)); return true; });
        add("percussive_maintenance.kick_the_tyres", "a machine", "Hear whether it contains items.",
                c -> c.edit() && c.l.getBlockEntity(c.b)!=null, c -> { sound(c.p,SoundEvents.ANVIL_HIT,items(c).isEmpty()?1.8f:.5f); return true; });
        add("percussive_maintenance.dislodge", "a chute or funnel", "Shake one trapped item into the outlet.",
                c -> c.edit() && c.at(".*(chute|funnel|hopper)"), c -> dislodge(c));
        add("programming.comment", "named paper", "Attach a comment to this program.",
                c -> c.edit() && OddJobsWaveNinePerks.isProgramBlock(c.s) && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> comment(c));
        add("programming.step_through", "a program with an adjacent button", "Pulse the clock by one step.",
                c -> c.edit() && OddJobsWaveNinePerks.isProgramBlock(c.s), c -> step(c));
        PropertyPerks.actions();
        add("vandalism.kick_over", "a pot, sign or lantern", "Kick over the block in front of you.",
                c -> c.block && c.p.onGround() && c.p.distanceToSqr(c.b.getCenter())<=6.25 && StancePerks.kickable(c.s),
                c -> StancePerks.kickOver(c.p,c.l,c.b));
        add("reading.flick_through", "a book", "Skim the opening, middle and end.",
                c -> book(c.h), c -> readBook(c,c.h,true));
        add("reading.read_upside_down", "a nearby reader", "Read a book or paper held across the table.",
                c -> c.living!=null && c.p.hasLineOfSight(c.living) && !reading(c.living).isEmpty(),
                c -> c.p.hasLineOfSight(c.living) && readBook(c,reading(c.living),false));
        add("smuggling.false_bottom", "a barrel or crate and off-hand planks", "Fit a private compartment. Use empty-handed to retrieve.",
                c -> c.edit() && c.at(".*(barrel|crate)") && !Locks.keepsOut(c.l,c.b,c.p), c -> bottom(c));
        add("tidying.sweep", "a broom or brush", "Sweep loose items into one place.",
                c -> c.hand(".*(broom|brush)") && c.edit(), c -> sweep(c));
        HomeChests.actions();
        add("tidying.straighten", "a crooked frame, painting or sign", "Square it up.",
                FieldObjects::canStraighten, FieldObjects::straighten);
        add("warding.keepsake", "a keepsake and a party member", "Give one to the ally. It signals their fall.",
                c -> c.ally() && !c.h.isEmpty(), c -> {
            var token=c.h.split(1); mark(token,"keeper",Characters.id(c.p).toString()); give((ServerPlayer)c.target,token); return true;
        });
        add("waste_management.sort_the_bins", "a loose pile", "Sort metal, fuel and compost into piles.",
                c -> c.edit(), c -> sort(c));
    }

    private static boolean display(PerkAction c) {
        var f=new ItemFrame(c.l,c.b.above(),Direction.UP);
        if(!f.survives() || !allowed(c.p,c.b.above()) || !c.l.addFreshEntity(f)) return false;
        f.setInvisible(true);
        c.o.shrink(1); f.setItem(c.h.split(1)); CuratedFrames.placed(c.p,f); return true;
    }
    private static boolean atCache(PerkAction c, String key) {
        var box = c.data.getCompound(key);
        return c.h.isEmpty() && box.getLong("where") == c.b.asLong()
                && box.getString("world").equals(c.l.dimension().location().toString());
    }
    private static boolean cache(PerkAction c,String key) {
        if(c.data.contains(key)) {
            var box=c.data.getCompound(key);
            if(!atCache(c,key)) return false;
            var stored=ItemStack.parse(c.l.registryAccess(),box.get("item")).orElse(ItemStack.EMPTY);
            if(stored.isEmpty()) return false;
            c.data.remove(key); give(c.p,stored); return true;
        }
        if(c.h.isEmpty()) return false;
        var box=new CompoundTag(); box.putLong("where",c.b.asLong()); box.putString("world",c.l.dimension().location().toString());
        box.put("item",c.h.save(c.l.registryAccess())); c.data.put(key,box); c.h.setCount(0);
        FieldWays.note(c,"◆"); return true;
    }
    private static boolean bottom(PerkAction c) {
        boolean fit=!c.data.contains("bottom");
        if(fit && !c.o.is(ItemTags.PLANKS) || !cache(c,"bottom")) return false;
        if(fit) c.o.shrink(1); return true;
    }
    static boolean ward(PerkAction c,boolean buried) {
        String key=buried?"buried":"ring";
        if(c.data.contains(key)) {
            if(!atCache(c,key)) return false;
            if(buried && active(c.p,"moon")) {
                long left = c.data.getLong("moon") - c.now;
                return c.say("Buried · " + ((left + 23999) / 24000) + " d");
            }
            if(buried) {
                var box=c.data.getCompound(key); var item=ItemStack.parse(c.l.registryAccess(),box.get("item")).orElse(ItemStack.EMPTY);
                if(item.isEmpty() || !mayStrip(c.p,item)) return false;
                var ench=new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(item));
                ench.removeIf(h->h.is(EnchantmentTags.CURSE));
                EnchantmentHelper.setEnchantments(item,ench.toImmutable()); box.put("item",item.save(c.l.registryAccess()));
            }
            return cache(c,key);
        }
        if(buried) {
            if(!CurseSight.cursed(c.h) || !mayStrip(c.p,c.h) || !cache(c,key)) return false;
            return c.buff("moon",192000);
        }
        if(!CurseSight.cursed(c.o)) return false;
        var box=new CompoundTag(); box.putLong("where",c.b.asLong()); box.putString("world",c.l.dimension().location().toString());
        box.put("item",c.o.save(c.l.registryAccess())); c.data.put(key,box); c.o.setCount(0); c.h.shrink(1); FieldWays.note(c,"◇"); return true;
    }
    static boolean mayStrip(ServerPlayer p,ItemStack h) { return !marked(h,"seal") || Characters.id(p).toString().equals(read(h,"seal")); }
    static void enchant(PlayerEnchantItemEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && has(p,"enchanting.makers_seal") && mayStrip(p,e.getEnchantedItem()))
            mark(e.getEnchantedItem(),"seal",Characters.id(p).toString());
    }
    static void grind(GrindstoneEvent.OnPlaceItem e) {
        if(marked(e.getTopItem(),"seal") || marked(e.getBottomItem(),"seal")) e.setCanceled(true);
    }
    static boolean gift(ItemStack s) { return tag(s).contains("exile_gift"); }
    static boolean packable(ItemStack s) { return !gift(s) && s.canFitInsideContainerItems() && !s.has(DataComponents.CONTAINER); }
    static boolean wrap(PerkAction c) {
        var box=named(Items.KNOWLEDGE_BOOK,"Wrapped gift");
        box.set(DataComponents.MAX_STACK_SIZE,1);
        var item = GiftDelivery.stamped(c.l,c.h);
        CustomData.update(DataComponents.CUSTOM_DATA,box,t->t.put("exile_gift",item.save(c.l.registryAccess())));
        c.o.shrink(1); c.h.setCount(0); give(c.p,box); return true;
    }
    static ItemStack unwrap(ServerPlayer p,ItemStack s) {
        return ItemStack.parse(p.registryAccess(),tag(s).get("exile_gift")).orElse(ItemStack.EMPTY);
    }
    static void use(PlayerInteractEvent.RightClickItem e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !gift(e.getItemStack())) return;
        var gift=e.getItemStack(); var contents=unwrap(p,gift);
        if(contents.isEmpty()) return;
        if(marked(gift,"card")) tell(p,p,read(gift,"card"));
        gift.shrink(1); give(p,contents);
        e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }
    static boolean manifest(PerkAction c) {
        if(gift(c.h)) return c.show(unwrap(c.p,c.h));
        var list=c.h.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).stream().filter(s->!s.isEmpty()).limit(16).toList();
        if(list.isEmpty()) return false;
        Cue.showLoad(c.p,c.b,list); return true;
    }
    enum Lid {
        HOLLOW(1.7f,"Empty"), LOADED(.5f,"Goods inside"), SEALED(1f,"Unopened");
        final float pitch;
        final String message;
        Lid(float pitch, String message) { this.pitch = pitch; this.message = message; }
    }

    /** Reading the lid must never be the first action to generate or award loot. */
    static Lid lid(BlockEntity be) {
        if (be instanceof net.minecraft.world.RandomizableContainer chest && chest.getLootTable() != null) return Lid.SEALED;
        if (be instanceof Undertaking.Grave grave) return grave.goods().stream().allMatch(ItemStack::isEmpty) ? Lid.HOLLOW : Lid.LOADED;
        if (be instanceof Container c) return c.isEmpty() ? Lid.HOLLOW : Lid.LOADED;
        return null;
    }

    static List<ItemStack> items(PerkAction c) {
        if(!c.block || Locks.keepsOut(c.l,c.b,c.p)) return List.of();
        List<ItemStack> out=new ArrayList<>();
        var be=c.l.getBlockEntity(c.b);
        if(be instanceof RandomizableContainerBlockEntity chest && chest.getLootTable()!=null) return out;
        if(be instanceof Container inv) {
            for(int i=0;i<inv.getContainerSize() && out.size()<32;i++) if(!inv.getItem(i).isEmpty()) out.add(inv.getItem(i).copy());
        } else {
            var inv=c.l.getCapability(Capabilities.ItemHandler.BLOCK,c.b,null);
            if(inv!=null) for(int i=0;i<inv.getSlots() && out.size()<32;i++) if(!inv.getStackInSlot(i).isEmpty()) out.add(inv.getStackInSlot(i).copy());
        }
        return out;
    }
    static boolean contents(PerkAction c) {
        var view=items(c);
        if(view.isEmpty()) return c.say("∅");
        Map<String,Integer> counts=new TreeMap<>();
        for(var stack:view) counts.merge(label(stack),stack.getCount(),Integer::sum);
        Cue.read(c.p,counts.entrySet().stream().map(e->Component.literal(e.getKey()+" × "+e.getValue())).toList());
        return true;
    }
    static boolean dislodge(PerkAction c) {
        if(Locks.keepsOut(c.l,c.b,c.p) || Locks.keepsOut(c.l,c.b.below(),c.p) || !allowed(c.p,c.b.below())) return false;
        var from=c.l.getCapability(Capabilities.ItemHandler.BLOCK,c.b,Direction.DOWN);
        var to=c.l.getCapability(Capabilities.ItemHandler.BLOCK,c.b.below(),Direction.UP);
        if(from==null || to==null || from==to) return false;
        for(int i=0;i<from.getSlots();i++) {
            var one=from.extractItem(i,1,true);
            if(one.isEmpty() || !ItemHandlerHelper.insertItemStacked(to,one,true).isEmpty()) continue;
            var left=ItemHandlerHelper.insertItemStacked(to,from.extractItem(i,1,false),false);
            if(!left.isEmpty()) Block.popResource(c.l,c.b,left);
            return true;
        } return false;
    }
    static boolean comment(PerkAction c) {
        if(c.l.getBlockEntity(c.b)==null) return false;
        var be=c.l.getBlockEntity(c.b); be.getPersistentData().putString("exile_comment",label(c.h)); be.setChanged(); c.h.shrink(1); return true;
    }
    static boolean step(PerkAction c) {
        for(var dir:Direction.values()) {
            var at=c.b.relative(dir); var s=c.l.getBlockState(at);
            if(s.getBlock() instanceof ButtonBlock button && allowed(c.p,at)) { button.press(s,c.l,at,c.p); return true; }
        } return false;
    }
    static boolean book(ItemStack s) { return s.has(DataComponents.WRITTEN_BOOK_CONTENT) || s.has(DataComponents.WRITABLE_BOOK_CONTENT) || s.is(Items.PAPER); }
    private static ItemStack reading(LivingEntity reader) {
        if (book(reader.getMainHandItem())) return reader.getMainHandItem();
        return book(reader.getOffhandItem()) ? reader.getOffhandItem() : ItemStack.EMPTY;
    }

    static List<String> excerpts(List<String> pages) {
        var plain = pages.stream().map(String::strip).filter(t -> !t.isEmpty()).toList();
        if (plain.isEmpty()) return List.of();
        var lines = new LinkedHashSet<String>();
        for (int i : new int[]{0, plain.size()/2, plain.size()-1}) {
            String part = plain.get(i).replaceAll("\\s+", " ");
            int count = part.codePointCount(0,part.length());
            if (count>120) part = part.substring(0,part.offsetByCodePoints(0,120))+"…";
            lines.add(part);
        }
        return List.copyOf(lines);
    }

    static boolean readBook(PerkAction c,ItemStack s,boolean skim) {
        if (!book(s) || marked(s,"seal") && !mayStrip(c.p,s)) return false;
        var written = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        var draft = s.get(DataComponents.WRITABLE_BOOK_CONTENT);
        boolean filter = c.p.isTextFilteringEnabled();
        var pages = new ArrayList<String>();
        if (written!=null) for(var page:written.pages()) pages.add(page.get(filter).getString());
        else if (draft!=null) for(var page:draft.pages()) pages.add(page.get(filter));
        var lore=s.get(DataComponents.LORE);
        if (lore!=null) for(var line:lore.lines()) pages.add(line.getString());
        var lines=new ArrayList<Component>();
        lines.add(Component.literal(label(s)));
        if (written!=null && !written.author().isBlank()) lines.add(Component.literal(written.author()));
        if (skim) for(var sample:excerpts(pages)) lines.add(Component.literal(sample));
        else {
            // The shared reading window holds 64 rows. Keep all 100 book pages and strip click actions.
            for(int i=0;i<pages.size() && lines.size()<64;i+=2)
                lines.add(Component.literal(pages.get(i)+(i+1<pages.size()?"\n\n"+pages.get(i+1):"")));
        }
        Cue.read(c.p,lines);
        return true;
    }
    static boolean sweep(PerkAction c) {
        for(ItemEntity i:near(c.p,ItemEntity.class,6)) if(!i.hasPickUpDelay() && c.p.hasLineOfSight(i)) push(i,c.b.above().getCenter().subtract(i.position()).scale(.15));
        return true;
    }
    static int bin(ItemStack stack) {
        if (stack.is(net.neoforged.neoforge.common.Tags.Items.INGOTS)
                || stack.is(net.neoforged.neoforge.common.Tags.Items.NUGGETS)
                || stack.is(net.neoforged.neoforge.common.Tags.Items.RAW_MATERIALS)
                || stack.is(Items.IRON_BARS) || stack.is(Items.CHAIN)) return 0;
        if (stack.has(DataComponents.FOOD) || stack.is(com.cybersicilian.exile_core.food.ExileFood.ROT.get())
                || ComposterBlock.COMPOSTABLES.containsKey(stack.getItem())) return -1;
        if (stack.getBurnTime(null)>0 || stack.is(com.cybersicilian.exile_core.garbage.GarbageRegistry.GARBAGE_ITEM.get())) return 1;
        return 2;
    }

    static boolean sort(PerkAction c) {
        boolean moved=false;
        for (ItemEntity item:near(c.p,ItemEntity.class,5)) {
            if (item.hasPickUpDelay() || !c.p.hasLineOfSight(item) || !allowed(c.p,item.blockPosition())
                    || item.getTarget()!=null && !item.getTarget().equals(c.p.getUUID())
                    || item.getOwner()!=null && item.getOwner()!=c.p) continue;
            int lane=bin(item.getItem());
            if (lane==2) continue;
            var dest=c.b.above().offset(lane*2,0,0);
            if (!allowed(c.p,dest) || !c.l.isEmptyBlock(dest)
                    || !c.l.getBlockState(dest.below()).isFaceSturdy(c.l,dest.below(),Direction.UP)) continue;
            var delta=dest.getBottomCenter().add(0,.1,0).subtract(item.position());
            if (!c.l.noCollision(item,item.getBoundingBox().expandTowards(delta))) continue;
            item.setPos(item.position().add(delta));
            item.setDeltaMovement(Vec3.ZERO);
            item.hurtMarked=true;
            moved=true;
        }
        return moved;
    }
    private static boolean canStraighten(PerkAction c) {
        if (c.target instanceof ItemFrame frame) {
            if (frame.getRotation() == 0 || !allowed(c.p, frame.getPos())) return false;
            var data = new CompoundTag();
            frame.addAdditionalSaveData(data);
            return !data.getBoolean("Fixed") && !Locks.keepsOut(c.l, frame.getPos(), c.p);
        }
        if (c.target instanceof Painting painting) {
            var anchor = painting.getPos();
            var back = anchor.relative(painting.getDirection().getOpposite());
            return allowed(c.p, anchor) && allowed(c.p, back) && !Locks.keepsOut(c.l, back, c.p) && painting.survives();
        }
        return c.edit() && c.l.getBlockEntity(c.b) instanceof SignBlockEntity sign && !sign.isWaxed()
                && c.s.hasProperty(BlockStateProperties.ROTATION_16) && c.s.getValue(BlockStateProperties.ROTATION_16) % 4 != 0;
    }

    /** Re-anchor the same painting using its own dimensions and wall. No respawn, variant draw or item drop. */
    static void square(Painting painting) {
        var pos = painting.getPos();
        painting.setYRot(painting.getDirection().toYRot());
        painting.setXRot(0);
        painting.setPos(pos.getX(), pos.getY(), pos.getZ());
    }

    static boolean straighten(PerkAction c) {
        if (!canStraighten(c)) return false;
        if (c.target instanceof ItemFrame frame) frame.setRotation(0);
        else if (c.target instanceof Painting painting) square(painting);
        else return c.l.setBlockAndUpdate(c.b,c.s.setValue(BlockStateProperties.ROTATION_16,
                Math.round(c.s.getValue(BlockStateProperties.ROTATION_16)/4f)*4%16));
        return true;
    }

    static void tick(ServerPlayer p) {
        if(p.tickCount%20!=0) return;
        var hit=(BlockHitResult)p.pick(4,1,false);
        if(hit.getType()!=HitResult.Type.BLOCK) return;
        var be=p.level().getBlockEntity(hit.getBlockPos());
        if(be!=null && be.getPersistentData().contains("exile_comment") && ready(p,"readComment",80))
            tell(p,p,be.getPersistentData().getString("exile_comment"));
    }
}
