package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;

import static com.cybersicilian.exile_core.skills.ArcanaCraftPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class ArcanePages {
    private static final String PAGE = "exile_spell_page", AUTHOR = "exile_scribe", GILT = "exile_gilding";
    private static final int COST = 250;
    private ArcanePages() {}

    static boolean charge(ServerPlayer p, BlockPos pos, ItemStack held) {
        var level = p.serverLevel();
        var state = level.getBlockState(pos);
        if (!(state.is(ArcanaPerks.MACHINES) || state.is(ResonanceCoil.BLOCK.get()))
                || tag(held).getBoolean(CHARGED_INK_KEY) || !allowed(p, pos)) return false;
        var store = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        int cost = ExileSkills.has(p, INK_CHARGING) ? COST * 4 / 5 : COST;
        if (store == null || store.extractEnergy(cost, true) < cost || store.extractEnergy(cost, false) < cost) return false;
        ItemStack ink = held.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, ink, t -> t.putBoolean(CHARGED_INK_KEY, true));
        held.consume(1, p);
        give(p, ink);
        return true;
    }

    static boolean write(ServerPlayer p, ItemStack paper) {
        ItemStack card = p.getOffhandItem();
        if (!paper.is(Items.PAPER) || !Tomes.takes(card) || ShopPrice.marked(card) || tag(card).contains(PAGE)
                || !paper.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).isEmpty()) return false;
        ItemStack ink = ink(p, false);
        // Prefer a paid impression. Only a scribe with Scrolls can bind the original directly.
        if (ink.isEmpty() && !ExileSkills.has(p, SCROLLS)) return false;
        ItemStack scroll = inscribe(p, card);
        (ink.isEmpty() ? card : ink).consume(1, p);
        paper.consume(1, p);
        give(p, scroll);
        return true;
    }

    /** A Copyist can substitute ordinary ink. Never spend charged stock on a copy when plain ink suffices. */
    private static ItemStack ink(ServerPlayer p, boolean allowPlain) {
        ItemStack charged = ItemStack.EMPTY;
        for (ItemStack candidate : p.getInventory().items) {
            if (!isInk(candidate) || ShopPrice.marked(candidate)) continue;
            if (tag(candidate).getBoolean(CHARGED_INK_KEY)) {
                if (charged.isEmpty()) charged = candidate;
            } else if (allowPlain) return candidate;
        }
        return charged;
    }

    private static ItemStack inscribe(ServerPlayer p, ItemStack card) {
        ItemStack scroll = makeScroll();
        CustomData.update(DataComponents.CUSTOM_DATA, scroll, t -> {
            t.put(PAGE, card.copyWithCount(1).save(p.registryAccess()));
            t.putUUID(AUTHOR, Characters.id(p));
        });
        return scroll;
    }

    /** Copy the writing alone. A scroll is a paid impression of a spell, never a clone of the source stack. */
    static boolean copy(ServerPlayer p, ItemStack base, ItemStack blank) {
        if ((!blank.is(Items.PAPER) && !blank.is(Items.BOOK)) || blank.has(DataComponents.CUSTOM_DATA)
                || ShopPrice.marked(base) || ShopPrice.marked(blank)) return false;
        ItemStack out;
        boolean copyist = ExileSkills.has(p, COPYIST);
        if (base.is(Items.WRITTEN_BOOK)) {
            if (!copyist && !blank.is(Items.BOOK)) return false;
            var book = base.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (book == null) return false;
            out = new ItemStack(Items.WRITTEN_BOOK);
            out.set(DataComponents.WRITTEN_BOOK_CONTENT, book);
        } else if (isScroll(base)) {
            ItemStack card = payload(p, base);
            if (!Tomes.takes(card) || ShopPrice.marked(card) || tag(card).contains(PAGE)) return false;
            ItemStack ink = ink(p, copyist);
            if (ink.isEmpty()) return false;
            out = inscribe(p, card);
            ink.consume(1, p);
        } else return false;
        blank.consume(1, p);
        give(p, out);
        return true;
    }

    private static final String CHARGE = "hand_charge";

    static boolean canTune(PerkAction c) {
        if (!c.h.isEmpty() || !c.edit()) return false;
        if (c.data.getInt(CHARGE) <= 0) return c.s.is(ResonanceCoil.BLOCK.get());
        var store = c.l.getCapability(Capabilities.EnergyStorage.BLOCK, c.b, c.face);
        return store != null && store.canReceive();
    }

    /** The coil is output-only. Retain the fraction an input cannot accept. */
    static boolean tune(PerkAction c) {
        var store = c.l.getCapability(Capabilities.EnergyStorage.BLOCK, c.b, c.face);
        if (store == null) return false;
        int held = c.data.getInt(CHARGE);
        int moved = held <= 0 ? store.extractEnergy(COST, false) : store.receiveEnergy(held, false);
        if (moved <= 0) return false;
        int left = held <= 0 ? moved : held - moved;
        c.data.putInt(CHARGE, left);
        ExileXp.awardFirst(c.p, Skill.ARCANA, 3.0, "hand_tune:" + c.b.asLong());
        return c.say((held <= 0 ? "Drew " : "Delivered ") + PhysicalUnits.stored(moved) + " · " + PhysicalUnits.stored(left) + " in hand");
    }

    static boolean erase(ServerPlayer p, ItemStack scroll) {
        var data = tag(scroll);
        if (!isScroll(scroll) || !data.contains(PAGE) || !data.hasUUID(AUTHOR)
                || !Characters.id(p).equals(data.getUUID(AUTHOR))) return false;
        scroll.shrink(1);
        give(p, new ItemStack(Items.PAPER));
        return true;
    }

    static ItemStack payload(ServerPlayer p, ItemStack scroll) {
        return ItemStack.parseOptional(p.registryAccess(), tag(scroll).getCompound(PAGE));
    }

    static boolean read(ServerPlayer p, ItemStack scroll) {
        var card = payload(p, scroll);
        if (card.isEmpty() || !DeckRuntime.page(p, card)) return false;
        scroll.consume(1, p);
        return true;
    }

    static boolean gild(ServerPlayer p, BlockPos pos, ItemStack gold) {
        ServerLevel l = p.serverLevel();
        var light = pos.above();
        if (!(l.getBlockEntity(pos) instanceof LecternBlockEntity desk) || !desk.hasBook()
                || !allowed(p, pos) || !l.isEmptyBlock(light) || !FieldSites.mark(p, light, "gilded")) return false;
        var sites = FieldMarks.get(l);
        if (!l.setBlockAndUpdate(light, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13))) {
            sites.sites.remove(light.asLong());
            return false;
        }
        var id = java.util.UUID.randomUUID();
        CustomData.update(DataComponents.CUSTOM_DATA, desk.getBook(), t -> t.putUUID(GILT, id));
        desk.setChanged();
        sites.sites.get(light.asLong()).putUUID(GILT, id);
        gold.consume(1, p);
        return true;
    }

    static boolean lit(ServerLevel level, BlockPos light, CompoundTag site) {
        var state = level.getBlockState(light);
        if (!state.is(Blocks.LIGHT) || state.getValue(LightBlock.LEVEL) != 13) return false;
        if (ArcanaCraftPerks.illuminated(level, light.below())
                && level.getBlockEntity(light.below()) instanceof LecternBlockEntity desk
                && site.getUUID(GILT).equals(tag(desk.getBook()).getUUID(GILT))) return true;
        level.setBlockAndUpdate(light, state.getFluidState().createLegacyBlock());
        return false;
    }

    static boolean gilded(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LecternBlockEntity desk
                && desk.hasBook() && tag(desk.getBook()).hasUUID(GILT);
    }
}
