package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.commission.PhotoSubjects;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Towns;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Rare-creature bounties on the reeve's board (#1177, Terraria's rare creatures and Thorium's tracker). Each day a town
 * with a reeve posts a bounty, up to {@link #MAX}, on each kind of dangerous beast ({@link #QUARRY}) seen within
 * {@link #RANGE} blocks of it, while its treasury can cover every bounty standing; the bounty is worth the beast's
 * health ({@link #copper}). Proof pays it from the treasury (coins move, none are made) and warms the town to the hunter:
 * a kill within twice the range, or the beast brought to the board alive in a jar or cage (use its poster again); a
 * photograph of its kind handed in the same way pays half ({@link #handIn}). The
 * Hunting perk Bounty ({@link #PERK}) shows every bounty on the board (others see the first), and taking one on puts
 * where its beast was last seen on the compass bar.
 */
public final class Bounties implements TownEvents.Listener {
    public static final Bounties INSTANCE = new Bounties();
    /** Hunting's Bounty: every bounty on the board, and the quarry's last sighting on the compass bar. */
    public static final String PERK = "hunting.bounty";
    /** The beasts a town posts bounties on: the Apex perk's dangerous animals. */
    public static final TagKey<EntityType<?>> QUARRY =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "hunt/predators"));
    public static final int MAX = 3;
    /** Bounties shown to a hunter without the perk. */
    public static final int SHOWN = 1;
    /** How far from the town's centre a beast is seen for a bounty; a kill counts within twice this. */
    public static final int RANGE = SettlementData.TOWN_RADIUS * 2;
    public static final long MIN_COPPER = 60, MAX_COPPER = 400;
    public static final double COPPER_PER_HEALTH = 4;
    /** How long a taken bounty's sighting stays on the compass bar: twenty minutes. */
    static final long LEAD_TICKS = 20L * 60 * 20;
    /** Bounty ids start so, apart from the reeve's asks on the same board. */
    static final String PREFIX = "bounty:";

    private Bounties() {}

    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> server = Towns.server();
        Optional<SettlementData.Town> town = server.flatMap(sv -> Towns.town(sv, s));
        if (town.isEmpty()) return;
        ReeveData data = ReeveData.get(server.get());
        long day = Towns.day(server.get());
        boolean keep = ReeveRules.hasReeve(s);
        if (data.bounties.removeIf(b -> b.town.equals(s.id) && (!keep || b.expired(day)))) data.setDirty();
        post(server.get(), town.get(), day);
    }

    /** What a beast of {@code maxHealth} is worth to the town, in copper. */
    public static long copper(double maxHealth) {
        return Math.max(MIN_COPPER, Math.min(MAX_COPPER, Math.round(maxHealth * COPPER_PER_HEALTH)));
    }

    /**
     * Posts bounties on the dangerous beasts in range of {@code town} that have none, while there is room and the
     * treasury covers them, and moves the sightings of standing ones. Returns the new bounties.
     */
    public static List<Bounty> post(MinecraftServer server, SettlementData.Town town, long day) {
        Settlement s = town.settlement;
        if (!ReeveRules.hasReeve(s)) return List.of();
        ReeveData data = ReeveData.get(server);
        List<Bounty> open = new ArrayList<>(data.bounties(s.id));
        Set<String> named = new HashSet<>();
        long owed = 0;
        for (Bounty b : open) {
            named.add(b.species);
            owed += b.copper;
        }
        ServerLevel level = Towns.level(server, town);
        List<Bounty> made = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(town.center).inflate(RANGE),
                x -> x.isAlive() && x.getType().is(QUARRY))) {
            String species = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            Optional<Bounty> standing = open.stream().filter(b -> b.species.equals(species)).findFirst();
            if (standing.isPresent()) {
                standing.get().seen = e.blockPosition();
                data.setDirty();
                continue;
            }
            long copper = copper(e.getMaxHealth());
            if (named.contains(species) || open.size() >= MAX || s.market.treasury() < owed + copper) continue;
            Bounty b = new Bounty(PREFIX + data.newId(), s.id, species, copper, day, day + ReeveRules.ASK_DAYS, e.blockPosition());
            open.add(b);
            made.add(b);
            named.add(species);
            owed += copper;
        }
        if (!made.isEmpty()) {
            data.bounties.addAll(made);
            data.setDirty();
        }
        return made;
    }

    static void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer hunter && !(hunter instanceof FakePlayer)
                && e.getEntity().level() instanceof ServerLevel level) {
            killed(level, e.getEntity(), hunter);
        }
    }

    /** {@code hunter} killed {@code dead}: a bounty on its kind near a town is paid. False when none stood. */
    public static boolean killed(ServerLevel level, LivingEntity dead, ServerPlayer hunter) {
        MinecraftServer server = level.getServer();
        String species = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        String dim = level.dimension().location().toString();
        double reach = 2.0 * RANGE;
        for (Bounty b : List.copyOf(ReeveData.get(server).bounties)) {
            if (!b.species.equals(species)) continue;
            Optional<SettlementData.Town> town = Towns.town(server, b.town);
            if (town.isPresent() && town.get().dimension.equals(dim)
                    && town.get().center.distSqr(dead.blockPosition()) <= reach * reach) {
                pay(server, town.get(), b, hunter);
                return true;
            }
        }
        return false;
    }

    /** The bounty is proven by {@code hunter}: paid in full from the treasury, the town warmed to them, and taken down. */
    static void pay(MinecraftServer server, SettlementData.Town town, Bounty b, ServerPlayer hunter) {
        pay(server, town, b, hunter, b.copper);
    }

    /** As {@link #pay(MinecraftServer, SettlementData.Town, Bounty, ServerPlayer)}, for {@code owed} copper. */
    static void pay(MinecraftServer server, SettlementData.Town town, Bounty b, ServerPlayer hunter, long owed) {
        Settlement s = town.settlement;
        long paid = Math.min(owed, s.market.treasury());
        if (paid > 0) {
            s.market.addTreasury(-paid);
            Purse.add(hunter, paid);
        }
        for (Townsperson p : s.people) p.feel(Characters.id(hunter), Relationship.Event.WORK_ORDER_DONE);
        ReeveData data = ReeveData.get(server);
        data.bounties.remove(b);
        data.met.add(Ask.objective(b.id));
        data.setDirty();
        SettlementData.get(server).setDirty();
        Cue.read(hunter, List.of(Component.translatable("exile_legends.bounty.paid", paid, name(b), s.name)));
    }

    /** A bounty's card picked at the board: sneak-picked, the beast is handed in alive; else it is taken on. */
    static void pick(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, String id, boolean deliver) {
        ReeveData data = ReeveData.get(level.getServer());
        Bounty b = data.bounties(town.settlement.id).stream().filter(x -> x.id.equals(id)).findFirst().orElse(null);
        if (b == null) return;
        if (deliver) {
            if (handIn(level, pos, player, town, b)) Cue.done(level, pos);
            else Cue.no(player, pos, Why.MISSING);
            return;
        }
        if (b.takers.add(Characters.id(player))) {
            data.setDirty();
            Cue.took(level, pos);
        }
        if (b.seen != null && ExileSkills.has(player, PERK)) NavigationPerks.lead(player, b.seen, LEAD_TICKS);
    }

    /**
     * Proof handed in at the board: the first jar or cage {@code player} carries holding the bounty's beast (kept, the
     * container given back) pays in full; failing that, a photograph showing its kind ({@link PhotoSubjects}, an
     * Exposure print) is kept and pays half, the stealth road (#3137). Prints alone stand for the sketch: the pack has
     * no sketch item, and a print is the same proof by sight.
     */
    static boolean handIn(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, Bounty b) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!holds(level.registryAccess(), st, b.species)) continue;
            ItemStack empty = new ItemStack(st.getItem());
            st.shrink(1);
            if (!player.addItem(empty)) player.drop(empty, false);
            pay(level.getServer(), town, b, player);
            return true;
        }
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!PhotoSubjects.shows(st, b.species)) continue;
            st.shrink(1);
            pay(level.getServer(), town, b, player, printPay(b.copper));
            return true;
        }
        return false;
    }

    /** What a print of the beast pays: half the bounty, rounded down. */
    public static long printPay(long copper) {
        return copper / 2;
    }

    /**
     * Whether {@code stack} holds a live {@code species}: a container (not a spawn egg) whose creature component (its id
     * mentions a mob, an entity or a critter, as Supplementaries' jars and cages carry) names that kind.
     */
    static boolean holds(HolderLookup.Provider registries, ItemStack stack, String species) {
        if (stack.isEmpty() || stack.getItem() instanceof SpawnEggItem) return false;
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        for (Map.Entry<DataComponentType<?>, Optional<?>> part : stack.getComponentsPatch().entrySet()) {
            if (part.getValue().isEmpty()) continue;
            ResourceLocation type = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(part.getKey());
            String path = type == null ? "" : type.getPath();
            if (!path.contains("mob") && !path.contains("entity") && !path.contains("critter")) continue;
            Optional<Tag> nbt = encode(part.getKey(), part.getValue().get(), ops);
            if (nbt.isPresent() && mentions(nbt.get(), species)) return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static <T> Optional<Tag> encode(DataComponentType<T> type, Object value, RegistryOps<Tag> ops) {
        Codec<T> codec = type.codec();
        return codec == null ? Optional.empty() : codec.encodeStart(ops, (T) value).result();
    }

    private static boolean mentions(Tag tag, String id) {
        if (tag instanceof StringTag s) return s.getAsString().equals(id);
        if (tag instanceof CompoundTag c) return c.getAllKeys().stream().anyMatch(k -> mentions(c.get(k), id));
        if (tag instanceof ListTag l) return l.stream().anyMatch(t -> mentions(t, id));
        return false;
    }

    /** The board's bounty posters for {@code player}: the first, or every one with the perk. */
    static List<Poster> posters(ServerLevel level, Settlement s, ServerPlayer player, long today, long shift) {
        List<Bounty> open = ReeveData.get(level.getServer()).bounties(s.id);
        if (!ExileSkills.has(player, PERK)) open = open.subList(0, Math.min(SHOWN, open.size()));
        UUID me = Characters.id(player);
        List<Poster> out = new ArrayList<>();
        for (Bounty b : open) {
            boolean taken = b.takers.contains(me), ready = carries(player, b);
            out.add(new Poster(b.id, Poster.Kind.WANTED, name(b),
                    Component.translatable("exile_legends.poster.bounty", name(b), when(b, today, shift)), Component.empty(),
                    NoticeBoard.hint(taken, ready), icon(b), ItemStack.EMPTY, b.species, 0, b.copper, b.asAsk(null).stars(),
                    taken, ready));
        }
        return out;
    }

    /** The bounties {@code player} took on and that still stand, for the quest tracker. */
    static List<Asks.Held> held(ServerPlayer player) {
        MinecraftServer server = player.server;
        UUID me = Characters.id(player);
        ReeveData data = ReeveData.get(server);
        List<Asks.Held> out = new ArrayList<>();
        for (Bounty b : data.bounties) {
            if (!b.takers.contains(me)) continue;
            UUID reeve = data.reeve(b.town);
            Component giver = reeve == null ? Component.translatable("block.exile_legends.notice_board")
                    : Component.literal(FolkData.get(server).name(reeve));
            var town = SettlementData.get(server).town(b.town);
            String where = town.map(t -> t.settlement.name).orElse(null);
            out.add(NoticeBoard.handIn(new Asks.Held(b.asAsk(reeve), giver, where == null ? Component.empty() : Component.literal(where),
                    icon(b), carries(player, b)), town));
        }
        return out;
    }

    /** "within three days" or "before autumn", as the reeve's asks say it. */
    private static Component when(Bounty b, long day, long shift) {
        String dueSeason = ChronicleText.season(b.due + shift);
        return dueSeason.equals(ChronicleText.season(day + shift))
                ? Component.translatable("exile_legends.reeve.within", ReeveRules.words((int) Math.max(1, b.due - day)))
                : Component.translatable("exile_legends.reeve.before", Component.translatable("exile_legends.season." + dueSeason));
    }

    @Nullable
    private static EntityType<?> type(Bounty b) {
        ResourceLocation id = ResourceLocation.tryParse(b.species);
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    static Component name(Bounty b) {
        EntityType<?> type = type(b);
        return type == null ? Component.literal(b.species) : type.getDescription();
    }

    /** The beast's egg as the card's picture, or a bone when it has none. */
    static ItemStack icon(Bounty b) {
        EntityType<?> type = type(b);
        SpawnEggItem egg = type == null ? null : SpawnEggItem.byId(type);
        return new ItemStack(egg != null ? egg : Items.BONE);
    }

    static boolean carries(ServerPlayer player, Bounty b) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (holds(player.registryAccess(), inv.getItem(i), b.species)
                    || PhotoSubjects.shows(inv.getItem(i), b.species)) return true;
        }
        return false;
    }
}
