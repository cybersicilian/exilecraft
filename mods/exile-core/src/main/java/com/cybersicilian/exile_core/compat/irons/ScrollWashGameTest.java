package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.item.InkItem;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Scroll recycling lives in the pack's one cauldron (#216): plain water washes a scroll back to its rarity's ink.
 * Registered only by {@code IronsResonance.tests}, when Iron's is loaded: no {@code @GameTestHolder}, because NeoForge
 * loads every holder class it finds and this one can't load without Iron's (as Weather2GameTest, #508).
 */
@PrefixGameTestTemplate(false)
public final class ScrollWashGameTest {
    private ScrollWashGameTest() {}

    private static ItemStack scroll(AbstractSpell spell, int level) {
        ItemStack s = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.createScrollContainer(spell, level, s);
        return s;
    }

    /** A random whose doubles are all {@code d}, to pin the recycle roll. */
    private static RandomSource rolling(double d) {
        return new net.minecraft.world.level.levelgen.SingleThreadedRandomSource(0) {
            @Override public double nextDouble() { return d; }
        };
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aScrollWashesToTheInkOfItsRarity(GameTestHelper helper) {
        AbstractSpell fireball = SpellRegistry.FIREBALL_SPELL.get();
        for (int lvl : new int[] {1, fireball.getMaxLevel()}) {
            ItemStack out = ScrollWash.wash(scroll(fireball, lvl), rolling(0));
            InkItem want = InkItem.getInkForRarity(fireball.getRarity(lvl));
            helper.assertTrue(out != null && out.is(want), "level " + lvl + " gives " + want + ", got " + out);
        }
        helper.assertTrue(ScrollWash.wash(scroll(fireball, 1), rolling(0.999)).isEmpty(), "a missed roll runs off");
        helper.assertTrue(ScrollWash.wash(new ItemStack(Items.PAPER), rolling(0)) == null, "paper isn't a scroll");
        helper.assertTrue(ScrollWash.wash(new ItemStack(ItemRegistry.SCROLL.get()), rolling(0)) == null, "a blank scroll isn't washed");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void theCauldronOfPlainWaterTakesTheScroll(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 2, 1), at = helper.absolutePos(rel);
        helper.setBlock(rel, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("exile_scroll_wash".getBytes()), "exile_scroll_wash"));
        p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);   // creative keeps the scroll
        p.getInventory().clearContent();
        AlchemistCauldronBlockEntity be = (AlchemistCauldronBlockEntity) helper.getLevel().getBlockEntity(at);
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        helper.assertTrue(water != null && be.fill(water, p) && be.plainWater(), "the cauldron holds plain water");
        AbstractSpell fireball = SpellRegistry.FIREBALL_SPELL.get();
        p.setItemInHand(InteractionHand.MAIN_HAND, scroll(fireball, 1));
        helper.getLevel().getBlockState(at).useItemOn(p.getMainHandItem(), helper.getLevel(), p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        // The ink comes back into the emptied hand (the first free slot), so look for the scroll, not an empty hand.
        helper.assertTrue(p.getInventory().countItem(ItemRegistry.SCROLL.get()) == 0,
                "the scroll went in (the hand holds " + p.getMainHandItem() + ")");
        helper.assertTrue(be.waterLevels() == AlchemistCauldronBlockEntity.WATER_FULL - 1, "washing takes a third of the water");
        InkItem want = InkItem.getInkForRarity(fireball.getRarity(1));
        int ink = p.getInventory().countItem(want);
        helper.assertTrue(ink <= 1 && p.getInventory().items.stream().allMatch(s -> s.isEmpty() || s.is(want)),
                "it gives back only " + want + " (or nothing on a miss)");
        helper.succeed();
    }
}
