package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectCut;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarvest;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectInteract;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectPickup;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A logic card, a real Touch parchment and the visible change caused by the selected spell. */
public final class ArsConditionChecks {
    private ArsConditionChecks() {}

    private static final BlockPos TARGET = new BlockPos(1, 3, 3);

    private static ServerPlayer aimed(GameTestHelper h, String name, double height) {
        var player = caster(h, name);
        double y = h.absolutePos(TARGET).getY() + height - player.getEyeHeight();
        player.moveTo(player.getX(), y, player.getZ(), 0, 0);
        player.setYHeadRot(0);
        ExileXp.of(player).progress().addXp(Skill.CHANNELING, XpCurve.xpForLevel(13));
        Spellcraft.body().addMana(player, Spellcraft.body().maxMana(player));
        return player;
    }

    private static ItemStack wand(Check check, boolean invert, AbstractEffect effect, boolean collect) {
        var condition = new LogicCard(LogicCard.Kind.WHEN, check, invert, 1);
        var spell = collect ? new Spell(MethodTouch.INSTANCE, effect, EffectPickup.INSTANCE)
                : new Spell(MethodTouch.INSTANCE, effect);
        var wand = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(wand, List.of(DeckItems.logicCard(condition), ArsDeckChecks.parchment(spell)));
        return wand;
    }

    private static int play(ServerPlayer p, ItemStack wand) {
        return DeckRuntime.play(p, wand, DeckRuntime.TEST_WAND).fired();
    }

    public static void harvestingLeavesTheNextShootAlone(GameTestHelper h) {
        var p = aimed(h, "logic-farm", 0.10);
        h.setBlock(TARGET.below(), Blocks.FARMLAND);
        h.setBlock(TARGET, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        var wand = wand(Check.RIPE_CROP, false, EffectHarvest.INSTANCE, true);
        var source = new ArsCards();
        expectTrue(!source.usesSpread(DeckRuntime.cards(wand).get(1)), "Touch stays on the crop");
        expectTrue(source.usesSpread(ArsDeckChecks.parchment(new Spell(MethodProjectile.INSTANCE, EffectHarvest.INSTANCE))),
                "projectiles still use the shaft");
        expect(1, play(p, wand), "one ripe harvest");
        var after = h.getLevel().getBlockState(h.absolutePos(TARGET));
        expectTrue(after.is(Blocks.WHEAT) && after.getValue(CropBlock.AGE) == 1, "replanted wheat");
        expect(1, p.getInventory().countItem(Items.WHEAT), "picked up the wheat");
        float remaining = Spellcraft.body().mana(p);
        expect(0, play(p, wand), "skip the young plant");
        expect(remaining, Spellcraft.body().mana(p), "no second payment");
        h.succeed();
    }

    public static void aSwitchThatIsAlreadyOnStaysOn(GameTestHelper h) {
        var p = aimed(h, "logic-relay", 0.20);
        h.setBlock(TARGET.below(), Blocks.STONE);
        h.setBlock(TARGET, Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        var wand = wand(Check.POWERED, true, EffectInteract.INSTANCE, false);
        expect(1, play(p, wand), "switch on");
        float remaining = Spellcraft.body().mana(p);
        expect(0, play(p, wand), "skip the lever now");
        expect(remaining, Spellcraft.body().mana(p), "no second payment");
        expectTrue(h.getLevel().getBlockState(h.absolutePos(TARGET)).getValue(BlockStateProperties.POWERED), "still on");
        h.succeed();
    }

    public static void guardedTouchRespectsTheNearerBlock(GameTestHelper h) {
        var p = aimed(h, "logic-sheep", 0.62);
        var sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 1, 3, 4);
        h.setBlock(TARGET, Blocks.OAK_LOG);
        var shears = wand(Check.ANIMAL, false, EffectCut.INSTANCE, false);
        expect(0, play(p, shears), "the log hides the sheep");
        expect(1, play(p, wand(Check.LOG, false, EffectBreak.INSTANCE, true)), "break the log");
        expect(1, p.getInventory().countItem(Items.OAK_LOG), "the aimed block was the spell target");
        expectTrue(!sheep.isSheared(), "still woolly");
        expect(1, play(p, shears), "a clear line to the sheep");
        expectTrue(sheep.isSheared(), "the sheep was sheared");
        h.succeed();
    }
}
