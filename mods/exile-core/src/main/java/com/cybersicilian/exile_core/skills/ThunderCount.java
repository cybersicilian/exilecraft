package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Count from the flash to the arrival of the actual thunder sound. */
final class ThunderCount {
    private record Roll(SoundInstance sound, long start, int ticks, int blocks) {}
    private static final List<Roll> pending=new ArrayList<>();
    private static SoundInstance replay;
    private static net.minecraft.client.multiplayer.ClientLevel world;

    private ThunderCount() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ThunderCount::flash);
        NeoForge.EVENT_BUS.addListener(ThunderCount::tick);
    }

    private static void flash(PlaySoundEvent event) {
        var sound=event.getSound();
        if (sound==null || sound==replay || sound.isRelative() || sound.getSource()!=SoundSource.WEATHER
                || !sound.getLocation().equals(SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation())
                || !FightSync.clientHas(WeatherAndSensePerks.COUNT_THE_SECONDS)) return;
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null || !mc.isSameThread()) return;
        double range=Math.sqrt(mc.player.distanceToSqr(sound.getX(),sound.getY(),sound.getZ()));
        if (range>WeatherAndSensePerks.STRIKE_REACH || pending.size()>=64) return;
        if (world!=mc.level) pending.clear();
        world=mc.level;
        pending.add(new Roll(sound,world.getGameTime(),WeatherAndSensePerks.travel(range),(int)Math.round(range)));
        event.setSound(null);
    }

    private static void tick(ClientTickEvent.Post event) {
        if (world==null) return;
        var mc=Minecraft.getInstance();
        if (mc.level!=world || mc.player==null) {
            pending.clear();
            world=null;
            return;
        }
        if (mc.isPaused()) return;
        long now=world.getGameTime();
        for (int i=pending.size()-1;i>=0;i--) {
            var roll=pending.get(i);
            long elapsed=now-roll.start();
            boolean heard=elapsed>=roll.ticks();
            if (heard) {
                pending.remove(i);
                replay=roll.sound();
                try { mc.getSoundManager().play(replay); }
                finally { replay=null; }
            }
            if (FightSync.clientHas(WeatherAndSensePerks.COUNT_THE_SECONDS) && (heard || elapsed%5==0)) {
                String text=heard ? String.format(java.util.Locale.ROOT,"⚡ %.2f s  ·  %d blocks",roll.ticks()/20.0,roll.blocks())
                        : "⚡ "+(elapsed/20)+" s";
                mc.player.displayClientMessage(Component.literal(text),true);
            }
        }
        if (pending.isEmpty()) world=null;
    }
}
