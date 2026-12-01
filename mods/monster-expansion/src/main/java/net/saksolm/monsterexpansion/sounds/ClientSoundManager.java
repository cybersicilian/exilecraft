package net.saksolm.monsterexpansion.sounds;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.registries.ForgeRegistries;
import net.saksolm.monsterexpansion.network.SoundPacket;

public class ClientSoundManager {
   private static final Map<ResourceLocation, SoundInstance> PLAYING_SOUNDS = new HashMap<>();

   public static void playPacketSound(ResourceLocation soundLocation, SoundPacket.SoundType soundType) {
      stopPacketSound(soundLocation);
      SoundEvent soundEvent = (SoundEvent)ForgeRegistries.SOUND_EVENTS.getValue(soundLocation);
      if (soundEvent != null) {
         SoundInstance soundInstance = switch (soundType) {
            case LOOPING_MUSIC -> new SimpleSoundInstance(
            soundEvent.getLocation(), SoundSource.MUSIC, 1.0F, 1.0F, RandomSource.create(), true, 0, Attenuation.NONE, 0.0, 0.0, 0.0, true
         );
            default -> SimpleSoundInstance.forUI(soundEvent, 1.0F);
         };
         Minecraft.getInstance().getSoundManager().play(soundInstance);
         PLAYING_SOUNDS.put(soundLocation, soundInstance);
      }
   }

   public static void stopPacketSound(ResourceLocation soundLocation) {
      SoundInstance sound = PLAYING_SOUNDS.remove(soundLocation);
      if (sound != null) {
         Minecraft.getInstance().getSoundManager().stop(sound);
      }
   }
}
