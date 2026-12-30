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

    @GameTest(template = "empty")
    public static void chargeStopsAtTheCoreAndTheCell(GameTestHelper h) {
        h.assertTrue(CyberneticsPerks.transferable(20000,249990.25,250000)==9, "no fractional overfill");
        h.assertTrue(CyberneticsPerks.transferable(125,4000,250000)==125, "the actual cell limits the transfer");
        h.assertTrue(CyberneticsPerks.transferable(100,0,0)==0 && CyberneticsPerks.transferable(100,50,50)==0,
                "a missing or full core takes nothing");
        h.succeed();
    }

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

    /**
     * The fixture: Core ships no implants of its own since #2969, so the test defines a servo on a vanilla item (a
     * piston, so taking it off gives a real stack back) for as long as it runs.
     */
    private static final String SERVO_ITEM = "minecraft:piston";

    @GameTest(template = "empty")
    public static void servoInstallsFramesAndRemoves(GameTestHelper helper) {
        ImplantSpec servo = ImplantTable.parse(SERVO_ITEM, com.google.gson.JsonParser.parseString(
                "{\"kind\": \"servo\", \"modifiers\": [{\"attribute\": \"minecraft:generic.attack_damage\", "
                        + "\"amount\": 0.5, \"only\": [\"arm\"]}]}").getAsJsonObject());
        ImplantTable.INSTANCE.define(SERVO_ITEM, servo);
        try {
            run(helper, servo);
        } finally {
            ImplantTable.INSTANCE.define(SERVO_ITEM, null);
        }
    }

    private static void run(GameTestHelper helper, ImplantSpec servo) {
        // A fake player, not makeMockServerPlayerInLevel(): its login runs First Aid's handler, which cannot send to a mock connection.
        ServerPlayer p = FakePlayerFactory.getMinecraft(helper.getLevel());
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
        if (CelestechImplants.sockets(p, 1) != 1) {
            helper.fail("A CelesTech zone gained a socket without the frame");
            return;
        }
        if (!Implants.fitFrame(p) || Implants.fitFrame(p)) {
            helper.fail("The frame should fit once and only once");
            return;
        }
        // The frame opens one more socket in every CelesTech zone, never past its three (#3389), for the patient
        // CelesTech's install check is run for; with nobody named, CelesTech's own count stands.
        if (CelestechImplants.sockets(p, 1) != 2 || CelestechImplants.sockets(p, 3) != 3) {
            helper.fail("The frame did not open one more CelesTech socket, up to three");
            return;
        }
        CelestechImplants.beginSurgery(p);
        int during = CelestechImplants.sockets(1);
        CelestechImplants.endSurgery();
        if (during != 2 || CelestechImplants.sockets(1) != 1) {
            helper.fail("CelesTech's socket check did not count the patient's frame, or kept it after surgery");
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
        // read while both are in: the list was asked for after the first removal, when one servo is left
        int listed = ImplantCommand.entries(p, BodyPart.RIGHT_ARM, ExileBody.health(p), ImplantSettings.rules()).size();
        if (listed != 2) {
            helper.fail("Entries for RIGHT_ARM should list both installed servos, listed " + listed);
            return;
        }
        ItemStack back = Implants.remove(p, BodyPart.RIGHT_ARM, 0);
        if (back.isEmpty() || Math.abs(grip(p) - one) > 1e-9) {
            helper.fail("Removing a servo did not drop its modifier");
            return;
        }
        if (!CelestechImplants.inPart("CORTEZA", BodyPart.HEAD)
                || !CelestechImplants.inPart("TORSO", BodyPart.TORSO)
                || !CelestechImplants.inPart("BRAZOS", BodyPart.LEFT_ARM)
                || !CelestechImplants.inPart("BRAZOS", BodyPart.RIGHT_ARM)
                || !CelestechImplants.inPart("PIERNAS", BodyPart.LEFT_LEG)
                || !CelestechImplants.inPart("ESQUELETO", BodyPart.TORSO)
                || CelestechImplants.inPart("CORTEZA", BodyPart.TORSO)) {
            helper.fail("CelesTech zone mapping to Core body parts broke");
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
