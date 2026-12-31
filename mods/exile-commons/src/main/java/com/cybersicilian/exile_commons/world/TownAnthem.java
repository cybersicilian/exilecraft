package com.cybersicilian.exile_commons.world;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;

/** A town remembers only notes struck by the player. High bits store the delay since the last strike. */
final class TownAnthem {
    private UUID author;
    private int[] notes=new int[0];
    private long nextWork, nextWatch;

    static boolean valid(int[] phrase) {
        if (phrase.length<4 || phrase.length>24 || phrase[0]>=32) return false;
        for (int entry:phrase) if (entry<0 || entry/32>30 || entry%32>24) return false;
        return true;
    }

    boolean adopt(UUID composer,int[] phrase) {
        if (!valid(phrase) || java.util.Arrays.equals(phrase,notes)) return false;
        author=composer;
        notes=phrase.clone();
        return true;
    }

    void write(CompoundTag town) {
        if (author==null) return;
        CompoundTag song=new CompoundTag();
        song.putUUID("composer",author);
        song.putIntArray("notes",notes);
        song.putLong("work",nextWork);
        song.putLong("watch",nextWatch);
        town.put("anthem",song);
    }

    void read(CompoundTag town) {
        var song=town.getCompound("anthem");
        if (song.hasUUID("composer") && adopt(song.getUUID("composer"),song.getIntArray("notes"))) {
            nextWork=song.getLong("work");
            nextWatch=song.getLong("watch");
        }
    }

    /** One singer per shift and location, regardless of how many residents tick together. */
    boolean learned() { return author!=null; }

    Voice begin(ServerLevel level,TownspersonEntity singer,boolean watch,boolean working) {
        if (author==null || !working && !watch) return null;
        long now=level.getGameTime();
        if (now<(watch?nextWatch:nextWork) || singer.isSleeping() || singer.getTarget()!=null
                || !level.hasNearbyAlivePlayer(singer.getX(),singer.getY(),singer.getZ(),32)) return null;
        if (watch && !onWall(level,singer.blockPosition())) return null;
        if (watch) nextWatch=now+2400; else nextWork=now+2400;
        return new Voice(notes,now);
    }

    private static boolean onWall(ServerLevel level,BlockPos pos) {
        for (var at:BlockPos.betweenClosed(pos.offset(-2,-1,-2),pos.offset(2,1,2))) {
            if (level.hasChunkAt(at) && level.getBlockState(at).is(BlockTags.WALLS)) return true;
        }
        return false;
    }

    static final class Voice {
        private final int[] phrase;
        private long due;
        private int index;
        Voice(int[] notes,long now) { phrase=notes; due=now; }

        boolean sing(ServerLevel level,TownspersonEntity singer) {
            if (singer.isSleeping() || singer.getTarget()!=null || !singer.isAlive()) return false;
            if (level.getGameTime()<due) return true;
            int note=phrase[index++]%32;
            level.playSound(null,singer.blockPosition(),SoundEvents.NOTE_BLOCK_FLUTE.value(),SoundSource.NEUTRAL,
                    .45f,(float)Math.pow(2,(note-12)/12.0));
            level.sendParticles(ParticleTypes.NOTE,singer.getX(),singer.getY()+2.1,singer.getZ(),0,note/24.0,0,0,1);
            if (index==phrase.length) return false;
            due+=Math.max(1,phrase[index]/32);
            return true;
        }
    }
}
