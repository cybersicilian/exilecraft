package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile.rules.bestiary.StudyTrack;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Studying plants and minerals, as {@link Bestiary} studies creatures and into the same record: one study for the first
 * of each picked up in a day (a thing another player threw down teaches nothing), and one for each sketch of it where it
 * grows or lies. Reaching a stage is a first that pays Exploration.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Specimens {
    /** The day each player last learned from picking one up; a day is short, so it need not outlast the server. */
    private static final Map<UUID, Map<ResourceLocation, Long>> PICKED = new HashMap<>();

    private Specimens() {}

    @SubscribeEvent
    static void onReload(AddReloadListenerEvent e) { e.addListener(SpecimenBook.INSTANCE); }

    @SubscribeEvent
    static void onTags(TagsUpdatedEvent e) {
        if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) SpecimenBook.onTags();
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent e) { PICKED.clear(); }

    @SubscribeEvent
    static void onPickup(ItemEntityPickupEvent.Post e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getItemEntity().getOwner() instanceof Player) return;
        SpecimenBook.of(e.getOriginalStack()).ifPresent(s -> {
            ResourceLocation id = ResourceLocation.parse(s.id());
            long day = p.serverLevel().getDayTime() / 24000L;
            Long last = PICKED.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).put(id, day);
            if (last == null || last != day) study(p, s);
        });
    }

    /** Sketches the plant or rock the player looks at; empty when it has no page. */
    static Optional<Specimen.Book> sketch(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(BestiaryConfig.sketchReach())),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
        return at(p, hit).map(s -> {
            study(p, s);
            return s.kind().book();
        });
    }

    /** The specimen of a block: its explicit page, its item, or what it is picked as (a crop's seed, a fruit's bush). */
    private static Optional<Specimen> at(ServerPlayer p, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState state = p.level().getBlockState(pos);
        return SpecimenBook.of(state.getBlock()).or(() -> SpecimenBook.of(new ItemStack(state.getBlock()))).or(() -> {
            ItemStack picked = state.getCloneItemStack(hit, p.level(), pos, p);
            return picked.isEmpty() ? Optional.empty() : SpecimenBook.of(picked);
        });
    }

    /** Called once per new preparation, using the harvested plant's page even when it has been dried. */
    public static void experiment(ServerPlayer p, ItemStack plant) {
        if (!(p instanceof FakePlayer)) SpecimenBook.of(plant).ifPresent(s -> study(p, s));
    }

    private static void study(ServerPlayer p, Specimen s) {
        if (Bestiary.dazed(p, 1) <= 0) return;
        ResourceLocation id = ResourceLocation.parse(s.id());
        int before = track(p, s).reached();
        Bestiary.studies(p).add(id, 1);
        int after = track(p, s).reached();
        for (int stage = 1; stage <= after; stage++) {
            String key = BestiaryEntry.firstKey(s.id(), stage);
            if (!ExileXp.of(p).progress().seen(key)) ExileXp.awardFirst(p, Skill.EXPLORATION, BestiaryConfig.studyXp(), key);
        }
        if (after > before) {
            p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.5f, 1.1f);
            if (s.kind().namedByStudy()) PlantLatin.sync(p);   // its name may now show in the world
        }
    }

    static StudyTrack track(ServerPlayer p, Specimen s) {
        return s.track(Bestiary.studies(p).count(ResourceLocation.parse(s.id())), Bestiary.fillSpeed(p), Bestiary.oneStudy(p));
    }

    /** The Ledger's Herbarium and Lapidary for a player. */
    public static SpecimenView view(ServerPlayer p) {
        List<SpecimenView.Page> pages = new ArrayList<>();
        Map<Book, Integer> totals = new EnumMap<>(Book.class);
        Map<Book, List<String>> locked = new EnumMap<>(Book.class);
        for (Specimen s : SpecimenBook.all()) {
            totals.merge(s.book(), 1, Integer::sum);
            StudyTrack track = track(p, s);
            if (track.studies() > 0) pages.add(SpecimenView.page(s, track));
            else locked.computeIfAbsent(s.book(), k -> new ArrayList<>()).add(ResourceLocation.parse(s.id()).getPath());
        }
        return new SpecimenView(pages, totals, locked);
    }
}
