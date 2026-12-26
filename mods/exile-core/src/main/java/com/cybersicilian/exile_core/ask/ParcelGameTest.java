package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ParcelGameTest {
    private ParcelGameTest() {}

    @GameTest(template = "empty")
    public static void twelveUnitsOnePromiseAndOnePayday(GameTestHelper h) {
        UUID me = UUID.randomUUID(), other = UUID.randomUUID(), town = UUID.randomUUID(), payee = UUID.randomUUID();
        Ask ask = new Ask(Ask.Kind.DELIVERY, "market:across", UUID.randomUUID(), UUID.randomUUID(), "grain", 12, 0, 9, 3);
        Errand e = new Errand(ask, town, payee, 17, 2, 4, 0, 0, null, List.of("received"), List.of("lapsed"));
        var terms = new Errands.Parcel("minecraft:wheat", "minecraft:overworld", 101L, 17, 2, e.onDone());
        Errands book = new Errands();
        book.promise(me, e, "first", terms);
        book.promise(me, e, "replacement");
        h.assertTrue(book.incoming(town, 9, "grain"::equals) == 12, "two offers issued the same goods");
        h.assertTrue(book.unpledged(town, payee, 9, 20) == 3, "promised copper still available");
        h.assertTrue(book.unpledged(town, other, 9, 20) == 20, "wrong person billed");
        h.assertTrue(book.incoming(ask.town(), 9, s -> true) == 0, "load was sent home");
        h.assertTrue(book.incoming(town, 9, "stone"::equals) == 0, "mixed commodities");
        h.assertTrue(book.incoming(town, 10, s -> true) == 0 && book.unpledged(town, payee, 10, 20) == 20,
                "a lapsed load blocked another trip");
        var original = book.promises(me).get(ask.id());
        h.assertTrue(book.count(me, ask.id(), 5), "first partial receipt was lost");
        h.assertTrue(book.promises(me).get(ask.id()) != original, "stale receipt can replay");
        h.assertTrue(book.travelling(town, ask.town(), 9) == 7 && book.travelling(ask.town(), town, 10) == 0,
                "link did not free exactly the received or expired units");
        h.assertFalse(book.tags(me).contains("received"), "credited before arrival");
        var registries = h.getLevel().registryAccess();
        Errands back = Errands.load(book.save(new CompoundTag(), registries), registries);
        var rest = back.promises(me).get(ask.id());
        h.assertTrue(rest.ask().remaining() == 7 && rest.name().equals("first") && rest.parcel().equals(terms),
                "changed cargo, address or pay after reload");
        h.assertTrue(back.incoming(town, 9, "grain"::equals) == 7 && back.unpledged(town, payee, 9, 20) == 3,
                "partial receipt released the whole obligation");
        back.done(me, e.withDone(12));
        back.promise(me, e, "same offer", terms);
        h.assertTrue(back.tags(me).contains("received") && back.met(me, ask.id()) && !back.promised(me, ask.id()),
                "a stale offer re-opened");
        h.assertTrue(back.incoming(town, 9, s -> true) == 0 && back.unpledged(town, payee, 9, 20) == 20,
                "settled delivery still blocks offers");
        book.promise(other, e, "old promise");
        Errands legacy = Errands.load(book.save(new CompoundTag(), registries), registries);
        h.assertTrue(legacy.promises(other).get(ask.id()).parcel() == null, "invented a quote for an old errand");
        h.assertTrue(legacy.count(other, ask.id(), 5, terms) && legacy.count(other, ask.id(), 1),
                "legacy partial did not persist");
        h.assertTrue(legacy.promises(other).get(ask.id()).parcel().equals(terms), "second receipt lost the fixed quote");
        h.succeed();
    }
}
