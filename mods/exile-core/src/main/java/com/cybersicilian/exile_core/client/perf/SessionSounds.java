package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.audio.SoundBuffer;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Keep uploads through immediate rejoin. Retire only after an entire unused visit. */
public final class SessionSounds {
    public interface Exit {
        /** The level's identity during disconnect, null for other stops and dimension changes. */
        Object exile$exitingLevel();
    }

    public interface Upload {
        boolean exile$uploaded();
        boolean exile$takeUsage();
    }

    public interface Cache {
        void exile$releaseSounds(Object level);
    }

    private final Set<ResourceLocation> preloaded = new HashSet<>();
    private WeakReference<Object> lastExit = new WeakReference<>(null);

    public void preload(Collection<Sound> sounds) {
        for (var sound : sounds) preloaded.add(sound.getPath());
    }

    public void clear() {
        preloaded.clear();
        lastExit.clear();
    }

    public static void afterStop(boolean onClient, Exit client, SoundBufferLibrary library) {
        if (!onClient || !(library instanceof Cache cache)) return;
        Object level = client.exile$exitingLevel();
        if (level != null) cache.exile$releaseSounds(level);
    }

    /** Called on the client thread after the sound executor flush and channel release. */
    public void release(Object level, Map<ResourceLocation, CompletableFuture<SoundBuffer>> entries,
                        ResourceProvider resources) {
        if (lastExit.refersTo(level)) return;
        lastExit = new WeakReference<>(level);
        var it = entries.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var id = entry.getKey();
            var future = entry.getValue();
            if (preloaded.contains(id) || !future.isDone() || future.isCompletedExceptionally()) continue;
            var buffer = future.getNow(null);
            if (!(buffer instanceof Upload upload) || !upload.exile$uploaded()
                    || buffer.getClass() != SoundBuffer.class || upload.exile$takeUsage()
                    || !SizedAudio.bundled(id, resources)) continue;

            // Minecraft leaves the buffer live on an OpenAL error. Retain that
            // entry for ordinary reload cleanup instead of orphaning it.
            buffer.discardAlBuffer();
            if (!upload.exile$uploaded()) it.remove();
        }
    }
}
