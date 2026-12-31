package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.workshop.Workshops;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GroundingGameTest {
    private GroundingGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aPulseNeedsARealInputAndDoesNotSpendRubberSoles(GameTestHelper h) {
        var p = MockPlayers.join(h,"jumper");
        var l = h.getLevel();
        var at = h.absolutePos(new BlockPos(3,1,3));
        var marks = FieldMarks.get(l);
        try {
            MockPlayers.trained(p,at.west(2),Skill.named("grounding"),99,AffinityPerks.JUMP_START,AffinityPerks.RUBBER_SOLES);
            l.setBlockAndUpdate(at,Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
            var fe = l.getCapability(Capabilities.EnergyStorage.BLOCK,at,Direction.WEST);
            h.assertTrue(JumpStart.emptyInput(fe) && fe.getEnergyStored() == 0,"simulating a connection cannot charge the cell");
            p.lookAt(Anchor.EYES,at.getCenter());
            h.assertTrue(!JumpStart.ready(new PerkAction(p)),"no shock yet");
            p.hurt(p.damageSources().lightningBolt(),2);
            var c = new PerkAction(p);
            h.assertTrue(c.b.equals(at) && JumpStart.connect(c),"spend a landed shock at the targeted input");
            h.assertTrue(!JumpStart.ready(c) && AffinityPerks.shockedLately(p),"one machine, independent Slowness protection");
            var site = marks.sites.get(at.asLong());
            h.assertTrue(JumpStart.pulse(l,at,l.getBlockState(at),site) && fe.getEnergyStored() == 0,"no extra pulse at connection");
            site.putLong("end",c.now + JumpStart.DURATION - 10);
            h.assertTrue(JumpStart.pulse(l,at,l.getBlockState(at),site) && fe.getEnergyStored() > 0
                    && fe.getEnergyStored() <= JumpStart.PULSE && !JumpStart.emptyInput(fe),"one bounded pulse and no restart");
            site.putLong("end",c.now - 1);
            int before = fe.getEnergyStored();
            h.assertTrue(!JumpStart.pulse(l,at,l.getBlockState(at),site) && before == fe.getEnergyStored(),"no pulse past the minute");
        } finally {
            marks.sites.remove(at.asLong());
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aDialReadsTheLocalLevelWithoutSupplyingPower(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 1, 3));
        level.setBlockAndUpdate(pos, Blocks.COMPOSTER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ComposterBlock.LEVEL, 3));
        var state = level.getBlockState(pos);
        h.assertTrue("Dial 3 / 15".equals(JumpStart.dial(level, pos, state)), "read the actual level");
        h.assertTrue(state.getSignal(level, pos, Direction.EAST) == 0, "a reading is not a live wire");
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        h.assertTrue(JumpStart.dial(level, pos, level.getBlockState(pos)) == null, "no invented reading");
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void aSealedLidDoesNotRollAndAnArcNeedsSight(GameTestHelper h) {
        var p = MockPlayers.join(h,"listener");
        try {
            var l = h.getLevel();
            var at = h.absolutePos(new BlockPos(1,1,3));
            p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5);
            var pos = at.north();
            l.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) l.getBlockEntity(pos);
            h.assertTrue(FieldObjects.lid(chest) == FieldObjects.Lid.HOLLOW,"empty lid");
            chest.setItem(0,new ItemStack(Items.BONE));
            h.assertTrue(FieldObjects.lid(chest) == FieldObjects.Lid.LOADED,"a real stack");
            chest.clearContent();
            chest.setLootTable(BuiltInLootTables.EMPTY);
            h.assertTrue(JumpStart.dial(l, pos, l.getBlockState(pos)) == null, "never probe a loot container");
            h.assertTrue(FieldObjects.lid(chest) == FieldObjects.Lid.SEALED && chest.getLootTable() != null,"do not roll treasure");
            var enemy = h.spawn(EntityType.ZOMBIE,new BlockPos(5,1,3));
            h.assertTrue(HazardPerks.nearestFoe(p,6) == enemy,"a visible target in reach");
            for (int y=0;y<=2;y++) l.setBlockAndUpdate(at.east(2).above(y),Blocks.STONE.defaultBlockState());
            h.assertTrue(HazardPerks.nearestFoe(p,6) == null,"a wall blocks the arc");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
