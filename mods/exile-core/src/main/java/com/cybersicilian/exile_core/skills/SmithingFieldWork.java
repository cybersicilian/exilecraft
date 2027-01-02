package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.pottery.CrucibleBlockEntity;
import com.cybersicilian.exile_core.pottery.CrucibleItem;
import com.cybersicilian.exile_core.pottery.Molten;
import com.cybersicilian.exile_core.pottery.MouldBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryTables;
import com.cybersicilian.exile_core.shop.ShopPrice;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;

import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.SmithingMakePerks.*;

final class SmithingFieldWork {
    private SmithingFieldWork() {}

    static void init() {
        OffhandUse.register("exile_core.ledger.offhand.transfer", s -> s.getItem() instanceof CrucibleItem);
        add("smithing.maker_s_mark", "an anvil and gear to sign", "Crouch and use gear on an anvil to sign it. With empty hands, call back your visible dropped gear within 24 m.",
                c -> c.h.isEmpty() && c.o.isEmpty() && nearby(c) != null, SmithingFieldWork::recall);
        recipe("smithing.hand_crucible", "a fired crucible and an off-hand nugget", "Hold the crucible over a lit campfire or furnace to melt one compatible nugget. With practice, a placed crucible melts your charges twice as fast.",
                c -> c.edit() && c.h.getItem() instanceof CrucibleItem && c.o.is(NUGGETS)
                        && isLitForge(c.s) && PotteryTables.melting(c.o) != null, SmithingFieldWork::melt);
        recipe("smithing.remelt", "a fired crucible and a cooled mould by heat", "Reclaim a whole pour before opening its mould. To salvage plain broken gear, crouch and use it at a lit furnace with shears off hand.",
                c -> c.edit() && c.h.getItem() instanceof CrucibleItem && c.l.getBlockEntity(c.b) instanceof MouldBlockEntity m
                        && !m.empty() && !m.hot() && BodyTemperature.fireNear(c.l,c.b),
                c -> c.l.getBlockEntity(c.b) instanceof MouldBlockEntity m && m.reclaim(c.h));
        recipe("smithing.alloy_lore", "two fired crucibles with room for a matching metal", "Transfer up to one ingot from the main hand into the other crucible. Different metals stay separate.",
                c -> c.h.getItem() instanceof CrucibleItem && c.o.getItem() instanceof CrucibleItem
                        && c.h.has(PotteryRegistry.MOLTEN.get()), c -> transfer(c.h, c.o));
    }

    static boolean signed(ServerPlayer p, ItemStack gear) {
        String id = tag(gear).getString(MAKER_UUID_KEY);
        return !id.isEmpty() && (id.equals(Characters.id(p).toString()) || id.equals(p.getUUID().toString()));
    }

    private static ItemEntity nearby(PerkAction c) {
        ItemEntity closest = null;
        for (var drop : near(c.p, ItemEntity.class, 24)) {
            if (drop.hasPickUpDelay() || drop.getOwner() != c.p && !c.p.getUUID().equals(drop.getTarget())
                    || drop.getTarget() != null && !drop.getTarget().equals(c.p.getUUID())
                    || !signed(c.p, drop.getItem()) || ShopPrice.marked(drop.getItem())
                    || !allowed(c.p, drop.blockPosition()) || !c.p.hasLineOfSight(drop)) continue;
            if (closest == null || c.p.distanceToSqr(drop) < c.p.distanceToSqr(closest)) closest = drop;
        }
        return closest;
    }

    private static boolean recall(PerkAction c) {
        var drop = nearby(c);
        if (drop == null) return false;
        drop.playerTouch(c.p);
        return drop.isRemoved();
    }

    private static boolean melt(PerkAction c) {
        var row = PotteryTables.melting(c.o);
        if (row == null || row.amount() <= 0 || row.amount() > 10) return false;
        if (!fill(c.h, new Molten(row.fluid(), row.amount()))) return false;
        c.o.consume(1,c.p);
        return true;
    }

    static boolean transfer(ItemStack source, ItemStack receiver) {
        if (source == receiver || !(source.getItem() instanceof CrucibleItem)) return false;
        var from = source.get(PotteryRegistry.MOLTEN.get());
        var into = receiver.get(PotteryRegistry.MOLTEN.get());
        if (from == null || from.frozen() || from.amount() <= 0) return false;
        int n = Math.min(Math.min(90, from.amount()), CrucibleBlockEntity.CAPACITY - (into == null ? 0 : into.amount()));
        if (n <= 0 || !fill(receiver, from.portion(n))) return false;
        if (n == from.amount()) source.remove(PotteryRegistry.MOLTEN.get());
        else source.set(PotteryRegistry.MOLTEN.get(), from.portion(from.amount() - n));
        return true;
    }

    private static boolean fill(ItemStack container, Molten metal) {
        if (!(container.getItem() instanceof CrucibleItem) || container.getCount() != 1) return false;
        var current = container.get(PotteryRegistry.MOLTEN.get());
        if (current != null && (current.frozen() || !current.fluid().equals(metal.fluid()))) return false;
        int held = current == null ? 0 : current.amount();
        if (held < 0 || metal.amount() <= 0 || metal.amount() > CrucibleBlockEntity.CAPACITY - held) return false;
        container.set(PotteryRegistry.MOLTEN.get(), new Molten(metal.fluid(), metal.amount() + held,
                current == null ? metal.heat() : Math.min(current.heat(), metal.heat()), false));
        return true;
    }

    /** Use the repair ingredient of the actual tool tier, including modded repair tags. */
    static ItemStack body(ItemStack tool) {
        if (!(tool.getItem() instanceof TieredItem tier)) return ItemStack.EMPTY;
        for (ItemStack item : tier.getTier().getRepairIngredient().getItems())
            if (item.is(INGOTS)) return item;
        return ItemStack.EMPTY;
    }

    static boolean weldable(ItemStack tool, ItemStack metal) {
        return metal.is(INGOTS) && !BrokenGear.isBroken(tool) && BrokenGear.managed(tool)
                && !body(tool).isEmpty() && !BrokenGear.fits(tool, metal)
                && !ShopPrice.marked(metal) && !ShopPrice.marked(tool);
    }

    static boolean identify(ServerPlayer p, ItemStack held) {
        var base = body(held);
        var melt = PotteryTables.melting(held);
        if (base.isEmpty() && melt == null && !held.is(INGOTS) && !held.is(NUGGETS)
                && remeltYield(held).isEmpty()) return false;
        var out = Component.empty();
        if (!base.isEmpty()) out.append(base.getHoverName());
        else out.append(held.getItem().getDescription());
        if (melt != null) out.append(" · ").append(Molten.fluidName(melt.fluid())).append(" · " + melt.amount() + " mB");
        String edge = tag(held).getString("exile_weld_metal");
        if (!edge.isEmpty()) BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(edge))
                .ifPresent(it -> out.append(" · ").append(it.getDescription()));
        ItemStack salvage = remeltYield(held);
        if (!salvage.isEmpty()) out.append(" · " + salvage.getCount() + " × ").append(salvage.getHoverName());
        p.displayClientMessage(out, true);
        return true;
    }
}
