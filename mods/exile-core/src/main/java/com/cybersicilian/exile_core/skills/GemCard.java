package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.CardSource;
import com.cybersicilian.exile_core.spellcraft.deck.Origin;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A tuned, cut stone occupies a normal payload slot and fires a shard of its school. */
final class GemCard implements CardSource {
    private static final int MANA = 5;

    private static Optional<School> pitch(ItemStack card) {
        if (!GemcuttingPerks.cut(card)) return Optional.empty();
        return School.byId(GemcuttingPerks.resonantPitch(card));
    }

    @Override
    public Optional<Card.Payload> read(ItemStack card) {
        return pitch(card).map(s -> new Card.Named("exile_core:shard/" + s.id(), s, 0, false));
    }

    @Override
    public boolean fire(ServerPlayer p, ItemStack card, Origin origin) {
        School school = pitch(card).orElse(null);
        var body = Spellcraft.body();
        if (school == null || body.mana(p) < MANA) return false;
        var shard = new Snowball(p.serverLevel(), p);
        shard.setItem(new ItemStack(Items.AMETHYST_SHARD));
        shard.getPersistentData().putString(CrystalCasting.SHOT, school.id());
        var dir = origin.dir();
        shard.shoot(dir.x, dir.y, dir.z, 1.5F, 0);
        if (!p.serverLevel().addFreshEntity(shard)) return false;
        body.addMana(p, -MANA);
        return true;
    }
}
