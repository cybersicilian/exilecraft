package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;

/** A bed stores one parcel. A ribbon only points at a real parcel in a chest and never contains a copy. */
final class GiftDelivery {
    static final String BED = "meal_gift", RIBBON = "wrapped_chest";
    private static final String WRAP = "exile_gift", OWNER = "recipient", STORED = "package", ID = "exile_parcel_id";
    private static final DustParticleOptions BAND = new DustParticleOptions(new Vector3f(.93F,.14F,.08F),.8F);

    private GiftDelivery() {}

    static void init() {
        PerkAction.add("gift_giving.care_package", "a wrapped perishable meal and a party member’s home bed",
                "Leave the meal on the bed. It stops ageing there. Your friend collects it with an empty hand.",
                c -> c.edit() && c.s.getBlock() instanceof BedBlock && parcel(c.h) && bedOwner(c) != null, GiftDelivery::leave);
        PerkAction.add("gift_giving.ribbon", "a wrapped gift and a party member’s unlocked home chest",
                "Put the gift in a free slot. A ribbon marks the chest until that parcel leaves.",
                c -> c.edit() && c.l.getBlockEntity(c.b) instanceof ChestBlockEntity && parcel(c.h)
                        && chestOwner(c) != null, GiftDelivery::ribbon);
    }

    static boolean wraps(ItemStack paper) { return RoleMaterials.blankSheet(paper); }

    static boolean card(ItemStack paper) {
        if (!paper.has(DataComponents.CUSTOM_NAME) || paper.getHoverName().getString().isBlank()) return false;
        var plain = paper.copyWithCount(1);
        plain.remove(DataComponents.CUSTOM_NAME);
        return wraps(plain) && !ShopPrice.marked(paper);
    }

    static ItemStack stamped(ServerLevel level, ItemStack stack) {
        var copy = stack.copy();
        var food = FoodStacks.food(copy);
        if (food != null && !copy.has(ExileFood.STAMP.get())) copy.set(ExileFood.STAMP.get(),
                FoodStamp.of(FoodStacks.today(level),0,0,FoodStacks.shelf(copy,food)));
        return copy;
    }

    private static boolean parcel(ItemStack s) {
        return s.getCount() == 1 && FieldObjects.gift(s) && !ShopPrice.marked(s);
    }

    private static ServerPlayer bedOwner(PerkAction c) {
        var other = c.b.relative(BedBlock.getConnectedDirection(c.s));
        for (var q : Fellows.partyAwake(c.p)) {
            if (q.level() != c.l) continue;
            var at = Houses.homeBed(q,c.l.dimension()).orElse(null);
            if (c.b.equals(at) || other.equals(at)) return q;
        }
        return null;
    }

    private static ServerPlayer chestOwner(PerkAction c) {
        for (var q : Houses.ownersAt(c.l,c.b)) if (q != c.p && Fellows.sameParty(c.p,q)) return q;
        return null;
    }

    private static boolean leave(PerkAction c) {
        var q = bedOwner(c);
        var item = FieldObjects.unwrap(c.p,c.h);
        var stamp = item.get(ExileFood.STAMP.get());
        long day = FoodStacks.today(c.l);
        if (q == null || stamp == null || !stamp.rots() || stamp.stage(day) == Spoilage.Stage.ROTTEN
                || FieldMarks.markedAt(c.l,c.b.relative(BedBlock.getConnectedDirection(c.s)),BED)) return false;
        var encoded = c.h.save(c.l.registryAccess());
        if (!FieldMarks.place(c,BED,0,Long.MAX_VALUE-c.now)) return false;
        var record = FieldMarks.get(c.l).sites.get(c.b.asLong());
        record.putUUID(OWNER,Characters.id(q));
        record.putLong("left",day);
        record.put(STORED,encoded);
        c.h.shrink(1);
        return true;
    }

    static FoodStamp held(FoodStamp stamp, long left, long now) {
        long preserved = Math.max(0,now-left);
        return FoodStamp.of(Math.min(now,stamp.batchDay()+preserved), stamp.grade(),stamp.cookLevel(),stamp.shelf());
    }

    static ItemStack packageAt(ServerLevel l, CompoundTag record) {
        var wrapper = ItemStack.parseOptional(l.registryAccess(),record.getCompound(STORED));
        if (!FieldObjects.gift(wrapper)) return ItemStack.EMPTY;
        var item = ItemStack.parse(l.registryAccess(),PerkAction.tag(wrapper).get(WRAP)).orElse(ItemStack.EMPTY);
        var stamp = item.get(ExileFood.STAMP.get());
        if (stamp != null) {
            item.set(ExileFood.STAMP.get(),held(stamp,record.getLong("left"),FoodStacks.today(l)));
            CustomData.update(DataComponents.CUSTOM_DATA,wrapper,t -> t.put(WRAP,item.save(l.registryAccess())));
        }
        return wrapper;
    }

    static void collect(PlayerInteractEvent.RightClickBlock e, ServerPlayer p, CompoundTag t) {
        if (!e.getItemStack().isEmpty() || !p.isAlive() || p.isSpectator() || !t.hasUUID(OWNER)
                || !Characters.is(p,t.getUUID(OWNER)) || !(p.level().getBlockState(e.getPos()).getBlock() instanceof BedBlock)) return;
        var gift = packageAt(p.serverLevel(),t);
        var marks = FieldMarks.get(p.serverLevel());
        if (gift.isEmpty() || !marks.sites.remove(e.getPos().asLong(),t)) return;
        marks.setDirty();
        PerkAction.give(p,gift);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean ribbon(PerkAction c) {
        var q = chestOwner(c);
        if (q == null || !(c.l.getBlockEntity(c.b) instanceof ChestBlockEntity chest) || chest.getLootTable() != null
                || ChestBlock.isChestBlockedAt(c.l,c.b) || !chest.canOpen(c.p)) return false;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (!chest.getItem(i).isEmpty()) continue;
            if (!FieldMarks.place(c,RIBBON,0,Long.MAX_VALUE-c.now)) return false;
            UUID id = UUID.randomUUID();
            var record = FieldMarks.get(c.l).sites.get(c.b.asLong());
            record.putUUID(ID,id);
            record.putUUID(OWNER,Characters.id(q));
            ItemStack item = c.h.split(1);
            CustomData.update(DataComponents.CUSTOM_DATA,item,t -> t.putUUID(ID,id));
            chest.setItem(i,item);
            chest.setChanged();
            return true;
        }
        return false;
    }

    static boolean inChest(ChestBlockEntity chest, UUID id) {
        if (chest.getLootTable() != null) return false;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            var item = chest.getItem(i);
            var d = item.get(DataComponents.CUSTOM_DATA);
            if (d == null || !d.contains(ID)) continue;
            var tag = d.copyTag();
            if (tag.hasUUID(ID) && id.equals(tag.getUUID(ID)) && tag.contains(WRAP)) return true;
        }
        return false;
    }

    static boolean tick(ServerLevel l, BlockPos b, BlockState s, CompoundTag t) {
        boolean bed = BED.equals(t.getString("kind"));
        if (bed && (!(s.getBlock() instanceof BedBlock) || !PerkAction.name(s).equals(t.getString("block")))) {
            var item = packageAt(l,t);
            if (item.isEmpty()) return true;
            var drop = new ItemEntity(l,b.getX()+.5,b.getY()+.5,b.getZ()+.5,item);
            return !l.addFreshEntity(drop);
        }
        if (l.getGameTime()%20 != 0) return true;
        if (!bed && (!(l.getBlockEntity(b) instanceof ChestBlockEntity chest) || !t.hasUUID(ID)
                || !inChest(chest,t.getUUID(ID)))) return false;
        var viewer = t.hasUUID(OWNER) ? Characters.awake(l.getServer(),t.getUUID(OWNER)) : null;
        if (viewer != null && viewer.level() == l && viewer.distanceToSqr(b.getCenter()) < 24*24) {
            double y = b.getY() + (bed ? .7 : 1.06);
            for (int i = -3; i <= 3; i++) {
                l.sendParticles(viewer,BAND,true,b.getX()+.5+i*.12,y,b.getZ()+.5,1,0,0,0,0);
                l.sendParticles(viewer,BAND,true,b.getX()+.5,y,b.getZ()+.5+i*.12,1,0,0,0,0);
            }
        }
        return true;
    }
}
