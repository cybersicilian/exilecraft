package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #1176: a worn flask answers the need it was brewed for and drinks a charge in place, as the quick-drink does. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WornFlaskGameTest {
    private WornFlaskGameTest() {}

    private static AlchemyComponents.Brew flask(String effect) {
        return new AlchemyComponents.Brew("flask", "water", List.of(new AlchemyComponents.BrewEffect(effect, 1, 1f)),
                false, false, List.of(), 3, 3, 0L);
    }

    @GameTest(template = "empty")
    public static void wornFlaskDrinksForItsNeed(GameTestHelper h) {
        AlchemyComponents.Brew life = flask("life_flask_1");
        AlchemyComponents.Brew mana = flask("mana_flask_1");
        WornFlask.Need hurt = new WornFlask.Need(true, false);
        WornFlask.Need drained = new WornFlask.Need(false, true);
        h.assertTrue(WornFlask.answers(life, hurt), "a life flask answers low health");
        h.assertFalse(WornFlask.answers(life, drained), "a life flask leaves an empty mana bar alone");
        h.assertTrue(WornFlask.answers(mana, drained), "a mana flask answers an empty bar");
        h.assertFalse(WornFlask.answers(mana, hurt), "a mana flask leaves low health alone");
        h.assertFalse(WornFlask.answers(life, WornFlask.Need.NONE), "nothing needed, nothing drunk");

        ItemStack worn = new ItemStack(AlchemyRegistry.FLASK.get());
        worn.set(AlchemyRegistry.BREW.get(), life);
        h.assertTrue(AccessoryPool.fits(worn), "a flask goes in the accessory pool");
        h.assertTrue(QuickDrink.drinkable(worn), "a full flask can be drunk");

        ServerPlayer p = SpellcraftTestKit.caster(h, "worn-flask");
        h.assertFalse(WornFlask.lowPart(p), "a whole body needs no flask");
        QuickDrink.quaff(p, worn);
        h.assertTrue(BrewItem.brew(worn).charges() == 2, "the worn flask spends one charge: " + BrewItem.brew(worn).charges());
        h.assertTrue(p.getCooldowns().isOnCooldown(AlchemyRegistry.FLASK.get()), "and every flask waits its drink time");
        h.succeed();
    }
}
