package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Towns;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Great hunts on the reeve's board (#1472; Ian, 2026-12-01: "Bounties only"): a monster whose anchor spawns it once
 * and never again is hunted again through its bounty. Each kind is one data file
 * ({@code data/<namespace>/exile/hunts/<name>.json}): the species, the act it opens at, the biomes and rings it lives
 * in, and its purse. A town with a reeve posts every hunt the reader's act has opened. Taking the card finds a place
 * for the quarry in its own biome and ring (the nearest to the town, never right beside it) and puts it in the
 * atlas. When the hunter comes near, a fresh one is spawned there (as upstream's SlayQuest spawns its target),
 * and its death pays the purse to whoever took the hunt, whoever struck the last blow. A hunt can be taken again
 * {@link #REST_DAYS} days after it was paid. A hunt not finished in {@link #HUNT_DAYS} days lapses.
 *
 * <p>The purse is new coin, like a monster's own drop of money by worth: a hunt is never withheld because a town is
 * poor (DESIGN-CALLS § Great hunts). The town still warms to the hunter.
 */
public final class GreatHunts extends SimpleJsonResourceReloadListener {
    public static final String FOLDER = "exile/hunts";
    // Before INSTANCE: the constructor hands GSON to the reload listener.
    private static final Gson GSON = new GsonBuilder().create();
    public static final GreatHunts INSTANCE = new GreatHunts();
    /** Hunt card ids start so, apart from the other cards on the same board. */
    static final String PREFIX = "hunt:";
    /** The mark a hunt's quarry carries in its persistent data: the standing hunt's key. */
    public static final String MARK = "exile_great_hunt";
    /** A purse where the data names none: this much copper for each act of the hunt. */
    public static final long COPPER_PER_ACT = 800;
    /** Days a taken hunt stands, and days before a paid hunt can be taken again. */
    public static final int HUNT_DAYS = 10, REST_DAYS = 3;
    /** The quarry is spawned when its hunter comes this near its place, in blocks. */
    public static final int SPAWN_RANGE = 64;
    /** The search for a place: no nearer the town than this, out to this far, in steps, at this many bearings. */
    static final int NEAREST = 256, FARTHEST = 6144, STEP = 128, BEARINGS = 16;

    private static volatile Map<ResourceLocation, Hunt> hunts = Map.of();

    /**
     * One kind of hunt.
     *
     * @param species   the quarry's entity type
     * @param act       the act it opens at; a reader short of it sees no card
     * @param biomes    where the quarry lives: a biome tag ("#namespace:path") or one biome id
     * @param rings     the globe rings it may be placed in (Exile Wilderness' names); empty for any, and for a
     *                  dimension with no rings
     * @param dimension the dimension it lives in, when not the board's own
     * @param copper    its purse; 0 for {@link #COPPER_PER_ACT} an act
     */
    public record Hunt(ResourceLocation species, int act, String biomes, List<String> rings,
                       Optional<ResourceLocation> dimension, long copper) {
        static final Codec<Hunt> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("species").forGetter(Hunt::species),
                Codec.INT.fieldOf("act").forGetter(Hunt::act),
                Codec.STRING.fieldOf("biomes").forGetter(Hunt::biomes),
                Codec.STRING.listOf().optionalFieldOf("rings", List.of()).forGetter(Hunt::rings),
                ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(Hunt::dimension),
                Codec.LONG.optionalFieldOf("copper", 0L).forGetter(Hunt::copper)
        ).apply(i, Hunt::new));

        public long purse() {
            return copper > 0 ? copper : COPPER_PER_ACT * Math.max(1, act);
        }

        boolean livesIn(Holder<Biome> biome) {
            if (biomes.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(biomes.substring(1));
                return tag != null && biome.is(TagKey.create(Registries.BIOME, tag));
            }
            ResourceLocation id = ResourceLocation.tryParse(biomes);
            return id != null && biome.is(id);
        }

        @Nullable
        EntityType<?> type() {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(species).orElse(null);
        }
    }

    /** A hunt someone has taken: where its quarry is to be found, and the quarry once it is spawned. */
    public static final class Standing {
        public final ResourceLocation hunt;
        public final UUID hunter, town;
        public final String dimension;
        public final long taken;
        public BlockPos place;
        @Nullable public UUID quarry;
        // Zero on legacy or independent hunts. Only the accepting reeve can bind a writ.
        int writ;
        boolean marked(UUID actual) { return actual!=null && actual.equals(quarry); }

        Standing(ResourceLocation hunt, UUID hunter, UUID town, String dimension, BlockPos place, long taken) {
            this.hunt = hunt;
            this.hunter = hunter;
            this.town = town;
            this.dimension = dimension;
            this.place = place;
            this.taken = taken;
        }

        String key() {
            return key(hunter, hunt);
        }

        static String key(UUID hunter, ResourceLocation hunt) {
            return hunter + "|" + hunt;
        }
    }

    /** The hunts standing, the day each hunter was last paid for each kind, and purses owed to hunters who were away. */
    public static final class Book extends SavedData {
        private static final String NAME = "exile_legends_great_hunts";
        final Map<String, Standing> standing = new HashMap<>();
        final Map<String, Long> paid = new HashMap<>();
        final Map<UUID, Long> owed = new HashMap<>();

        public static Book get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Book::new, Book::load, null), NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Standing s : standing.values()) {
                CompoundTag t = new CompoundTag();
                t.putString("hunt", s.hunt.toString());
                t.putUUID("hunter", s.hunter);
                t.putUUID("town", s.town);
                t.putString("dimension", s.dimension);
                t.putLong("place", s.place.asLong());
                t.putLong("taken", s.taken);
                if (s.quarry != null) t.putUUID("quarry", s.quarry);
                if(s.writ>0) t.putInt("writ",s.writ);
                list.add(t);
            }
            tag.put("standing", list);
            CompoundTag p = new CompoundTag();
            paid.forEach(p::putLong);
            tag.put("paid", p);
            CompoundTag o = new CompoundTag();
            owed.forEach((who, copper) -> o.putLong(who.toString(), copper));
            tag.put("owed", o);
            return tag;
        }

        static Book load(CompoundTag tag, HolderLookup.Provider registries) {
            Book b = new Book();
            for (Tag raw : tag.getList("standing", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) raw;
                ResourceLocation hunt = ResourceLocation.tryParse(t.getString("hunt"));
                if (hunt == null) continue;
                Standing s = new Standing(hunt, t.getUUID("hunter"), t.getUUID("town"), t.getString("dimension"),
                        BlockPos.of(t.getLong("place")), t.getLong("taken"));
                if (t.hasUUID("quarry")) s.quarry = t.getUUID("quarry");
                s.writ=t.getInt("writ");
                b.standing.put(s.key(), s);
            }
            CompoundTag p = tag.getCompound("paid");
            for (String k : p.getAllKeys()) b.paid.put(k, p.getLong(k));
            CompoundTag o = tag.getCompound("owed");
            for (String k : o.getAllKeys()) b.owed.put(UUID.fromString(k), o.getLong(k));
            return b;
        }
    }

    private GreatHunts() {
        super(GSON, FOLDER);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Hunt> next = new HashMap<>();
        files.forEach((id, json) -> Hunt.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(err -> ExileLegends.LOG.warn("Bad hunt {}: {}", id, err))
                .ifPresent(h -> next.put(id, h)));
        hunts = Map.copyOf(next);
    }

    /** Every kind of hunt in play whose species this game has, lowest act first. */
    public static List<Map.Entry<ResourceLocation, Hunt>> all() {
        List<Map.Entry<ResourceLocation, Hunt>> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Hunt> e : hunts.entrySet()) if (e.getValue().type() != null) out.add(e);
        out.sort(Comparator.<Map.Entry<ResourceLocation, Hunt>>comparingInt(e -> e.getValue().act())
                .thenComparing(e -> e.getKey().toString()));
        return out;
    }

    /** Every hunt the data named, whether or not its species is in this game. */
    public static Map<ResourceLocation, Hunt> loaded() {
        return hunts;
    }

    /** Sets the hunts in play, for GameTests; a reload puts the data's back. */
    public static void set(Map<ResourceLocation, Hunt> all) {
        hunts = Map.copyOf(all);
    }

    // ---- The board -------------------------------------------------------------------------------------------

    /** The board's hunt cards for {@code player}: every hunt their act has opened that they are not resting from. */
    static List<Poster> posters(ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        Book book = Book.get(level.getServer());
        UUID me = Characters.id(player);
        long today = Towns.day(level.getServer());
        int act = Acts.of(player);
        List<Poster> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Hunt> e : all()) {
            Hunt h = e.getValue();
            if (h.act() > act) continue;
            String key = Standing.key(me, e.getKey());
            boolean taken = book.standing.containsKey(key);
            if (!taken && resting(book, key, today)) continue;
            var card=taken?null:SettlementData.huntCard(town,me,today,h.act());
            var body=Component.translatable("exile_legends.poster.great_hunt",name(h));
            if(card!=null) body=Component.literal(card.quote());
            out.add(new Poster(PREFIX + e.getKey() + (card==null?"":card.stamp()), Poster.Kind.WANTED, name(h),
                    body, card==null?Component.empty():Component.literal("Act "+card.act()+" · Writ"),
                    NoticeBoard.hint(taken, false), icon(h), ItemStack.EMPTY, h.species().toString(), 0, h.purse(), stars(h),
                    taken, false));
        }
        return out;
    }

    private static int stars(Hunt h) {
        return com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(
                com.cybersicilian.exile.rules.ask.Ask.Kind.HUNT, 0, h.purse(), HUNT_DAYS), com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT);
    }

    private static boolean resting(Book book, String key, long today) {
        Long paid = book.paid.get(key);
        return paid != null && today < paid + REST_DAYS;
    }

    /** Taking a hunt marks the quarry in its own dimension until the hunt ends. */
    static void pick(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, String cardId) {
        // A resource name cannot contain ~. The server recomputes all terms.
        String keyAndStamp=cardId.substring(PREFIX.length());
        ResourceLocation id = ResourceLocation.tryParse(keyAndStamp.split("~",2)[0]);
        Hunt h = id == null ? null : hunts.get(id);
        if (h == null || h.type() == null || h.act() > Acts.of(player)) return;
        MinecraftServer server = level.getServer();
        Book book = Book.get(server);
        UUID me = Characters.id(player);
        long today = Towns.day(server);
        String key = Standing.key(me, id);
        Standing s = book.standing.get(key);
        if (s == null) {
            if (resting(book, key, today)) return;
            var card=SettlementData.huntCard(town,me,today,h.act());
            if(!cardId.equals(PREFIX+id+(card==null?"":card.stamp()))) {
                player.displayClientMessage(Component.literal("Hunt terms changed. Read the card again."),true);
                return;
            }
            Optional<Standing> made = take(server, level, town, id, h, me, today);
            if (made.isEmpty()) {
                Cue.no(player, pos, Why.PLACE);
                return;
            }
            s = made.get();
            if(card!=null) {
                s.writ=SettlementData.get(server).attachHunt(s.town,me,today,h.act());
                if(s.writ!=card.serial()) return;
            }
            if(s.writ>0) player.displayClientMessage(Component.literal("Great Hunt #"+s.writ+
                (h.act()<4?" · Act below IV. The nuisance schedule pays half.":" · Land the final blow for full pay.")),false);
            book.standing.put(key, s);
            book.setDirty();
            Cue.took(level, pos);
        }
    }

    /** A new standing hunt for {@code hunter}, its quarry's place found; empty when no place for it lies in reach. */
    static Optional<Standing> take(MinecraftServer server, ServerLevel board, SettlementData.Town town, ResourceLocation id,
                                   Hunt h, UUID hunter, long today) {
        ServerLevel where = h.dimension().map(d -> server.getLevel(ResourceKey.create(Registries.DIMENSION, d))).orElse(board);
        if (where == null) return Optional.empty();
        BlockPos from = where == board ? town.center : new BlockPos(0, where.getSeaLevel(), 0);
        long seed = server.overworld().getSeed() ^ hunter.getLeastSignificantBits() ^ today * 0x9E3779B97F4A7C15L ^ id.hashCode();
        return place(where, h, from, seed).map(p -> new Standing(id, hunter, town.settlement.id,
                where.dimension().location().toString(), p, today));
    }

    /**
     * The nearest place for the quarry round {@code from}: rings of bearings going outward, each read from the
     * generator's biomes (no chunk is loaded), the first whose biome is the quarry's and whose globe ring is one of
     * its rings. {@code seed} turns the bearings, so two hunts from one town don't share a place.
     */
    static Optional<BlockPos> place(ServerLevel level, Hunt h, BlockPos from, long seed) {
        double turn = Math.floorMod(seed, 360L) * Math.PI / 180.0;
        int[] heights = {level.getSeaLevel(), level.getSeaLevel() + 96, level.getSeaLevel() + 192};
        for (int r = NEAREST; r <= FARTHEST; r += STEP) {
            for (int b = 0; b < BEARINGS; b++) {
                double a = turn + b * 2 * Math.PI / BEARINGS;
                int x = from.getX() + (int) Math.round(Math.cos(a) * r), z = from.getZ() + (int) Math.round(Math.sin(a) * r);
                if (!level.getWorldBorder().isWithinBounds(x, z)) continue;
                for (int y : heights) {
                    if (!h.livesIn(level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2))) continue;
                    BlockPos at = new BlockPos(x, y, z);
                    if (!h.rings().isEmpty() && !h.rings().contains(String.valueOf(ExileServices.ring(level, at)))) continue;
                    return Optional.of(at);
                }
            }
        }
        return Optional.empty();
    }

    /** The hunts {@code player} has taken, for the quest tracker. */
    static List<Asks.Held> held(ServerPlayer player) {
        MinecraftServer server = player.server;
        UUID me = Characters.id(player);
        ReeveData reeves = ReeveData.get(server);
        List<Asks.Held> out = new ArrayList<>();
        for (Standing s : Book.get(server).standing.values()) {
            Hunt h = hunts.get(s.hunt);
            if (!s.hunter.equals(me) || h == null) continue;
            UUID reeve = reeves.reeve(s.town);
            Component giver = reeve == null ? Component.translatable("block.exile_legends.notice_board")
                    : Component.literal(FolkData.get(server).name(reeve));
            String where = SettlementData.get(server).town(s.town).map(t -> t.settlement.name).orElse(null);
            var kind = com.cybersicilian.exile.rules.ask.Ask.Kind.HUNT;
            out.add(new Asks.Held(new com.cybersicilian.exile.rules.ask.Ask(kind, PREFIX + s.key(), reeve, s.town,
                    h.species().toString(), 1, 0, Long.MAX_VALUE, stars(h)), giver,
                    where == null ? Component.empty() : Component.literal(where), icon(h), false)
                    .at(s.dimension, s.place.getX(), s.place.getZ(), name(h), QuestPins.Rank.TRAVEL));
        }
        return out;
    }

    // ---- The quarry ------------------------------------------------------------------------------------------

    /** Once a second: quarries are spawned for hunters come near, lapsed hunts are struck off, owed purses are paid. */
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 20 != 0) return;
        Book book = Book.get(server);
        if (book.standing.isEmpty() && book.owed.isEmpty()) return;
        long today = Towns.day(server);
        if (book.standing.values().removeIf(s -> today > s.taken + HUNT_DAYS || !hunts.containsKey(s.hunt))) book.setDirty();
        for (Standing s : book.standing.values()) {
            if (s.quarry != null) continue;
            ServerPlayer hunter = Characters.awake(server, s.hunter);
            if (hunter == null || !hunter.level().dimension().location().toString().equals(s.dimension)) continue;
            double dx = hunter.getX() - s.place.getX(), dz = hunter.getZ() - s.place.getZ();
            if (dx * dx + dz * dz > SPAWN_RANGE * SPAWN_RANGE) continue;
            spawn(hunter.serverLevel(), s, hunts.get(s.hunt)).ifPresent(quarry -> {
                s.quarry = quarry.getUUID();
                s.place = quarry.blockPosition();
                book.setDirty();
            });
        }
        if (!book.owed.isEmpty()) {
            book.owed.entrySet().removeIf(o -> {
                ServerPlayer hunter = Characters.awake(server, o.getKey());
                if (hunter == null) return false;
                Purse.add(hunter, o.getValue());
                book.setDirty();
                return true;
            });
        }
    }

    /**
     * A fresh quarry at the hunt's place, on the ground under the open sky there, marked as this hunt's and kept from
     * despawning; empty while the place is not loaded or the kind cannot be made.
     */
    static Optional<Entity> spawn(ServerLevel level, Standing s, Hunt h) {
        EntityType<?> type = h.type();
        if (type == null || !level.hasChunkAt(s.place)) return Optional.empty();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.place.getX(), s.place.getZ());
        BlockPos at = new BlockPos(s.place.getX(), y, s.place.getZ());
        Entity quarry = type.create(level);
        if (quarry == null) return Optional.empty();
        quarry.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        if (quarry instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            mob.setPersistenceRequired();
        }
        quarry.getPersistentData().putString(MARK, s.key());
        if (!level.addFreshEntity(quarry)) return Optional.empty();
        return Optional.of(quarry);
    }

    static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level() instanceof ServerLevel level && dead.getPersistentData().contains(MARK)) {
            var key=dead.getPersistentData().getString(MARK);
            var s=Book.get(level.getServer()).standing.get(key);
            if(s!=null && s.writ==0 && s.marked(dead.getUUID())) fell(level.getServer(),key);
        }
    }

    /** A bonded hunt needs the actual death, after any revival or cancelled death.
     * The loot event still proves death if another listener suppresses the drops. */
    static void bondedKill(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        var dead=event.getEntity();
        if(!(dead.level() instanceof ServerLevel level) || !dead.getPersistentData().contains(MARK)) return;
        var server=level.getServer();
        String key=dead.getPersistentData().getString(MARK);
        var s=Book.get(server).standing.get(key);
        if(s==null || s.writ<=0 || !s.marked(dead.getUUID())) return;
        long today=Towns.day(server);
        boolean struck=event.getSource().getEntity() instanceof ServerPlayer player &&
            Characters.created(player) && s.hunter.equals(Characters.id(player));
        if(fell(server,key) && today<=s.taken+HUNT_DAYS &&
                SettlementData.get(server).witnessedHunt(s.town,s.hunter,s.writ,s.taken,today,struck)) {
            var hunter=Characters.awake(server,s.hunter);
            if(hunter!=null) hunter.displayClientMessage(Component.literal(
                "Writ #"+s.writ+" · Proof ready. File at the issuing town in Portfolio → Positions."),false);
        }
    }

    /**
     * The quarry of the standing hunt {@code key} is dead: its hunter is paid the purse (kept for them if they are
     * away), the town that posted it warms to them, and the hunt rests. False when no such hunt stood.
     */
    public static boolean fell(MinecraftServer server, String key) {
        Book book = Book.get(server);
        Standing s = book.standing.remove(key);
        Hunt h = s == null ? null : hunts.get(s.hunt);
        if (h == null) return false;
        long purse = h.purse();
        book.paid.put(key, Towns.day(server));
        ServerPlayer hunter = Characters.awake(server, s.hunter);
        if (hunter != null) {
            Purse.add(hunter, purse);
            Cue.read(hunter, List.of(Component.translatable("exile_legends.hunt.paid", purse, name(h))));
        } else {
            book.owed.merge(s.hunter, purse, Long::sum);
        }
        Towns.town(server, s.town).ifPresent(town -> {
            for (Townsperson p : town.settlement.people) p.feel(s.hunter, Relationship.Event.WORK_ORDER_DONE);
            SettlementData.get(server).setDirty();
        });
        ReeveData data = ReeveData.get(server);
        data.met.add(Ask.objective(PREFIX + s.hunt));
        data.setDirty();
        book.setDirty();
        return true;
    }

    static Component name(Hunt h) {
        EntityType<?> type = h.type();
        return type == null ? Component.literal(h.species().toString()) : type.getDescription();
    }

    /** The quarry's egg as the card's picture, or a bone when it has none. */
    static ItemStack icon(Hunt h) {
        EntityType<?> type = h.type();
        SpawnEggItem egg = type == null ? null : SpawnEggItem.byId(type);
        return new ItemStack(egg != null ? egg : Items.BONE);
    }
}
