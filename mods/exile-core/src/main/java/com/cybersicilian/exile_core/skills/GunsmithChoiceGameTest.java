package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.skills.GunsmithingPerks.*;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GunsmithChoiceGameTest {
    private GunsmithChoiceGameTest() {}

    @GameTest(template = "empty")
    public static void anyoneCanFullyWindTheFeed(GameTestHelper test) {
        int manual = 0;
        for (int n = 1; n <= 3; n++) {
            manual = turns(manual, false);
            test.assertValueEqual(n, manual, "One careful turn");
        }
        test.assertValueEqual(manual, turns(0, true), "Practice fills the same spring in one turn");
        test.assertValueEqual(3, turns(manual, false), "Spring capacity");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void firingStateSurvivesAHandSwap(GameTestHelper test) {
        var built = new ItemStack(Items.CROSSBOW);
        CustomData.update(DataComponents.CUSTOM_DATA,built,t -> {
            t.putBoolean(AlongsidePerks.SAFETY,true);
            t.putString(LOAD_KEY,"heavy");
            t.putString(METAL_KEY,"silver");
            t.putString(RESONANT_KEY,"ender");
            t.put(COATED_KEY,new CompoundTag());
        });
        var first = new CompoundTag();
        GunsmithShots.transfer(built,first);
        built.remove(DataComponents.CUSTOM_DATA);
        test.assertTrue(first.getBoolean(AlongsidePerks.SAFETY),"A hand swap cannot clear the catch");
        test.assertValueEqual("heavy",first.getString(LOAD_KEY),"Firing load");
        test.assertValueEqual("silver",first.getString(METAL_KEY),"Metal tip");
        test.assertTrue(first.contains(COATED_KEY) && first.contains(RESONANT_KEY),"Paid effects");
        var spare = new CompoundTag();
        GunsmithShots.transfer(built,spare);
        test.assertFalse(spare.getBoolean(AlongsidePerks.SAFETY),"Unfitted round stays unfitted");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void oneDoseAndDifferentPatterns(GameTestHelper test) {
        var gun = new ItemStack(Items.CROSSBOW);
        CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> {
            t.putBoolean(AlongsidePerks.SAFETY,true);
            t.put(COATED_KEY,new CompoundTag());
            t.putString(RESONANT_KEY,"nature");
            t.putString(METAL_KEY,"gold");
        });
        GunsmithShots.transfer(gun,new CompoundTag());
        var second = new CompoundTag();
        GunsmithShots.transfer(gun,second);
        test.assertTrue(second.getBoolean(AlongsidePerks.SAFETY),"Fittings stay");
        test.assertFalse(second.contains(COATED_KEY) || second.contains(RESONANT_KEY) || second.contains(METAL_KEY),
                "One projectile gets the treatments");
        var axis = new Vec3(0,0,1);
        var offset = new Vec3(.1,0,1);
        var tight = GunsmithShots.pattern(offset,axis,.4,1);
        var wide = GunsmithShots.pattern(offset,axis,1.8,1);
        test.assertTrue(tight.x<offset.x && wide.x>offset.x && Math.abs(wide.length()-offset.length())<1e-6,
                "Pattern changes direction only");
        test.succeed();
    }
}
