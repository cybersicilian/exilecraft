package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.delve.Anchors;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Rising;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.delve.DelveQuestData.Quest;
import com.cybersicilian.exile_legends.delve.DelveQuestData.Road;
import com.cybersicilian.exile_legends.realm.RealmData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Runtime execution of each delve's Skald quest ({@code tools/skald/samples/delve.skald}, #2391): casts roles from
 * {@link DelvePlanned} and {@link SiteAccount}, anchors every beat's goal to its room box (as {@link Anchors} does:
 * threshold -> {@code reach place}, story -> {@code read place}, burial -> {@code find dead}, hoard ->
 * {@code recover prize}), delivers room cues with only what happened in the ledger (lore-generation rule 4), and closes
 * on either road with its {@link Deed.Kind}: {@code rest} ({@link Deed.Kind#DEAD_LAID}) by speaking to the risen dead,
 * or {@code plunder} ({@link Deed.Kind#SITE_PLUNDERED}) by slaying them and taking the hoard.
 */
public final class DelveQuests {
    private static final int EVERY = 10;
    private static final long LAPSE_DAYS = 30L;
    private static final String KINSHIP_GATE = "undying|faithful";

    private DelveQuests() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level && DelvePlots.inside(level) && level.getGameTime() % EVERY == 0) {
                tick(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(DelveQuests::onInteract);
    }

    /** Called when a player enters a delve plot (by mouth or portal): casts and starts its quest if not yet cast. */
    public static void onEnter(ServerLevel interior, int site, ServerPlayer player) {
        if (!eligible(interior, player)) return;
        MinecraftServer server = interior.getServer();
        Optional<DelvePlanned> planned = DelveData.get(server).delve(site);
        Optional<DelveLayout> layout = DelvePlots.layout(server, site);
        if (planned.isEmpty() || layout.isEmpty()) return;
        Quest q = start(interior, planned.get(), layout.get(), player);
        var actor = Characters.id(player);
        boolean returning = q.readings.returned(actor);
        if (returning || q.readings.visit(actor)) DelveReturn.offer(player, q);
        if (!returning) DelveQuestData.get(server).markChanged();
        DelvePlots.at(interior, player.blockPosition()).ifPresent(in -> {
            if (in.site() == site) stepRoom(interior, player, q, in.room());
        });
    }

    /**
     * Casts {@code restless_dead} from {@code planned} and binds its roles to {@code layout}'s room boxes, returning
     * the existing quest if this delve was already cast.
     */
    public static Quest start(ServerLevel interior, DelvePlanned planned, DelveLayout layout, @Nullable ServerPlayer entrant) {
        MinecraftServer server = interior.getServer();
        DelveQuestData data = DelveQuestData.get(server);
        Quest prior = data.of(planned.site()).orElse(null);
        if (prior != null) {
            // The physical rooms can lag a new world plan while players are inside. Never recast a settled
            // site, assign a new duty to a prize-free quest or use the current contents of an opened chest.
            if (!stillOpen(data, prior, day(server)) || !prior.hasPrize() || prior.checkedPlan == planned
                    || DelveData.get(server).behind(prior.site).isPresent()) return prior;
        }
        Delve delve = planned.delve();
        int retained = prior == null ? -1 : prior.prizeArtifact;
        Optional<Content.Lost> lost = delve.contents().stream()
                .filter(Content.Lost.class::isInstance)
                .map(Content.Lost.class::cast)
                .filter(l -> delve.holding(l).filter(room -> layout.box(room.id()).isPresent()).isPresent())
                .filter(l -> DelveGoods.plannedPrize(server, planned, l, retained))
                .min(java.util.Comparator.comparingInt(l -> l.artifact().id().v() == retained ? 0 : 1));
        int hoardRoom = lost.flatMap(delve::holding).map(Room::id).orElse(firstRoom(delve, Room.Kind.HOARD));
        int prizeArtifact = lost.map(l -> l.artifact().id().v()).orElse(-1);
        if (prior != null) {
            Quest next = prior.withPrize(hoardRoom, prizeArtifact);
            next.checkedPlan = planned;
            return next == prior ? prior : data.put(next);
        }
        Optional<SiteAccount> account = RealmData.siteAccount(server, planned.site());
        int thresholdRoom = firstRoom(delve, Room.Kind.THRESHOLD);
        int storyRoom = firstRoom(delve, Room.Kind.STORY);

        Optional<Restless.Risen> lead = Rising.lord(delve, planned.risen())
                .or(() -> planned.risen().stream().findFirst());
        int burialRoom = lead.map(Restless.Risen::room).orElse(firstRoom(delve, Room.Kind.BURIAL));


        String siteName = account.map(SiteAccount::name).filter(s -> !s.isBlank())
                .orElseGet(() -> titleCase(delve.shell().name()));
        String keeper = account.flatMap(SiteAccount::keeper).filter(s -> !s.isBlank())
                .orElseGet(() -> account.flatMap(SiteAccount::house).filter(s -> !s.isBlank()).orElse(siteName));

        String scarLine = delve.contents().stream()
                .filter(Content.Scar.class::isInstance)
                .map(Content.Scar.class::cast)
                .findFirst()
                .map(s -> lineFor(planned, s.event(), woundText(s.wound())))
                .orElseGet(() -> account.flatMap(a -> a.lines().stream().findFirst()).orElse("abandoned"));

        String storyLine = delve.contents().stream()
                .filter(Content.Telling.class::isInstance)
                .map(Content.Telling.class::cast)
                .findFirst()
                .map(t -> lineFor(planned, t.event(), scarLine))
                .orElseGet(() -> account.flatMap(a -> a.lines().stream().skip(1).findFirst()).orElse(scarLine));

        String deadName = lead.map(r -> planned.names().getOrDefault((long) r.dead().v(), "the restless dead"))
                .orElseGet(() -> account.flatMap(a -> a.dead().stream().findFirst()).orElse("the restless dead"));
        Restless.Wrath wrath = lead.map(Restless.Risen::wrath).orElse(Restless.Wrath.RESTLESS);
        String kinHouse = account.flatMap(SiteAccount::house).orElse("");
        long day = day(server);

        Quest q = new Quest(planned.site(), thresholdRoom, storyRoom, burialRoom, hoardRoom,
                siteName, keeper, scarLine, storyLine, deadName, wrath, prizeArtifact, kinHouse, day);
        // Only rooms actually present in the layout can be entered; skip absent optional story beat so progression never stalls.
        if (storyRoom < 0 || layout.box(storyRoom).isEmpty()) q.storySeen = true;
        q.checkedPlan = planned;
        return data.put(q);
    }

    private static void evidence(MinecraftServer server,ServerPlayer player,Quest q,boolean rest) {
        if(com.cybersicilian.exile_commons.world.SettlementData.get(server).witnessedDelve(
                Characters.id(player),day(server),rest,q.hasPrize(),q.hasKin(),q.readings.canTestify(Characters.id(player)))) {
            player.sendSystemMessage(Component.literal("Writ sealed · Return to the issuing market. Open Stocks → New Contract → File Expedition Proof."));
        }
    }

    private static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** The sweep can be nine ticks away, including just after a reload or a daylight change. */
    static boolean stillOpen(DelveQuestData data, Quest q, long today) {
        if (q.open() && today - q.startedDay >= LAPSE_DAYS) {
            q.road = Road.LAPSED;
            data.markChanged();
        }
        return q.open();
    }

    private static void tick(ServerLevel interior) {
        MinecraftServer server = interior.getServer();
        long today = day(server);
        DelveQuestData data = DelveQuestData.get(server);
        for (Quest q : data.all()) stillOpen(data, q, today);
        for (ServerPlayer player : interior.players()) {
            if (!eligible(interior, player)) continue;
            Optional<DelvePlots.InRoom> in = DelvePlots.at(interior, player.blockPosition());
            if (in.isEmpty()) continue;
            int site = in.get().site();
            Optional<DelvePlanned> planned = DelveData.get(server).delve(site);
            Optional<DelveLayout> layout = DelvePlots.layout(server, site);
            if (planned.isEmpty() || layout.isEmpty()) continue;
            Quest q = start(interior, planned.get(), layout.get(), player);
            stepRoom(interior, player, q, in.get().room());
        }
    }

    private static boolean eligible(ServerLevel level, ServerPlayer player) {
        return player.level() == level && player.isAlive() && !player.isSpectator();
    }

    /** Individual readings survive both roads. Only an open site can settle. */
    static boolean stepRoom(ServerLevel interior, ServerPlayer player, Quest q, int room) {
        if (room < 0 || !eligible(interior, player)) return false;
        var data = DelveQuestData.get(interior.getServer());
        if (data.of(q.site).orElse(null) != q) return false;
        stillOpen(data, q, day(interior.getServer()));
        // Readings are one-shot. Evidence may arrive later while the player stays in this room.
        boolean claimed = q.open() && q.deadSlain() && (!q.hasPrize() || (room == q.hoardRoom
                && DelveGoods.carries(player, q.prizeArtifact)));
        if (claimed) {
            q.road = Road.PLUNDER;
            q.deed = Deed.Kind.SITE_PLUNDERED;
            evidence(interior.getServer(),player,q,false);
            Cue.done(interior, player.blockPosition());
        }
        boolean kin = room == q.burialRoom && q.open() && !q.deadSlain && CharacterTags.test(player, KINSHIP_GATE);
        int fresh = q.readings.enter(Characters.id(player), q, room, kin);
        if (fresh != 0 || claimed) {
            List<Component> lines = new ArrayList<>();
            if ((fresh & DelveReadings.SCAR) != 0) {
                if (q.open()) q.thresholdSeen = true;
                lines.add(Component.translatable("exile_legends.delve.scar.scene", q.siteName, q.scarLine));
            }
            if ((fresh & DelveReadings.STORY) != 0) {
                if (q.open()) q.storySeen = true;
                lines.add(Component.translatable("exile_legends.delve.story.told", q.keeper, q.storyLine));
            }
            if ((fresh & DelveReadings.BURIAL) != 0) {
                q.burialSeen = true;
                String key = "exile_legends.delve.risen.wrath." + q.wrath.name().toLowerCase(Locale.ROOT);
                lines.add(Component.translatable(key, q.deadName, q.scarLine));
            }
            if ((fresh & DelveReadings.KIN) != 0) {
                lines.add(Component.translatable("exile_legends.delve.risen.kinship", q.deadName));
            }
            if ((fresh & (DelveReadings.AFTER | DelveReadings.PENDING)) != 0) {
                String key = switch (q.road()) {
                    case REST -> "exile_legends.delve.after.rest";
                    case PLUNDER -> "exile_legends.delve.after.plunder";
                    case LAPSED, OPEN -> "exile_legends.delve.after.memory";
                };
                lines.add(Component.translatable(key, q.deadName, q.scarLine));
            }
            if ((fresh & DelveReadings.HOARD) != 0) {
                Component title = RealmData.heirloomTitle(interior.getServer(), q.prizeArtifact)
                        .<Component>map(Component::literal)
                        .orElseGet(() -> Component.translatable("exile_legends.delve.hoard.unnamed"));
                lines.add(Component.translatable("exile_legends.delve.hoard.recover", title));
            }
            if (claimed) {
                String result = q.hasPrize() ? "exile_legends.delve.quest.plundered" : "exile_legends.delve.quest.cleared";
                lines.add(Component.translatable(result, q.siteName));
            }
            data.markChanged();
            Cue.read(player, lines);
        }
        return claimed;
    }

    /**
     * Road {@code rest} ({@code goal talk dead -> deed DEAD_LAID}): sneaking with an empty hand, or interacting while
     * carrying the {@code undying|faithful} dialogue tag, lays the delve's risen dead to rest peacefully.
     */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level() instanceof ServerLevel interior) || !DelvePlots.inside(interior)
                || !eligible(interior, player)) return;
        CompoundTag data = event.getTarget().getPersistentData();
        if (!data.contains(DelveRising.TAG, Tag.TAG_INT_ARRAY)) return;
        int[] a = data.getIntArray(DelveRising.TAG);
        if (a.length != 2) return;
        boolean ritual = (player.isShiftKeyDown() && player.getMainHandItem().isEmpty())
                || CharacterTags.test(player, KINSHIP_GATE);
        if (!ritual) return;
        if (layToRest(interior, player, a[0])) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Completes road {@code rest}: pacifies risen mobs of {@code site}, marks rooms laid, records {@link Deed.Kind#DEAD_LAID}. */
    public static boolean layToRest(ServerLevel interior, ServerPlayer player, int site) {
        if (!eligible(interior, player)) return false;
        MinecraftServer server = interior.getServer();
        DelveQuestData data = DelveQuestData.get(server);
        Optional<Quest> found = data.of(site);
        if (found.isEmpty() || !stillOpen(data, found.get(), day(server))) return false;
        Quest q = found.get();
        if (q.deadSlain()) return false;

        // Calmly lay every walking dead of this delve to rest.
        Optional<BlockPos> origin = DelvePlots.origin(server, site);
        if (origin.isPresent()) {
            BlockPos o = origin.get();
            AABB box = new AABB(o.getX(), o.getY(), o.getZ(),
                    o.getX() + DelveLayout.PLOT, o.getY() + DelveLayout.HEIGHT, o.getZ() + DelveLayout.PLOT);
            List<Mob> risen = interior.getEntitiesOfClass(Mob.class, box, m -> {
                CompoundTag t = m.getPersistentData();
                if (!t.contains(DelveRising.TAG, Tag.TAG_INT_ARRAY)) return false;
                int[] a = t.getIntArray(DelveRising.TAG);
                return a.length == 2 && a[0] == site;
            });
            for (Mob mob : risen) {
                interior.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 1.0, mob.getZ(), 10, 0.35, 0.5, 0.35, 0.02);
                mob.discard();
            }
        }
        DelveData.get(server).delve(site).ifPresent(p -> DelveRisings.get(server).layAll(site, p));

        q.burialSeen = true;
        q.road = Road.REST;
        q.deed = Deed.Kind.DEAD_LAID;
        evidence(server,player,q,true);
        data.markChanged();

        BlockPos at = player.blockPosition();
        ItemEntity drop = new ItemEntity(interior, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, DelveRising.key(site));
        drop.setDefaultPickUpDelay();
        interior.addFreshEntity(drop);
        interior.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9f, 0.85f);
        Cue.done(interior, at);
        Cue.read(player, List.of(Component.translatable("exile_legends.delve.quest.laid", q.deadName, q.siteName)));
        return true;
    }

    /** Called by {@link DelveRising} when one of a delve's risen dead falls in combat. */
    static void onDeadFell(ServerLevel interior, int site, @Nullable Entity killer) {
        MinecraftServer server = interior.getServer();
        Optional<DelvePlanned> planned = DelveData.get(server).delve(site);
        if (planned.isEmpty()) return;
        if (!DelveRisings.get(server).isCleared(site, planned.get())) return;
        DelveQuestData data = DelveQuestData.get(server);
        Optional<Quest> found = data.of(site);
        if (found.isEmpty() || !stillOpen(data, found.get(), day(server))) return;
        Quest q = found.get();
        q.deadSlain = true;
        data.markChanged();
        if (!q.hasPrize() && killer instanceof ServerPlayer sp) {
            plunder(interior, sp, site);
        }
    }

    /** Completes road {@code plunder}: records {@link Deed.Kind#SITE_PLUNDERED} once the dead are slain and hoard taken. */
    public static boolean plunder(ServerLevel interior, ServerPlayer player, int site) {
        if (!eligible(interior, player) || !DelvePlots.inside(interior)) return false;
        var data = DelveQuestData.get(interior.getServer());
        Quest q = data.of(site).orElse(null);
        if (q == null || !stillOpen(data, q, day(interior.getServer())) || !q.deadSlain()) return false;
        return DelvePlots.at(interior, player.blockPosition())
                .filter(in -> in.site() == site)
                .map(in -> stepRoom(interior, player, q, in.room())).orElse(false);
    }

    private static int firstRoom(Delve delve, Room.Kind kind) {
        return delve.rooms(kind).stream().mapToInt(Room::id).findFirst().orElse(-1);
    }

    private static String lineFor(DelvePlanned planned, long eventId, String fallback) {
        String s = planned.lines().get(eventId);
        return s != null && !s.isBlank() ? s.strip() : fallback;
    }

    private static String woundText(Delve.Wound wound) {
        return switch (wound) {
            case BURNT -> "the burning";
            case RAVAGED -> "the sack";
            case ABANDONED -> "the abandonment";
            case CLEARED -> "the clearing";
            case PLAGUE -> "the plague";
            case FLOOD -> "the flood";
            case STARFALL -> "the starfall";
        };
    }

    private static String titleCase(String raw) {
        String low = raw.toLowerCase(Locale.ROOT).replace('_', ' ');
        return low.isEmpty() ? low : Character.toUpperCase(low.charAt(0)) + low.substring(1);
    }
}
