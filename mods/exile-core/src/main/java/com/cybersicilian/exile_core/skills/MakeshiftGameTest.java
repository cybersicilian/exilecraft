package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.house.Buildings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MakeshiftGameTest {
    private MakeshiftGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aClubShovesAndAFullBowlCannotBlock(GameTestHelper h) {
        var leg = Makeshift.club();
        var mods = leg.get(DataComponents.ATTRIBUTE_MODIFIERS);
        h.assertTrue(mods != null && mods.modifiers().stream().anyMatch(m -> m.attribute().equals(Attributes.ATTACK_KNOCKBACK)
                && m.slot()==EquipmentSlotGroup.MAINHAND && m.modifier().amount()>0),"real main-hand knockback");
        h.assertTrue(leg.isDamageableItem() && !Makeshift.chair(leg),"wear and no recrafting");
        var bowl = new ItemStack(Items.BOWL);
        h.assertTrue(Makeshift.lid(bowl) && OddJobsWaveEightPerks.isPanOrPot(bowl),"ordinary bowl");
        bowl.set(DataComponents.FOOD,new ItemStack(Items.BREAD).get(DataComponents.FOOD));
        h.assertTrue(!Makeshift.lid(bowl) && !OddJobsWaveEightPerks.isPanOrPot(bowl),"no meal as guard");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aWitnessMustSeeBothFightersInTheRoom(GameTestHelper h) {
        var p = MockPlayers.join(h,"room_fighter");
        MockPlayers.check(h,List.of(p),() -> {
            p.moveTo(h.absolutePos(new BlockPos(2,2,2)).getBottomCenter());
            var patron = h.spawn(EntityType.VILLAGER,new BlockPos(1,2,2));
            var foe = h.spawn(EntityType.ZOMBIE,new BlockPos(3,2,2));
            var room = new Buildings.Venue(1,pos -> true);
            var outside = new Buildings.Venue(1,pos -> !pos.equals(patron.blockPosition()));
            if (Makeshift.witness(p,foe,patron,outside)) return "patron outside the tavern";
            if (!Makeshift.witness(p,foe,patron,room)) return "the adult patron saw both fighters";
            patron.setAge(-100);
            if (Makeshift.witness(p,foe,patron,room)) return "child as a cheering witness";
            if (Makeshift.brawl(p,foe)) return "an empty test room is not a tavern";
            return null;
        });
    }
}
