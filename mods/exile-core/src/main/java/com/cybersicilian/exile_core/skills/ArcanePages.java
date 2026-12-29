package com.cybersicilian.exile_core.skills;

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
        if (store == null || store.extractEnergy(COST, true) < COST || store.extractEnergy(COST, false) < COST) return false;
        ItemStack ink = held.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, ink, t -> t.putBoolean(CHARGED_INK_KEY, true));
        held.consume(1, p);
        give(p, ink);
        return true;
    }

    static boolean write(ServerPlayer p, ItemStack paper) {
        ItemStack card = p.getOffhandItem();
        if (!paper.is(Items.PAPER) || !Tomes.takes(card) || tag(card).contains(PAGE)
                || !paper.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).isEmpty()) return false;
        ItemStack ink = ItemStack.EMPTY;
        for (ItemStack candidate : p.getInventory().items) {
            if (isInk(candidate) && tag(candidate).getBoolean(CHARGED_INK_KEY)) {
                ink = candidate;
                break;
            }
        }
        // A charged impression preserves the original. With no ink the writer binds the card itself.
        if (ink.isEmpty() && !ExileSkills.has(p, SCROLLS)) return false;
        ItemStack scroll = makeScroll();
        CustomData.update(DataComponents.CUSTOM_DATA, scroll, t -> {
            t.put(PAGE, card.copyWithCount(1).save(p.registryAccess()));
            t.putUUID(AUTHOR, Characters.id(p));
        });
        (ink.isEmpty() ? card : ink).consume(1, p);
        paper.consume(1, p);
        give(p, scroll);
        return true;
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
