package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Musicianship's perks (#1821):
 * <ul>
 *   <li><b>Perfect Pitch</b>: striking or tuning a note block spawns a tuned note particle and names its note
 *       (F♯3 to F♯5); sneak-use one with an empty hand to tune it down a step by ear.</li>
 *   <li><b>Campfire Song</b>: strike up a song ({@link #songStarted}, from {@code NicheMods.songStarted}) within
 *       {@link #FIRE_REACH} blocks of a lit campfire with another player or resident within {@link #CIRCLE}: everyone in the
 *       circle is warmed and cheered. Once a {@link #SONG_GAP}.</li>
 * </ul>
 */
public final class SongPerks {
    public static final String PERFECT_PITCH = "musicianship.perfect_pitch", CAMPFIRE_SONG = "musicianship.campfire_song";
    static final String[] NOTES = {"F♯", "G", "G♯", "A", "A♯", "B", "C", "C♯", "D", "D♯", "E", "F"};
    static final int FIRE_REACH = 4;
    static final double CIRCLE = 8;
    static final long SONG_GAP = 2400;
    static final int CHEER_TICKS = 200;

    private SongPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SongPerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,SongPerks::onStrike);
        ServerPerkTicks.add(e -> HandPlayed.tick((ServerPlayer)e.getEntity()));
    }

    /** A note block's note as a name with its octave: 0 is F♯3, 6 is C4, 24 is F♯5. */
    static String noteName(int note) {
        return NOTES[Math.floorMod(note, 12)] + (3 + (note + 6) / 12);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !NicheActs.real(p)) return;
        BlockState state = p.level().getBlockState(e.getPos());
        if (!state.is(Blocks.NOTE_BLOCK) || !ExileSkills.has(p, PERFECT_PITCH)) return;
        int note = state.getValue(NoteBlock.NOTE);
        if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
            int down = Math.floorMod(note - 1, 25);
            p.level().setBlock(e.getPos(), state.setValue(NoteBlock.NOTE, down), 3);
            p.level().blockEvent(e.getPos(), Blocks.NOTE_BLOCK, 0, 0);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            say(p, e.getPos(), down);
        } else if (p.getMainHandItem().isEmpty()) {
            say(p, e.getPos(), (note + 1) % 25);   // vanilla tunes it up one as this click goes through
        }
    }

    private static void onStrike(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        BlockState state = p.level().getBlockState(e.getPos());
        if (!e.isCanceled() && state.is(Blocks.NOTE_BLOCK)) HandPlayed.strike(p,e.getPos());
        if (state.is(Blocks.NOTE_BLOCK) && ExileSkills.has(p, PERFECT_PITCH)) say(p, e.getPos(), state.getValue(NoteBlock.NOTE));
    }

    private static void say(ServerPlayer p, BlockPos pos, int note) {
        p.serverLevel().sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                0, note / 24.0, 0, 0, 1);
        Cue.overheard(p, p, Component.translatableWithFallback("exile_core.musicianship.note", "♪ %s", noteName(note)));
    }

    public interface Audience {
        void listen(ServerPlayer performer, int[] notes);
        java.util.UUID wholeTown(ServerPlayer performer);
        boolean resident(LivingEntity listener);
        void cheer(ServerLevel level, LivingEntity listener);
    }

    private static Audience audience;
    public static void audience(Audience bridge) { audience=bridge; }

    static java.util.UUID wholeTown(ServerPlayer performer) {
        return audience==null ? null : audience.wholeTown(performer);
    }

    public static void songStarted(Player musician) {
        if (musician instanceof ServerPlayer p) perform(p,new int[0]);
    }

    static void perform(ServerPlayer p,int[] notes) {
        if (!p.isAlive() || p.isSpectator()) return;
        if (audience!=null && (notes.length>0 || ExileSkills.has(p,OddJobsWaveEightPerks.SERENADE)
                || ExileSkills.has(p,OddJobsWaveEightPerks.ENCORE))) audience.listen(p,notes);
        if (!ExileSkills.has(p,CAMPFIRE_SONG) || PerkAction.active(p,"hearthSong") || !litFireNear(p)) return;
        ServerLevel level=p.serverLevel();
        var circle=level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(CIRCLE),
                o -> o!=p && o.isAlive() && !o.isSpectator() && o.distanceToSqr(p)<=CIRCLE*CIRCLE
                && (o instanceof ServerPlayer || audience!=null && audience.resident(o)));
        if (circle.isEmpty()) return;
        PerkAction.start(p,"hearthSong",SONG_GAP);
        circle.add(p);
        for (var o:circle) {
            o.setTicksFrozen(0);
            if (o instanceof ServerPlayer listener) {
                com.cybersicilian.exile_core.body.BodyTemperature.warmFor(listener,CHEER_TICKS);
                com.cybersicilian.exile_core.stamina.Stamina.restore(listener,20);
                listener.displayClientMessage(Component.literal("♪ Warmed and heartened"),true);
            } else audience.cheer(level,o);
            level.sendParticles(ParticleTypes.NOTE,o.getX(),o.getY()+2.1,o.getZ(),2,.3,.1,.3,1);
        }
    }

    private static boolean litFireNear(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-FIRE_REACH, -2, -FIRE_REACH), at.offset(FIRE_REACH, 2, FIRE_REACH))) {
            if (!p.level().hasChunkAt(q)) continue;
            BlockState s = p.level().getBlockState(q);
            if (s.getBlock() instanceof CampfireBlock && CampfireBlock.isLitCampfire(s)) return true;
        }
        return false;
    }
}
