package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantConfig;
import com.cybersicilian.exile.rules.implant.ImplantLoadout.Fit;
import com.cybersicilian.exile.rules.implant.ImplantSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ImplantGameTest {
    private static final Holder<Attribute> GRIP = Attributes.ATTACK_DAMAGE;

    private ImplantGameTest() {}

    private static double grip(ServerPlayer p) {
        AttributeInstance inst = p.getAttribute(GRIP);
        double sum = 0;
        for (BodyPart part : BodyPart.values()) {
            for (int slot = 0; slot < 4; slot++) {
                var m = inst.getModifier(Implants.modifierId(part, slot, 0));
                if (m != null) sum += m.amount();
            }
        }
        return sum;
    }

    @GameTest(template = "empty")
    public static void servoInstallsFramesAndRemoves(GameTestHelper helper) {
        // A fake player, not makeMockServerPlayerInLevel(): its login runs First Aid's handler, which cannot send to a mock connection.
        ServerPlayer p = FakePlayerFactory.getMinecraft(helper.getLevel());
        ImplantSpec servo = ImplantTable.INSTANCE.spec("exile_core:servo");
        if (servo == null) {
            helper.fail("exile_core:servo has no implant definition");
            return;
        }
        if (Implants.install(p, BodyPart.HEAD, servo) != Fit.WRONG_PART) {
            helper.fail("A servo went into the head");
            return;
        }
        if (Implants.install(p, BodyPart.RIGHT_ARM, servo) != Fit.OK
                || p.getAttribute(GRIP).getModifier(Implants.modifierId(BodyPart.RIGHT_ARM, 0, 0)) == null) {
            helper.fail("The servo's modifier is not on the player after install");
            return;
        }
        double one = grip(p);
        if (Implants.install(p, BodyPart.RIGHT_ARM, servo) != Fit.FULL) {
            helper.fail("A second servo fitted without the frame");
            return;
        }
        if (!Implants.fitFrame(p) || Implants.fitFrame(p)) {
            helper.fail("The frame should fit once and only once");
            return;
        }
        if (Implants.install(p, BodyPart.RIGHT_ARM, servo) != Fit.OK || Math.abs(grip(p) - 2 * one) > 1e-9) {
            helper.fail("The second servo did not fit and stack after the frame");
            return;
        }
        // A hurt arm weakens its implants down to the floor; a null body (no First Aid) means full strength.
        BodyHealth body = BodyHealth.full(0, ExileBody.cfg());
        body.damage(BodyPart.RIGHT_ARM, 1000);
        Implants.apply(p, body);
        if (Math.abs(grip(p) - 2 * one * ImplantConfig.DEFAULTS.strengthFloor()) > 1e-9) {
            helper.fail("A broken arm did not drop its implants to the floor: " + grip(p));
            return;
        }
        Implants.apply(p, null);
        if (Math.abs(grip(p) - 2 * one) > 1e-9) {
            helper.fail("Healing the arm did not restore the implants");
            return;
        }
        ItemStack back = Implants.remove(p, BodyPart.RIGHT_ARM, 0);
        if (back.isEmpty() || Math.abs(grip(p) - one) > 1e-9) {
            helper.fail("Removing a servo did not drop its modifier");
            return;
        }
        Implants.remove(p, BodyPart.RIGHT_ARM, 0);
        if (grip(p) != 0 || !Implants.data(p).loadout().isEmpty()) {
            helper.fail("Modifiers remain after both servos were removed");
            return;
        }
        helper.succeed();
    }
}
