package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.ChatterLines;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Words;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What a townsperson says that tells the player something, folded into what is already there rather than added as
 * buttons (Ian, 2026-12-11: "simplify NPC menus ... don't just have dialogue for the sake of dialogue"):
 * <ul>
 *   <li>the <b>greeting</b> shows their regard for you, or their mood when it shows ({@link #greeting});</li>
 *   <li>a shop with nothing to trade says <b>why</b>: out of their product, no coin in the treasury to buy, no shop
 *       room of their own ({@link #whyEmpty}), in place of a bare "sold out";</li>
 *   <li>asking about the town names its real <b>shortages</b> and what their own trade lacks ({@link #shortages}, Exile
 *       Legends' town reply), the same goods the town's errands ask for.</li>
 * </ul>
 * Line counts are in {@link ChatterLines}, checked against the lang file by a unit test.
 */
public final class TownChatter {
    /** A shortage worth naming: met less than this share of the day's use. */
    static final double SHORT = 0.75;
    private static final String DIALOGUE_MEMORY = "exile_commons_dialogue";
    private static final ResourceLocation BLOOD_MOON_ADV = ResourceLocation.fromNamespaceAndPath("exile_core", "landfall/blood_moon");
    private static final ResourceLocation TURNING_ADV = ResourceLocation.fromNamespaceAndPath("exile_core", "landfall/turning");
    private static final ResourceLocation SMELTERY_ADV = ResourceLocation.fromNamespaceAndPath("exile_frontier", "tolling_ring/smeltery");
    private static final ResourceLocation CASTING_ADV = ResourceLocation.fromNamespaceAndPath("exile_frontier", "tolling_ring/casting");
    private static final ResourceLocation IRON_TOOL_ADV = ResourceLocation.fromNamespaceAndPath("exile_frontier", "tolling_ring/iron_tool");
    private static final ResourceLocation BELLBRONZE_INGOT = ResourceLocation.fromNamespaceAndPath("exile_frontier", "bellbronze_ingot");
    private static final TagKey<Item> BELLBRONZE_TAG = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/bellbronze"));

    private TownChatter() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) witnessEvents(e.getServer());
        });
    }

    /** When a player returns to a town after surviving their first Blood Moon, the nearest townsperson says so once. */
    static void witnessEvents(MinecraftServer server) {
        SettlementData data = SettlementData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || seen(player, "blood_moon") || !survivedBloodMoon(player)) continue;
            ServerLevel level = player.serverLevel();
            if (data.townAt(level, player.blockPosition()).isEmpty()) continue;
            TownspersonEntity speaker = level.getEntitiesOfClass(TownspersonEntity.class,
                            player.getBoundingBox().inflate(Words.EARSHOT), TownspersonEntity::isAlive).stream()
                    .min(Comparator.comparingDouble(t -> t.distanceToSqr(player)))
                    .orElse(null);
            if (speaker == null) continue;
            markSeen(player, "blood_moon");
            Words.say(speaker, Component.translatable("exile_commons.talk.blood_moon"));
        }
    }

    /**
     * One-off and contextual progression greetings from the dialogue script (#3320): Blood Moon witness fallback,
     * miller after the first water wheel, beekeeper beside a town apiary before the Thrummother falls, and smith
     * lines for bellbronze or smeltery iron.
     */
    public static Optional<Component> scriptGreeting(ServerLevel level, TownspersonEntity e, ServerPlayer player) {
        if (!seen(player, "blood_moon") && survivedBloodMoon(player)) {
            markSeen(player, "blood_moon");
            return Optional.of(Component.translatable("exile_commons.talk.blood_moon"));
        }
        Optional<Townsperson> person = e.talkPerson(level);
        Optional<SettlementData.Town> town = TownShop.townOf(level, e.getUUID())
                .or(() -> SettlementData.get(level.getServer()).townAt(level, e.blockPosition()));
        if (person.isEmpty() || town.isEmpty()) return Optional.empty();
        Townsperson p = person.get();
        SettlementData.Town t = town.get();
        if (isMiller(t, p) && !seen(player, "miller_wheel") && hasAdvancement(player, TURNING_ADV)) {
            markSeen(player, "miller_wheel");
            return Optional.of(Component.translatable("exile_commons.greet.miller.water_wheel"));
        }
        if (isBeekeeper(t, p) && t.settlement.rooms.getOrDefault(RoomType.APIARY, 0) > 0
                && !SettlementData.get(level.getServer()).hasFlag("killed/exile_frontier:thrummother")
                && !SpecialistArrivals.flag(level, "boss/thrummother")
                && !seen(player, "beekeeper_thrummother")) {
            markSeen(player, "beekeeper_thrummother");
            return Optional.of(Component.translatable("exile_commons.greet.beekeeper.thrummother"));
        }
        if (isSmith(t, p)) {
            if (holdsBellbronze(player.getMainHandItem()) || holdsBellbronze(player.getOffhandItem())) {
                return Optional.of(Component.translatable("exile_commons.greet.smith.bellbronze"));
            }
            if (!seen(player, "smith_smeltery_iron") && hasSmelteryIron(player, t)) {
                markSeen(player, "smith_smeltery_iron");
                return Optional.of(Component.translatable("exile_commons.greet.smith.smeltery_iron"));
            }
        }
        return Optional.empty();
    }

    private static boolean survivedBloodMoon(ServerPlayer player) {
        return hasAdvancement(player, BLOOD_MOON_ADV)
                || player.getPersistentData().getCompound("exile_niche").getBoolean("blood_moon_survived");
    }

    /** The kind of room this person works in, or null when they have none. */
    private static RoomType workroom(SettlementData.Town town, Townsperson p) {
        SettlementData.Town.PlacedRoom room = town.workrooms.get(p.id);
        return room == null ? null : RoomType.byId(room.type());
    }

    private static boolean isMiller(SettlementData.Town town, Townsperson p) {
        if ("miller".equals(p.profession)) return true;
        if (p.specialist != null && p.specialist.endsWith(":miller")) return true;
        if (workroom(town, p) == RoomType.GRISTMILL) return true;
        return "farmer".equals(p.profession) && town.settlement.features.contains("mill");
    }

    private static boolean isBeekeeper(SettlementData.Town town, Townsperson p) {
        if ("beekeeper".equals(p.profession) || "gardener".equals(p.profession) || "herbalist".equals(p.profession)) return true;
        if (p.specialist != null && (p.specialist.endsWith(":beekeeper")
                || "exile_frontier:herbalist".equals(p.specialist)
                || "exile_frontier:verdant".equals(p.specialist))) return true;
        return workroom(town, p) == RoomType.APIARY;
    }

    private static boolean isSmith(SettlementData.Town town, Townsperson p) {
        if ("smith".equals(p.profession) || "toolsmith".equals(p.profession)
                || "armorer".equals(p.profession) || "weaponsmith".equals(p.profession)) return true;
        if (p.specialist != null && ("exile_frontier:tinker_smith".equals(p.specialist)
                || p.specialist.endsWith(":smith") || p.specialist.endsWith("_smith"))) return true;
        RoomType room = workroom(town, p);
        return room == RoomType.SMITHY || room == RoomType.SMELTERY;
    }

    private static boolean holdsBellbronze(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.is(BELLBRONZE_TAG) || BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(BELLBRONZE_INGOT);
    }

    private static boolean hasSmelteryIron(ServerPlayer player, SettlementData.Town town) {
        boolean hasSmeltery = hasAdvancement(player, SMELTERY_ADV)
                || town.settlement.rooms.getOrDefault(RoomType.SMELTERY, 0) > 0;
        if (!hasSmeltery) return false;
        return hasAdvancement(player, IRON_TOOL_ADV)
                || hasAdvancement(player, CASTING_ADV)
                || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(Items.IRON_INGOT)) > 0
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(Items.IRON_INGOT)) > 0
                || player.getMainHandItem().is(Items.IRON_INGOT)
                || player.getOffhandItem().is(Items.IRON_INGOT);
    }

    private static boolean hasAdvancement(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder holder = player.server.getAdvancements().get(id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static boolean seen(ServerPlayer player, String key) {
        return memory(player, false).getBoolean(key);
    }

    private static void markSeen(ServerPlayer player, String key) {
        memory(player, true).putBoolean(key, true);
    }

    private static CompoundTag memory(ServerPlayer player, boolean make) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag all = kept.getCompound(DIALOGUE_MEMORY);
        String who = Characters.id(player).toString();
        CompoundTag mine = all.getCompound(who);
        if (make) {
            all.put(who, mine);
            kept.put(DIALOGUE_MEMORY, all);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        }
        return mine;
    }

    /** Why {@code p}'s shop has nothing to trade: their goods, the treasury, their shop room. */
    static Component whyEmpty(SettlementData.Town town, Townsperson p, RandomSource random) {
        Settlement s = town.settlement;
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job == null) return pick("business.wares", ChatterLines.BUSINESS_LINES, random);   // a specialist's wares
        MutableComponent out = pick("business.stock.out", ChatterLines.BUSINESS_LINES, random, good(job.product()));
        if (!job.inputs().isEmpty()) {
            boolean broke = DailyTick.goods.get(job.product()).map(Commodity::baseValue)
                    .map(v -> s.market.treasury() < 4L * v).orElse(false);
            if (broke) out.append(" ").append(pick("business.coin.short", ChatterLines.BUSINESS_LINES, random));
        }
        if (!town.workrooms.containsKey(p.id)) out.append(" ").append(pick("business.room.none", ChatterLines.BUSINESS_LINES, random));
        return out;
    }

    /**
     * The town's two worst shortages ({@link TownWants#shortages}) and the first that {@code p}'s trade uses, as they
     * say it; empty when the town lacks nothing.
     */
    public static Optional<Component> shortages(Settlement s, Townsperson p, RandomSource random) {
        List<Errand.Shortage> short_ = TownWants.shortages(s, DailyTick.goods, SHORT);
        if (short_.isEmpty()) return Optional.empty();
        MutableComponent out = pick("needs.town", ChatterLines.NEEDS_LINES, random, good(short_.get(0).good()));
        if (short_.size() > 1) out.append(" ").append(pick("needs.also", ChatterLines.NEEDS_LINES, random, good(short_.get(1).good())));
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job != null) {
            for (Errand.Shortage sh : short_) {
                if (job.inputs().containsKey(sh.good())) {
                    out.append(" ").append(pick("needs.mine", ChatterLines.NEEDS_LINES, random, good(sh.good())));
                    break;
                }
            }
        }
        return Optional.of(out);
    }

    /**
     * An everyday greeting that tells you where you stand (2026-12-11): a stranger's hello on first meeting; their
     * regard when it is warmer or colder than neutral; else their mood when it shows; else a plain hello.
     */
    static Component greeting(ServerLevel level, TownspersonEntity e, ServerPlayer player) {
        RandomSource random = e.getRandom();
        Optional<Townsperson> person = e.talkPerson(level);
        if (person.isEmpty()) return plain(random);
        Townsperson p = person.get();
        UUID who = Characters.id(player);
        if (!p.relationships.containsKey(who)) return pick("greet.stranger", ChatterLines.GREET_LINES, random);
        Regard.Level regard = Regard.level(p.relationship(who));
        if (regard != Regard.Level.NEUTRAL) {
            return pick("greet.regard." + regard.name().toLowerCase(Locale.ROOT), ChatterLines.GREET_LINES, random);
        }
        Mood.Band band = Mood.band(p.needs.mood());
        if (band != Mood.Band.CONTENT) return pick("greet.mood." + band.name().toLowerCase(Locale.ROOT), ChatterLines.GREET_LINES, random);
        return plain(random);
    }

    private static Component plain(RandomSource random) {
        return Component.translatable("exile_commons.talk.greet." + (1 + random.nextInt(TownTalk.GREETINGS)));
    }

    static MutableComponent pick(String what, int lines, RandomSource random, Object... args) {
        return Component.translatable("exile_commons.topic." + what + "." + (1 + random.nextInt(lines)), args);
    }

    private static Component good(String good) {
        return Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
    }
}
