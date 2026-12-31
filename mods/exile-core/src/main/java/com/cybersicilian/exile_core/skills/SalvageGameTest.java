package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SalvageGameTest {
    private SalvageGameTest() {}

    @GameTest(template="room7",batch="perk_verbs")
    public static void aBraceBuysOneUse(GameTestHelper h) {
        var p=MockPlayers.join(h,"repairer");
        try {
            var tool=new ItemStack(Items.IRON_PICKAXE);
            h.assertFalse(OddmentPerks.canRig(tool) || SalvageWork.nailed(new ItemStack(Items.OAK_PLANKS)),
                    "fresh goods have no salvage");
            BrokenGear.breakItem(tool);
            h.assertTrue(OddmentPerks.rig(p,tool) && !BrokenGear.isBroken(tool),"a broken pick works");
            h.assertFalse(OddmentPerks.spend(tool,0),"no cost for a preview");
            var saved=tool.copy();
            h.assertTrue(OddmentPerks.spend(saved,1) && BrokenGear.isBroken(saved)
                    && !OddmentPerks.canRig(saved),"one wear after transfer");
            h.assertTrue(BrokenGear.repair(saved,new ItemStack(Items.IRON_INGOT),90),"proper repair");
            BrokenGear.breakItem(saved);
            h.assertTrue(OddmentPerks.canRig(saved),"a new break permits a new brace");
        } finally { MockPlayers.leave(p); }
        h.succeed();
    }

    private static ItemStack find(ServerPlayer p,String key,String except) {
        for (var stack:p.getInventory().items)
            if (!stack.isEmpty() && PerkAction.marked(stack,key)
                    && !PerkAction.read(stack,"salvagePair").equals(except)) return stack;
        throw new AssertionError("Missing recovered "+key);
    }

    @GameTest(template="room7",batch="perk_verbs")
    public static void matchingAssembliesOnly(GameTestHelper h) {
        var machine=FieldLab.item("createaddition:electric_motor","oritech:powered_furnace_block");
        if (machine.isEmpty()) { h.succeed(); return; }
        var p=MockPlayers.join(h,"collector");
        var other=MockPlayers.join(h,"neighbour");
        try {
            MockPlayers.trained(p,h.absolutePos(new BlockPos(2,1,2)),Skill.named("salvage"),99,
                    "salvage.rebuilt","salvage.sort_the_scrap","salvage.parts_catalogue");
            var stack=machine.copyWithCount(2);
            var signed=machine.copy();
            PerkAction.mark(signed,"cargo","reserved");
            h.assertFalse(SalvageWork.dismantle(p,signed) || signed.isEmpty(),"non-default machine stays intact");
            h.assertTrue(SalvageWork.dismantle(p,stack) && stack.getCount()==1,"one machine spent");
            var frame=find(p,"salvageHost","");
            var first=PerkAction.read(frame,"salvagePair");
            var wire=p.getInventory().items.stream().filter(s -> s!=frame && first.equals(PerkAction.read(s,"salvagePair")))
                    .findFirst().orElseThrow();
            h.assertTrue(SalvageWork.dismantle(p,stack) && stack.isEmpty(),"second machine spent");
            var next=find(p,"salvageHost",first);
            h.assertTrue(SalvageWork.match(other,frame,wire).isEmpty()
                    && SalvageWork.match(p,next,wire).isEmpty(),"no borrowing parts or characters");
            h.assertTrue(ItemStack.matches(SalvageWork.match(p,frame.copy(),wire.copy()),machine),
                    "matching parts reproduce the item");
            h.assertTrue(PartsBook.notes(p).size()==2 && PartsBook.notes(other).isEmpty(),
                    "the two kinds appear once and only in the right book");
        } finally { MockPlayers.leave(other); MockPlayers.leave(p); }
        h.succeed();
    }
}
