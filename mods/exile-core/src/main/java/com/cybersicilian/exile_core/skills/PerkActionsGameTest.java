package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the same menu and server-side revalidation used by Alt + Use. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PerkActionsGameTest {
    private PerkActionsGameTest() {}
    private static ServerPlayer player(GameTestHelper h,String name,int x,String... perks) {
        ServerPlayer p=MockPlayers.trained(MockPlayers.join(h,name),h.absolutePos(new BlockPos(x,1,1)),
                Skill.byId("agility").orElseThrow(),99,perks);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WHITE_DYE,2));
        return p;
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void chalkIsSpentOnce(GameTestHelper h) {
        String chalk="agility.chalk_up";
        var plain=player(h,"no_chalk",1);
        var trained=player(h,"has_chalk",3,chalk);
        var changed=player(h,"swap_chalk",5,chalk);
        MockPlayers.check(h,List.of(plain,trained,changed),()->{
            for(var p:List.of(plain,trained,changed)) PerkAction.use(p,"");
            if(PerkAction.offers.containsKey(plain) && PerkAction.offers.get(plain).ids().contains(chalk))
                return "Untrained player offered the action";
            changed.getMainHandItem().shrink(1);
            for(var p:List.of(plain,trained,changed)) PerkAction.use(p,chalk);
            if(PerkAction.active(plain,"grip") || plain.getMainHandItem().getCount()!=2) return "Unauthorised use";
            if(PerkAction.active(changed,"grip") || changed.getMainHandItem().getCount()!=1) return "Stale hand accepted";
            if(!PerkAction.active(trained,"grip") || trained.getMainHandItem().getCount()!=1) return "Chalk cost or effect";
            PerkAction.state(trained).remove("action");
            PerkAction.use(trained,chalk);
            return trained.getMainHandItem().getCount()!=1?"Replayed selection":null;
        });
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void everyActionHasAGuide(GameTestHelper h) {
        if(PerkAction.actions.isEmpty()) { h.fail("Empty action registry"); return; }
        for(var entry:PerkAction.actions.entrySet()) {
            var guide=PerkGuide.of(entry.getKey());
            if(!guide.live() || !guide.how().equals("Alt + Use · "+entry.getValue().how())
                    || !guide.needs().equals(entry.getValue().needs())) {
                h.fail("Guide differs from offered action for "+entry.getKey());
                return;
            }
        }
        h.succeed();
    }
}
