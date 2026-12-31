package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.SpellTags;
import com.cybersicilian.exile_core.api.ExileServices;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** One answer per ordered recipe per world. All mutable state belongs to the server thread. */
final class SchoolArchive extends SavedData {
    private final CompoundTag answers;
    private long nextAttempt;
    private boolean pending;

    private SchoolArchive(CompoundTag answers) { this.answers = answers; }

    static SchoolArchive get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(
                () -> new SchoolArchive(new CompoundTag()), (tag, lookup) -> new SchoolArchive(tag.getCompound("answers"))),
                "exile_spell_tags");
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.put("answers", answers.copy());
        return tag;
    }

    Optional<SpellTags> lookup(SpellTags.Recipe recipe) {
        String key = recipe.key();
        if (key.isEmpty() || !answers.contains(key)) return Optional.empty();
        CompoundTag answer = answers.getCompound(key);
        return recipe.resolve(java.util.Map.of("school", answer.getString("school"), "function", answer.getString("function")));
    }

    void request(MinecraftServer server, SpellTags.Recipe recipe) {
        long now = server.overworld().getGameTime();
        if (pending || now < nextAttempt || answers.size() >= 4096) return;
        String key = recipe.key();
        if (key.isEmpty()) return;
        nextAttempt = now + 1200;
        var judge = ExileServices.judge();
        if (judge.checksRemaining() <= 0) return;
        pending = true;
        recipe.appraise(judge).completeOnTimeout(Optional.empty(), 8, TimeUnit.SECONDS)
                .whenComplete((reply, failure) -> server.execute(() -> {
                    pending = false;
                    if (failure != null || reply.isEmpty() || !server.isRunning()) return;
                    var tags = reply.get();
                    var answer = new CompoundTag();
                    var base = recipe.local().schools();
                    var inferred = tags.schools().stream().filter(s -> !base.contains(s)).findFirst()
                            .orElseGet(() -> tags.schools().iterator().next());
                    answer.putString("school", inferred.id());
                    answer.putString("function", tags.function());
                    answers.put(key, answer);
                    setDirty();
                }));
    }
}
