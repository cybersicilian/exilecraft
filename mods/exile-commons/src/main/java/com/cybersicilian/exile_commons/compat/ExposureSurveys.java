package com.cybersicilian.exile_commons.compat;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Set;
import java.util.LinkedHashSet;
import io.github.mortuusars.exposure.neoforge.api.event.FrameAddedEvent;
import com.cybersicilian.exile_core.event.NicheMods;
import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.commission.PhotoSubjects;
import io.github.mortuusars.exposure.world.camera.frame.EntityInFrame;
import com.cybersicilian.exile_commons.commission.Survey;
import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.neoforge.api.event.ModifyFrameExtraDataEvent;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Exposure's side of survey photos (#459). When a frame is taken, the room the photographer stands in is scanned and
 * stamped into the frame's extra data; Exposure carries that through developing, printing, copying and ageing. A
 * photograph handed to a builder is read back from its frame. The first photograph taken in each biome and each
 * structure pays Exploration once (#626 hook 3). A print's creatures (Exposure keeps them in the frame) are read for
 * {@link PhotoSubjects}, so a reeve takes a print of a bounty's beast as proof (#3137). Loaded only when Exposure is.
 */
public final class ExposureSurveys {
    static final String KEY = "exile_commons:survey";
    /** Base Exploration XP of a first photograph (a first pays five times this, once). */
    static final double PHOTO_XP = 4;

    private ExposureSurveys() {
    }

    public static void init() {
        ExposurePrints.init();
        NeoForge.EVENT_BUS.addListener(ExposureSurveys::stamp);
        NeoForge.EVENT_BUS.addListener(ExposureSurveys::firstPhoto);
        NeoForge.EVENT_BUS.addListener(ExposureSurveys::subjects);
        Commissions.setPhotoReader(ExposureSurveys::read);
        PhotoSubjects.setReader(ExposureSurveys::creatures);
    }

    private static void stamp(ModifyFrameExtraDataEvent e) {
        Entity holder = e.getCameraHolderEntity();
        if (holder == null || holder.level().isClientSide()) return;
        Survey.of(holder.level(), holder.blockPosition()).ifPresent(s -> e.getData().put(KEY, s.save()));
    }

    /** The photographer's first frame in a biome, and in a structure, trains Exploration once each. */
    private static void firstPhoto(ModifyFrameExtraDataEvent e) {
        if (!(e.getCameraHolderEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        level.getBiome(at).unwrapKey().ifPresent(k ->
                ExileXp.awardFirst(p, Skill.EXPLORATION, PHOTO_XP, "photo:biome:" + k.location()));
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var s : level.structureManager().getAllStructuresAt(at).keySet())
            structures.getResourceKey(s).ifPresent(k ->
                    ExileXp.awardFirst(p, Skill.EXPLORATION, PHOTO_XP, "photo:structure:" + k.location()));
    }

    /** Photography (#1000): each mob kind, biome and structure in a frame, paid the first time it's shot. */
    private static void subjects(FrameAddedEvent e) {
        if (!(e.getCameraHolderEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        // Exposure has committed the first frame. Size this roll once, so swapping cameras cannot compound it.
        var slot = io.github.mortuusars.exposure.world.item.camera.Attachment.FILM;
        ItemStack film = slot.get(e.getCamera()).getCopy();
        if (film.getItem() instanceof io.github.mortuusars.exposure.world.item.FilmItem roll
                && roll.getStoredFramesCount(film) == 1) {
            int base = roll.getMaxFrameCount(film);
            double extra = ExileSkills.bonus(p, "photography.shots_film_roll");
            int frames = SkillGains.raised(base, base * extra, 256);
            if (frames > base) {
                film.set(Exposure.DataComponents.FILM_FRAME_COUNT, frames);
                slot.set(e.getCamera(), film);
            }
        }
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Set<String> seen = new LinkedHashSet<>();
        for (LivingEntity mob : e.getEntitiesInFrame())
            if (mob != p) seen.add("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
        level.getBiome(at).unwrapKey().ifPresent(k -> seen.add("biome:" + k.location()));
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var s : level.structureManager().getAllStructuresAt(at).keySet())
            structures.getResourceKey(s).ifPresent(k -> seen.add("structure:" + k.location()));
        NicheMods.photographed(p, seen);
    }

    /** The entity type ids of the creatures in {@code stack}'s photograph frame. */
    static Set<String> creatures(ItemStack stack) {
        Frame frame = stack.get(Exposure.DataComponents.PHOTOGRAPH_FRAME);
        if (frame == null) return Set.of();
        Set<String> ids = new LinkedHashSet<>();
        for (EntityInFrame e : frame.entitiesInFrame()) ids.add(e.id().toString());
        return ids;
    }

    static Optional<Survey> read(ItemStack stack) {
        Frame frame = stack.get(Exposure.DataComponents.PHOTOGRAPH_FRAME);
        if (frame == null || !frame.extraData().contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag tag = frame.extraData().getCompound(KEY);
        return Survey.load(tag);
    }
}
