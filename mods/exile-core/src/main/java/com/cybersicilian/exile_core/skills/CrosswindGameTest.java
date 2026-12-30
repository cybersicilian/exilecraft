package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrosswindGameTest {
    private CrosswindGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void onlyRisingColumnsAndAnActiveRollCount(GameTestHelper h) {
        var p = MockPlayers.join(h,"roll_glider");
        var data = p.getData(Characters.DATA);
        var previous = data.serializeNBT(p.registryAccess());
        try {
            var here = h.absolutePos(new BlockPos(3,2,3));
            MockPlayers.trained(p,here,Skill.named("gliding"),99,GlidePerks.BARREL_ROLL);
            var columns = FieldMovement.currents(here,b -> b.equals(here.east(1)) ? 2 : b.equals(here.west(3)) ? 10 : 0);
            h.assertTrue(columns.size() == 2 && columns.getFirst().at().equals(here.east())
                    && columns.getFirst().height() == 2 && columns.getLast().height() == 8,"nearest real columns with bounded display");
            h.assertTrue(FieldMovement.currents(here,b -> 0).isEmpty(),"still air offers no columns");
            p.startFallFlying();
            PerkAction.start(p,"rolling",GlidePerks.ROLL);
            PerkAction.start(p,"barrel_roll",GlidePerks.ROLL_EVERY);
            h.assertTrue(GlidePerks.rolling(p),"dodge in the air");
            var next = previous.copy();
            next.putUUID("id",UUID.randomUUID());
            data.deserializeNBT(p.registryAccess(),next);
            h.assertTrue(!GlidePerks.rolling(p) && !PerkAction.active(p,"barrel_roll"),"a second character inherits neither timer");
            data.deserializeNBT(p.registryAccess(),previous);
            p.stopFallFlying();
            h.assertTrue(!GlidePerks.rolling(p) && PerkAction.active(p,"barrel_roll"),"no grounded dodge, same recovery");
        } finally {
            data.deserializeNBT(p.registryAccess(),previous);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
