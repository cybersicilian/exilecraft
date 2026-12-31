package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EmbraceGameTest {
    private EmbraceGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void theRunningGuestGetsTheHug(GameTestHelper h) {
        var p = MockPlayers.join(h,"hug_owner");
        var q = MockPlayers.join(h,"hug_runner");
        var r = MockPlayers.join(h,"hug_waiting");
        MockPlayers.check(h,List.of(p,q,r),() -> {
            var at = h.absolutePos(new BlockPos(2,2,2));
            p.moveTo(at.getBottomCenter());
            q.moveTo(at.east().getBottomCenter().add(0.5,0,0));
            r.moveTo(at.west().getBottomCenter());
            ExileSkills.progress(p).restorePerk("hugging.pep_talk");
            ExileSkills.progress(p).restorePerk("hugging.open_arms");
            ExileSkills.progress(p).restorePerk("hugging.group_hug");
            q.setSprinting(true);
            if (FieldSociety.hug(p,true)) return "accepted a stranger";
            CompanyGameTest.party(p,q);
            try {
                if (FieldSociety.hug(p,false)) return "group of one";
                CompanyGameTest.party(p,r);
                if (!Stamina.spend(q,10) || !Stamina.spend(r,10)) return "stamina precondition";
                float waiting = Stamina.get(r);
                if (!FieldSociety.partners(p,true).equals(List.of(q))) return "stationary bystander selected";
                if (!FieldSociety.hug(p,true) || Stamina.get(q)<Stamina.max(q) || Stamina.get(r)!=waiting)
                    return "refill must go to the runner";
                if (FieldSociety.hug(p,false)) return "replayed via group";
                PerkAction.state(p).remove("hug");
                if (!FieldSociety.hug(p,false) || Stamina.get(r)<Stamina.max(r)) return "group missed a party member";
                return null;
            } finally {
                CompanyGameTest.part(p,q);
                CompanyGameTest.part(p,r);
            }
        });
    }
}
