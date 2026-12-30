package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static com.cybersicilian.exile_core.skills.OddJobsWaveFourPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

public final class HatTricks {
    private static final String WORN = "exile_worn_hats", SEWN = "exile_crafted_hats";
    private static final String DRAW = "exile_mad_hat_day", THINK = "exile_think_hat_day";
    private HatTricks() {}

    // Only a deliberate throw can be caught early. A death drop or reserved parcel is not a toss.
    private static final java.util.Map<ItemEntity,java.util.UUID> tossed = new java.util.WeakHashMap<>();
    static void tossed(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && NicheActs.real(p)) tossed.put(e.getEntity(),p.getUUID());
    }

    private static String kindOf(ItemStack hat) { return BuiltInRegistries.ITEM.getKey(hat.getItem()).toString(); }
    private static long day(ServerPlayer p) { return Math.floorDiv(p.level().getDayTime(),24000); }

    /** Read old comma-separated strings once. The new set uses complete registry keys, including namespaces. */
    private static CompoundTag history(ServerPlayer p, String key) {
        var d = state(p);
        if (!d.contains(key)) {
            var saved = new CompoundTag();
            var old = p.getPersistentData();
            for (String id : old.getString(key).split(",")) if (!id.isBlank()) saved.putBoolean(id,true);
            d.put(key,saved);
        }
        return d.getCompound(key);
    }

    private static boolean today(ServerPlayer p, String key) {
        var d = state(p);
        var old = p.getPersistentData();
        if (!d.contains(key) && old.contains(key)) d.putLong(key,old.getLong(key));
        return d.contains(key) && d.getLong(key) == day(p);
    }

    /** Both head slot and accessory wear run through the training hook. */
    public static void remember(ServerPlayer p, ItemStack hat) {
        if (isHat(hat)) history(p,WORN).putBoolean(kindOf(hat),true);
    }

    private static boolean known(ServerPlayer p, ItemStack hat) {
        return isHat(hat) && (history(p,WORN).contains(kindOf(hat))
                || NicheActs.memo(p).getList("hats",Tag.TAG_STRING).contains(StringTag.valueOf(kindOf(hat))));
    }

    static final String MORE = MAD_HATTER + ".more.";
    private static final String NEW = MAD_HATTER + ".new.";

    private static boolean canDraw(PerkAction c) {
        return c.h.isEmpty() && has(c.p,MAD_HATTER) && !today(c.p,DRAW);
    }

    /** The server keeps the contents that were actually offered. Only labels and choice IDs go over the wire. */
    static Map<String,ItemStack> options(PerkAction c, List<String> rows, Set<String> ids) {
        return options(c,rows,ids,0);
    }

    static Map<String,ItemStack> options(PerkAction c, List<String> rows, Set<String> ids, int start) {
        if (!canDraw(c)) return Map.of();
        var ender = c.p.getEnderChestInventory();
        Map<String,ItemStack> hats = new HashMap<>();
        for (int slot=0;start==0 && slot<ender.getContainerSize();slot++) {
            ItemStack item = ender.getItem(slot);
            if (!known(c.p,item)) continue;
            String key = MAD_HATTER + "." + slot;
            if (!ids.add(key)) continue;
            hats.put(key,item.copy());
            String name = item.getHoverName().getString().replace('\n',' ').replace('\r',' ');
            if (name.length() > 100) name = name.substring(0,100);
            rows.add(key + "\n" + (slot+1) + " · " + name
                    + "\n" + displayName(MAD_HATTER) + " · Ender Chest\nTake this hat and a daily surprise.");
        }
        // A new hat uses the item type only. Never copy enchantments, contents, names or ownership.
        var types = new java.util.TreeSet<>(history(c.p,WORN).getAllKeys());
        for (var entry : NicheActs.memo(c.p).getList("hats",Tag.TAG_STRING)) types.add(entry.getAsString());
        int index=0;
        for (String type : types) {
            if (index++<start) continue;
            var id = net.minecraft.resources.ResourceLocation.tryParse(type);
            if (id==null) continue;
            var fresh = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
            if (!known(c.p,fresh)) continue;
            if (rows.size()>=128) {
                var next = MORE+(index-1);
                rows.add(next+"\nMore Hats\nMad Hatter\nSee the next set of hats you have worn.");
                ids.add(next);
                break;
            }
            String key = NEW+index;
            if (!ids.add(key)) continue;
            hats.put(key,fresh);
            String name = fresh.getHoverName().getString().replace('\n',' ').replace('\r',' ');
            rows.add(key+"\n"+name.substring(0,Math.min(100,name.length()))
                    +"\nMad Hatter · New Hat\nConjure a fresh hat and a daily surprise.");
        }
        return hats;
    }

    static boolean recall(PerkAction c, String key, ItemStack shown) {
        if (!canDraw(c) || !known(c.p,shown)) return false;
        var ender = c.p.getEnderChestInventory();
        for (int slot=0;slot<ender.getContainerSize();slot++) {
            if (!key.equals(MAD_HATTER + "." + slot)) continue;
            if (!ItemStack.matches(shown,ender.getItem(slot))) return false;
            var hat = ender.removeItem(slot,1);
            if (hat.isEmpty()) return false;
            return finish(c,hat);
        }
        if (!key.startsWith(NEW)) return false;
        var fresh = shown.getItem().getDefaultInstance();
        return ItemStack.matches(shown,fresh) && finish(c,fresh.copyWithCount(1));
    }

    private static boolean finish(PerkAction c,ItemStack hat) {
        c.p.setItemInHand(InteractionHand.MAIN_HAND,hat);
        c.data.putLong(DRAW,day(c.p));
        var surprise = switch (c.p.getRandom().nextInt(3)) {
            case 0 -> new ItemStack(Items.COOKIE,2);
            case 1 -> new ItemStack(Items.RABBIT_FOOT);
            default -> new ItemStack(Items.GLOW_BERRIES,3);
        };
        c.p.getInventory().placeItemBackInInventory(surprise);
        sound(c.p,SoundEvents.FIREWORK_ROCKET_TWINKLE,1.25f);
        ExileXp.awardFirst(c.p,Skill.require("hats"),4.0,"mad_hatter");
        return true;
    }

    static boolean accepts(PerkAction c) {
        if (!isHat(c.h) || !FieldSociety.speaker(c) || c.mob.isBaby() || c.mob.isSleeping()
                || !c.mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty() || !c.p.hasLineOfSight(c.mob)) return false;
        String regard = FieldSociety.host.story(c.p,c.mob,"standing");
        return !regard.isBlank() && !regard.equals("100");
    }

    static boolean give(PerkAction c) {
        if (!accepts(c) || !FieldSociety.host.favour(c.p,c.mob,5)) return false;
        c.mob.setItemSlot(EquipmentSlot.HEAD,c.h.split(1));
        sound(c.mob,SoundEvents.VILLAGER_YES,1.1f);
        ExileXp.awardFirst(c.p,Skill.require("hats"),4.0,"hats_off");
        return true;
    }

    static boolean catchOne(ServerPlayer p) {
        if (!active(p,"catchHat") || !has(p,"hats.hat_trick") || !isHat(p.getMainHandItem())) {
            state(p).remove("catchHat");
            return false;
        }
        for (ItemEntity item : near(p,ItemEntity.class,3)) {
            var thrower = tossed.get(item);
            if (item.onGround() || !item.isAlive() || thrower == null || thrower.equals(p.getUUID()) || item.tickCount > 40
                    || item.distanceToSqr(p) > 9 || item.getDeltaMovement().lengthSqr() <= .01 || !p.hasLineOfSight(item)
                    || item.getTarget() != null && !p.getUUID().equals(item.getTarget())) continue;
            int count = item.getItem().getCount();
            if (p.getInventory().getFreeSlot() < 0 && p.getInventory().getSlotWithRemainingSpace(item.getItem()) < 0) continue;
            item.setNoPickUpDelay();
            item.playerTouch(p);
            if (item.isAlive() && item.getItem().getCount() >= count) continue;
            tossed.remove(item);
            state(p).remove("catchHat");
            sound(p,SoundEvents.ITEM_PICKUP,1.35f);
            return true;
        }
        return false;
    }

    /** A vanilla craft takes one per occupied slot. A stump provides its actual consumed stacks. */
    public static boolean spareGrid(ServerPlayer p, ItemStack out, Container grid) {
        if (!has(p,THINKING_CAP) || today(p,THINK)) return false;
        var cap = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!isHat(cap) || history(p,SEWN).contains(kindOf(cap))) return false;
        List<ItemStack> used = new ArrayList<>();
        for (int i=0;i<grid.getContainerSize();i++) if (!grid.getItem(i).isEmpty()) used.add(grid.getItem(i).copyWithCount(1));
        return spare(p,out,used);
    }

    public static boolean spare(ServerPlayer p, ItemStack out, List<ItemStack> used) {
        if (out.isEmpty() || !has(p,THINKING_CAP) || today(p,THINK)) return false;
        var hat = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!isHat(hat) || history(p,SEWN).contains(kindOf(hat))) return false;
        if (used.stream().mapToInt(ItemStack::getCount).sum() < 2 || SkillPassives.craftsBack(p.level(),out,used)) return false;
        for (var ing : used) {
            if (ing.isEmpty() || ing.hasCraftingRemainingItem() || ing.isDamageableItem() || ing.is(out.getItem())) continue;
            p.getInventory().placeItemBackInInventory(ing.copyWithCount(1));
            state(p).putLong(THINK,day(p));
            history(p,SEWN).putBoolean(kindOf(hat),true);
            sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.3f);
            ExileXp.awardFirst(p,Skill.require("hats"),4.0,"thinking_cap:"+kindOf(hat));
            return true;
        }
        return false;
    }
}
