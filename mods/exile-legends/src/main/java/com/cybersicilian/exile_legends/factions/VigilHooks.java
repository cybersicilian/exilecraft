package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_legends.folk.FolkData;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The living Vigil in the world (#2119, docs/factions.md § Joining and ranks, the Vigil's band I "the letter"):
 * <ul>
 *   <li><b>The letter.</b> A character with no Vigil rank, in a town from the third day of the world, gets one letter:
 *   someone knows you woke, and names a member of the nearest cell ({@link VigilMarks}) and their town.</li>
 *   <li><b>Finding them.</b> Sneak-use that member with an empty hand: the Vigil's "letter" beat is done
 *   ({@link OrderLineAdapter#completeBeat}), which makes the character a Kneeler (rank 1, {@code cells_open}).</li>
 *   <li><b>The mark.</b> Whoever sees the Vigil's mark ({@link CoreFactionHooks#seesMark}) sees a faint soul flame over
 *   each member near them, sent to that player alone.</li>
 * </ul>
 */
public final class VigilHooks {
    /** The Vigil's core faction id (legends/core_factions/vigil.json). */
    public static final String VIGIL = "vigil";
    /** The world day from which the letter may come. */
    public static final long LETTER_DAY = 3;
    /** How near a member must stand for its mark to show, in blocks. */
    public static final double MARK_REACH = 24;
    private static final String LETTER = "exile_legends.vigil_letter";
    private static final String KEY = "exile_legends.vigil.";

    private VigilHooks() {}

    static void register(IEventBus game) {
        game.addListener(VigilHooks::onTick);
        game.addListener(VigilHooks::onInteract);
    }

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        boolean marks = tick % 40 == 0, letters = tick % 200 == 0;
        if (!marks && !letters) return;
        long seed = server.overworld().getSeed();
        SettlementData towns = SettlementData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            Optional<SettlementData.Town> here = towns.townAt(level, player.blockPosition());
            if (here.isEmpty()) continue;
            if (marks && CoreFactionHooks.seesMark(player, VIGIL, false)) showMarks(level, player, seed, here.get());
            if (letters) maybeLetter(server, level, player, seed, towns);
        }
    }

    private static void showMarks(ServerLevel level, ServerPlayer player, long seed, SettlementData.Town town) {
        List<UUID> members = VigilMarks.get(level.getServer()).of(seed, town);
        if (members.isEmpty()) return;
        for (TownspersonEntity e : level.getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(MARK_REACH), x -> x.isAlive() && members.contains(x.getUUID()))) {
            level.sendParticles(player, ParticleTypes.SOUL_FIRE_FLAME, false, e.getX(), e.getY() + e.getBbHeight() + 0.4,
                    e.getZ(), 2, 0.1, 0.05, 0.1, 0.0);
        }
    }

    private static void maybeLetter(MinecraftServer server, ServerLevel level, ServerPlayer player, long seed,
                                    SettlementData towns) {
        if (WorldCalendar.today(server) < LETTER_DAY || CoreFactionHooks.rank(player, VIGIL) > 0) return;
        String me = Characters.id(player).toString();
        CompoundTag sent = player.getPersistentData().getCompound(LETTER);
        if (sent.contains(me)) return;
        String dimension = level.dimension().location().toString();
        VigilMarks marks = VigilMarks.get(server);
        Optional<SettlementData.Town> cell = java.util.stream.StreamSupport.stream(towns.towns().spliterator(), false)
                .filter(t -> t.dimension.equals(dimension) && !marks.of(seed, t).isEmpty())
                .min(Comparator.comparingDouble(t -> t.center.distSqr(player.blockPosition())));
        if (cell.isEmpty()) return;
        UUID member = marks.of(seed, cell.get()).get(0);
        String name = FolkData.get(server).name(member);
        Component body = Component.translatable(KEY + "letter.body", name, cell.get().settlement.name);
        Words.letter(player, Component.translatable(KEY + "letter.title").getString(),
                Component.translatable(KEY + "letter.from").getString(), body);
        CompoundTag record = new CompoundTag();
        record.putUUID("town", cell.get().settlement.id);
        record.putUUID("member", member);
        sent.put(me, record);
        player.getPersistentData().put(LETTER, sent);
    }

    /** Sneak-use the member the letter named, empty-handed: the Vigil's first beat is done. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || !(event.getTarget() instanceof TownspersonEntity person)
                || !(person.level() instanceof ServerLevel level)) return;
        CompoundTag record = player.getPersistentData().getCompound(LETTER).getCompound(Characters.id(player).toString());
        if (!record.hasUUID("member") || !record.getUUID("member").equals(person.getUUID())) return;
        if (CoreFactionHooks.rank(player, VIGIL) > 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (OrderLineAdapter.completeBeat(player, VIGIL, "letter", null)) {
            Cue.say(person, Component.translatable(KEY + "found"));
            Cue.done(level, person.blockPosition());
        }
    }
}
