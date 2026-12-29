package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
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
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.capabilities.Capabilities;

final class FieldObjects {
    static void init() {
        NeoForge.EVENT_BUS.addListener(FieldObjects::collect);
        NeoForge.EVENT_BUS.addListener(FieldObjects::use);
        NeoForge.EVENT_BUS.addListener(FieldObjects::craft);
        NeoForge.EVENT_BUS.addListener(FieldObjects::enchant);
        NeoForge.EVENT_BUS.addListener(FieldObjects::grind);
        ServerPerkTicks.add(e->tick((ServerPlayer)e.getEntity()));
        add("collector.swap_doubles", "a duplicate and a fellow collector", "Exchange held duplicates when both agree.",
                c -> c.ally() && c.h.getCount()>1 && has((ServerPlayer)c.target,"collector.swap_doubles"), c -> swap(c));
        add("collector.shelf_space", "an item, an off-hand item frame and a flat surface", "Place one item in a display frame.",
                c -> c.edit() && c.face==Direction.UP && !c.h.isEmpty() && c.o.is(Items.ITEM_FRAME), c -> display(c));
        add("collector.missing_piece", "one piece of a tagged set", "Find a missing piece and its source.",
                c -> !c.h.isEmpty(), c -> missing(c));
        add("criminal.loose_board", "a plank floor", "Stash a stack underfoot. Return empty-handed.",
                c -> c.edit() && c.s.is(BlockTags.PLANKS), c -> cache(c,"board"));
        add("curating.label", "paper and a display", "Label the piece with its origin.",
                c -> c.target instanceof ItemFrame f && !f.getItem().isEmpty() && c.h.is(Items.PAPER), c -> card(c));
        add("curating.dust", "a cloth or brush", "Dust the display.",
                c -> c.target instanceof ItemFrame && c.hand(".*(brush|cloth|wool)"), c -> { c.target.setInvisible(false); c.target.setGlowingTag(true); Cue.motes(c.l,c.target.position(),ParticleTypes.CLOUD,4,.1); return true; });
        add("enchanting.makers_seal", "an enchanted item you sealed", "Release your seal at a table.",
                c -> c.at(".*enchanting_table") && read(c.h,"seal").equals(Characters.id(c.p).toString()), c -> { mark(c.h,"seal",""); return true; });
        add("enchanting.salt_ring", "salt and a cursed item in your off hand", "Place it in a salt ring. Return empty-handed to lift it.",
                c -> c.edit() && (c.h.isEmpty() || c.hand(".*salt") && CurseSight.cursed(c.o)), c -> ward(c,false));
        add("enchanting.bury_the_curse", "a cursed item and soil", "Bury it. Dig it up empty-handed after eight days.",
                c -> c.edit() && c.s.is(BlockTags.DIRT) && (c.h.isEmpty() || CurseSight.cursed(c.h)), c -> ward(c,true));
        add("enchanting.read_the_spines", "a bookshelf", "Read the spines.",
                c -> c.at(".*bookshelf"), c -> contents(c));
        add("enchanting.dog_ear", "enchanted book or marked page and an off-hand tool at the table", "Fold the page, then use the marked book at a table to apply its enchantment.",
                c -> c.h.is(Items.ENCHANTED_BOOK), c -> dogEar(c));
        add("forgery.trace", "paper and a signed book in the off hand", "Trace the author’s signature.",
                c -> c.h.is(Items.PAPER) && c.o.has(DataComponents.WRITTEN_BOOK_CONTENT), c -> c.make(named(Items.PAPER,c.o.get(DataComponents.WRITTEN_BOOK_CONTENT).author())));
        add("forgery.blot", "quill book and off-hand bread", "Lift the ink.",
                c -> c.h.has(DataComponents.WRITABLE_BOOK_CONTENT) && c.o.is(Items.BREAD), c -> { c.h.set(DataComponents.WRITABLE_BOOK_CONTENT,WritableBookContent.EMPTY); c.o.shrink(1); return true; });
        add("gift_giving.wrap", "one stack and off-hand paper", "Wrap a stack. Anyone can use the parcel to open it.",
                c -> !c.h.isEmpty() && c.o.is(Items.PAPER) && packable(c.h), c -> wrap(c));
        add("gift_giving.gift_card", "a wrapped gift and off-hand named paper", "Add the paper’s line to the gift.",
                c -> gift(c.h) && c.o.is(Items.PAPER) && c.o.has(DataComponents.CUSTOM_NAME), c -> { mark(c.h,"card",label(c.o)); c.o.shrink(1); return true; });
        add("grave_robbing.read_the_stone", "a headstone or grave", "Read the grave goods.",
                c -> c.at(".*(grave|tomb|headstone|coffin).*"), c -> contents(c));
        add("grave_robbing.sound_the_lid", "a coffin or chest", "Listen for contents.",
                c -> c.at(".*(coffin|chest|grave|sarcophagus).*"), c -> { boolean full=!items(c).isEmpty(); sound(c.p,SoundEvents.WOOD_HIT,full?.5f:1.7f); return true; });
        add("hoarding.sit_on_it", "a store", "Count your hoard.",
                c -> c.edit() && c.l.getBlockEntity(c.b) instanceof Container, c -> contents(c));
        add("hoarding.squirrel_away", "soil", "Bury a stack. Return empty-handed to dig it up.",
                c -> c.edit() && c.s.is(BlockTags.DIRT), c -> cache(c,"soil"));
        add("logistics.manifest", "a parcel", "View its manifest.",
                c -> c.h.has(DataComponents.CONTAINER) || gift(c.h), c -> manifest(c));
        add("logistics.fragile", "a package", "Mark a single parcel fragile.",
                c -> c.h.getCount()==1 && (c.hand(".*(crate|package|parcel|box).*") || gift(c.h)), c -> { mark(c.h,"fragile","1"); c.h.set(DataComponents.MAX_STACK_SIZE,1); return true; });
        add("overachiever.gold_star", "an item made at mastery", "Affix a gold star.",
                c -> marked(c.h,"master") && !marked(c.h,"star"), c -> { mark(c.h,"star","1"); sign(c.h,"★ "+label(c.h)); return true; });
        add("percussive_maintenance.kick_the_tyres", "a machine", "Hear whether it contains items.",
                c -> c.edit() && c.l.getBlockEntity(c.b)!=null, c -> { sound(c.p,SoundEvents.ANVIL_HIT,items(c).isEmpty()?1.8f:.5f); return true; });
        add("percussive_maintenance.dislodge", "a chute or funnel", "Shake one trapped item into the outlet.",
                c -> c.edit() && c.at(".*(chute|funnel|hopper)"), c -> dislodge(c));
        add("programming.comment", "named paper", "Attach a comment to this program.",
                c -> c.edit() && OddJobsWaveNinePerks.isProgramBlock(c.s) && c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> comment(c));
        add("programming.step_through", "a program with an adjacent button", "Pulse the clock by one step.",
                c -> c.edit() && OddJobsWaveNinePerks.isProgramBlock(c.s), c -> step(c));
        add("property.inventory", "your house", "List furnishings in the Ledger.",
                c -> Houses.inHome(c.p,c.b), c -> inventory(c));
        add("reading.flick_through", "a book", "Read its first page.",
                c -> book(c.h), c -> readBook(c,c.h));
        add("reading.read_upside_down", "a reader", "Read what they hold.",
                c -> c.living!=null && book(c.living.getMainHandItem()), c -> readBook(c,c.living.getMainHandItem()));
        add("smuggling.false_bottom", "a barrel or crate and off-hand planks", "Fit a private compartment. Use empty-handed to retrieve.",
                c -> c.edit() && c.at(".*(barrel|crate)") && !Locks.keepsOut(c.l,c.b,c.p), c -> bottom(c));
        add("tidying.sweep", "a broom or brush", "Sweep loose items into one place.",
                c -> c.hand(".*(broom|brush)") && c.edit(), c -> sweep(c));
        add("tidying.straighten", "a frame or sign", "Square it up.",
                c -> c.target instanceof ItemFrame || c.edit() && c.s.hasProperty(BlockStateProperties.ROTATION_16), c -> straighten(c));
        add("warding.keepsake", "a keepsake and a party member", "Give one to the ally. It signals their fall.",
                c -> c.ally() && !c.h.isEmpty(), c -> {
            var token=c.h.split(1); mark(token,"keeper",Characters.id(c.p).toString()); give((ServerPlayer)c.target,token); return true;
        });
        add("waste_management.sort_the_bins", "a loose pile", "Sort metal, fuel and compost into piles.",
                c -> c.edit(), c -> sort(c));
    }

    private static String id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    private static void collect(ItemEntityPickupEvent.Post e) {
        if(!(e.getPlayer() instanceof ServerPlayer p) || !has(p,"collector.tick_it_off")) return;
        ItemStack item=e.getOriginalStack();
        var d=state(p);
        if(!d.contains("collection")) d.put("collection",new CompoundTag());
        var seen=d.getCompound("collection");
        if(seen.contains(id(item))) return;
        seen.putBoolean(id(item),true);
        LedgerNotes.add(p.server,Characters.id(p),"%s",List.of(Component.literal("✓ "+label(item))));
    }
    private static boolean missing(PerkAction c) {
        var seen=c.data.getCompound("collection");
        for(var key:c.h.getTags().toList()) {
            var set=BuiltInRegistries.ITEM.getTag(key).orElse(null);
            if(set==null || set.size()<2 || set.size()>80) continue;
            for(var part:set) {
                var item=new ItemStack(part);
                if(!seen.contains(id(item)) && !c.p.getInventory().contains(item)) {
                    c.show(item); return FieldWays.note(c,label(item)+" · "+key.location());
                }
            }
        }
        return false;
    }
    private static void craft(PlayerEvent.ItemCraftedEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !has(p,"overachiever.gold_star")) return;
        for(String id:SkillLevels.skills()) if(com.cybersicilian.exile.rules.Skill.byId(id).filter(s->ExileSkills.level(p,s)>=99).isPresent()) {
            mark(e.getCrafting(),"master",id); break;
        }
    }
    private static boolean swap(PerkAction c) {
        ServerPlayer q=(ServerPlayer)c.target; var other=q.getMainHandItem();
        if(other.getCount()<2 || c.h.is(other.getItem())) return false;
        var d=state(q);
        if(!active(q,"trade") || !d.getString("offer").equals(c.p.getStringUUID()+id(other)+id(c.h))) {
            c.data.putString("offer",q.getStringUUID()+id(c.h)+id(other)); start(c.p,"trade",200);
            Cue.show(q,c.p.blockPosition(),c.h,1); return true;
        }
        d.remove("trade"); var mine=c.h.split(1); give(c.p,other.split(1)); give(q,mine); return true;
    }
    private static boolean display(PerkAction c) {
        var f=new ItemFrame(c.l,c.b.above(),Direction.UP);
        if(!f.survives() || !allowed(c.p,c.b.above()) || !c.l.addFreshEntity(f)) return false;
        c.o.shrink(1); f.setItem(c.h.split(1)); return true;
    }
    private static boolean card(PerkAction c) {
        var f=(ItemFrame)c.target;
        if(!allowed(c.p,f.blockPosition())) return false;
        var d=tag(f.getItem());
        String who=d.getString(OddJobsWaveSixPerks.PROVENANCE_WHO_KEY);
        f.setCustomName(Component.literal((who.isBlank()?label(c.h):who)+" · "+label(f.getItem())));
        f.setCustomNameVisible(true); c.h.shrink(1); return true;
    }
    private static boolean cache(PerkAction c,String key) {
        if(c.data.contains(key)) {
            var box=c.data.getCompound(key);
            if(!c.h.isEmpty() || box.getLong("where")!=c.b.asLong() || !box.getString("world").equals(c.l.dimension().location().toString())) return false;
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
            if(buried && active(c.p,"moon")) return false;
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
        box.put("item",c.o.save(c.l.registryAccess())); c.data.put(key,box); c.o.setCount(0); c.h.shrink(1); return true;
    }
    static boolean mayStrip(ServerPlayer p,ItemStack h) { return !marked(h,"seal") || Characters.id(p).toString().equals(read(h,"seal")); }
    static void enchant(PlayerEnchantItemEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && has(p,"enchanting.makers_seal")) mark(e.getEnchantedItem(),"seal",Characters.id(p).toString());
    }
    static void grind(GrindstoneEvent.OnPlaceItem e) {
        if(marked(e.getTopItem(),"seal") || marked(e.getBottomItem(),"seal")) e.setCanceled(true);
    }
    static boolean dogEar(PerkAction c) {
        if(!marked(c.h,"dog")) { mark(c.h,"dog","1"); return true; }
        if(!c.at(".*enchanting_table") || c.o.isEmpty() || !mayStrip(c.p,c.h)) return false;
        var book=EnchantmentHelper.getEnchantmentsForCrafting(c.h);
        for(var h:book.keySet()) if(h.value().canEnchant(c.o) && EnchantmentHelper.isEnchantmentCompatible(c.o.getEnchantments().keySet(),h)) {
            c.o.enchant(h,book.getLevel(h)); c.h.shrink(1); return true;
        }
        return false;
    }
    static boolean gift(ItemStack s) { return tag(s).contains("exile_gift"); }
    static boolean packable(ItemStack s) { return !gift(s) && s.canFitInsideContainerItems() && !s.has(DataComponents.CONTAINER); }
    static boolean wrap(PerkAction c) {
        var box=named(Items.KNOWLEDGE_BOOK,"Wrapped gift");
        box.set(DataComponents.MAX_STACK_SIZE,1);
        CustomData.update(DataComponents.CUSTOM_DATA,box,t->t.put("exile_gift",c.h.save(c.l.registryAccess())));
        c.o.shrink(1); c.h.setCount(0); give(c.p,box); return true;
    }
    private static ItemStack unwrap(ServerPlayer p,ItemStack s) {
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
    static boolean inventory(PerkAction c) {
        Map<String,Integer> furniture=new TreeMap<>();
        for(var pos:BlockPos.betweenClosed(c.p.blockPosition().offset(-6,-2,-6),c.p.blockPosition().offset(6,3,6))) {
            var s=c.l.getBlockState(pos);
            if((s.hasBlockEntity() || name(s).matches(".*(chair|carpet|table|sofa|shelf|bed|painting).*")) && Houses.inHome(c.p,pos))
                furniture.merge(s.getBlock().getName().getString(),1,Integer::sum);
        }
        return FieldWays.note(c,String.join(", ",furniture.entrySet().stream().limit(24).map(e->e.getKey()+" × "+e.getValue()).toList()));
    }
    static boolean book(ItemStack s) { return s.has(DataComponents.WRITTEN_BOOK_CONTENT) || s.has(DataComponents.WRITABLE_BOOK_CONTENT) || s.is(Items.PAPER); }
    static boolean readBook(PerkAction c,ItemStack s) {
        var book=s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        var draft=s.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if(book!=null && !book.pages().isEmpty()) Cue.read(c.p,List.of(book.pages().getFirst().get(c.p.isTextFilteringEnabled())));
        else if(draft!=null && !draft.pages().isEmpty()) return c.say(draft.pages().getFirst().get(c.p.isTextFilteringEnabled()));
        else return c.say(label(s));
        return true;
    }
    static boolean sweep(PerkAction c) {
        for(ItemEntity i:near(c.p,ItemEntity.class,6)) if(!i.hasPickUpDelay() && c.p.hasLineOfSight(i)) push(i,c.b.above().getCenter().subtract(i.position()).scale(.15));
        return true;
    }
    static boolean sort(PerkAction c) {
        for(ItemEntity i:near(c.p,ItemEntity.class,5)) if(!i.hasPickUpDelay() && c.p.hasLineOfSight(i)) {
            ItemStack s=i.getItem();
            int lane=s.has(DataComponents.FOOD)?-1:s.getBurnTime(null)>0?1:0;
            push(i,c.b.above().getCenter().add(2*lane,0,0).subtract(i.position()).scale(.18));
        } return true;
    }
    static boolean straighten(PerkAction c) {
        if(c.target instanceof ItemFrame frame && allowed(c.p,frame.blockPosition())) { frame.setRotation(0); return true; }
        return c.edit() && c.l.setBlockAndUpdate(c.b,c.s.setValue(BlockStateProperties.ROTATION_16,
                Math.round(c.s.getValue(BlockStateProperties.ROTATION_16)/4f)*4%16));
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
