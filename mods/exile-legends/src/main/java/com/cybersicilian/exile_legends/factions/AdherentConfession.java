package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The Adherents' verb, <em>absolve</em> (#2266, docs/places/grand-aester.md): a character holding the
 * {@link #CONFESSION} power (the Adherents' first rank, Penitent, with its standing) confesses to a town's cleric and
 * pays a tithe, a gold ingot, as the penance; the town pardons them ({@link LawEnds.Clearance#PARDONED}): their heat
 * there and its courts' warrants are cleared, as the crime system's pardon does. Once an in-game day per town.
 *
 * <p>Until Grand Aester and its Basilica are built, any town's cleric hears confession, as the Hollowed's oath is
 * sworn wherever a member is met until the Hollow Spire stands (DESIGN-CALLS.md § The Adherents in scope).
 */
public final class AdherentConfession {
    /** The Adherents' rank-1 power (legends/core_factions/adherents.json). */
    public static final String CONFESSION = "confession";
    /** The trade whose townsfolk hear confession. */
    public static final String CLERIC = "cleric";
    private static final String DONE = "exile_legends.confessed";
    private static final String KEY = "exile_legends.core_faction.adherents.";

    private AdherentConfession() {}

    static void register(IEventBus game) {
        game.addListener(AdherentConfession::onInteract);
    }

    /** Sneak-use a cleric with a gold ingot in hand, wanted in their town and holding the power: a pardon. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getTarget() instanceof TownspersonEntity cleric)
                || !(cleric.level() instanceof ServerLevel level)) return;
        ItemStack hand = event.getItemStack();
        if (!hand.is(Items.GOLD_INGOT)) return;
        Optional<SettlementData.Town> town = Watch.townOf(level, cleric);
        if (town.isEmpty()) return;
        Optional<Townsperson> person = town.get().settlement.person(cleric.getUUID());
        if (person.isEmpty() || !isCleric(person.get().profession)) return;
        UUID townId = town.get().settlement.id;
        UUID me = Characters.id(player);
        if (Law.standing(level, townId, me).clean()) return;   // nothing to confess: let the tithe be
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!CoreFactionHooks.has(player, CONFESSION)) {
            Cue.say(cleric, Component.translatable(KEY + "not_penitent"));
            return;
        }
        long today = level.getServer().overworld().getDayTime() / 24000L;
        CompoundTag done = player.getPersistentData().getCompound(DONE);
        String id = me + "/" + townId;
        if (done.contains(id) && done.getLong(id) >= today) {
            Cue.say(cleric, Component.translatable(KEY + "confessed_today"));
            return;
        }
        hand.consume(1, player);
        Law.clear(level, townId, me, LawEnds.Clearance.PARDONED);
        done.putLong(id, today);
        player.getPersistentData().put(DONE, done);
        Cue.say(cleric, Component.translatable(KEY + "absolved"));
        Cue.done(level, cleric.blockPosition());
    }

    /** A trade id, bare ({@code cleric}) or namespaced ({@code minecraft:cleric}). */
    static boolean isCleric(String profession) {
        return profession != null && (profession.equals(CLERIC) || profession.endsWith(":" + CLERIC));
    }
}
