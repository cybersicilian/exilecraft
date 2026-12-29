package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.Past;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.dead.DeadData;
import com.cybersicilian.exile_legends.dead.DeadRules;
import com.cybersicilian.exile_legends.dead.Departed;
import com.cybersicilian.exile_legends.realm.RealmData;
import com.cybersicilian.exile_legends.reeve.ReeveData;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The townsfolk glue: gives every Commons townsperson a {@link Folk}, runs {@link FolkRules#day} after Commons'
 * daily step, feeds traits, memories and ties into Commons' mood through {@code MoodModifiers}, and handles
 * talking to and giving gifts to a townsperson's entity (an entity whose UUID is a townsperson's id).
 */
public final class FolkHooks implements TownEvents.Listener {
    public static final FolkHooks INSTANCE = new FolkHooks();
    /** Where the death being reported happened, while {@link TownEvents#died} runs (null: at the town hall). */
    @Nullable
    public static BlockPos deathPos;

    /** On a body: how many times its person had taken the road when it was made ({@link Folk#moves}). */
    private static final String MOVES = "exile_legends:moves";

    private FolkHooks() {}

    /** Commons' mood hook: Legends' offset for one person (0 off-server or for someone Legends doesn't know). */
    public static double moodOffset(Settlement s, Townsperson p) {
        Optional<MinecraftServer> server = Towns.server();
        if (server.isEmpty()) return 0;
        Folk f = FolkData.get(server.get()).folk.get(p.id);
        if (f == null) return 0;
        Set<UUID> living = new HashSet<>();
        s.people.forEach(o -> living.add(o.id));
        return FolkRules.moodOffset(f, FolkTraits.book(), p.needs, Towns.day(server.get()), living);
    }

    /** The person's folk record, made now if they have none (people who lived in town before Legends came). */
    public static Folk ensure(MinecraftServer server, Settlement s, Townsperson p) {
        FolkData data = FolkData.get(server);
        Folk f = data.folk.get(p.id);
        if (f == null) {
            TraitBook book = localBook(server, s);
            f = FolkRules.create(p.id, s.id, book, new Random(p.id.getMostSignificantBits()), drawnFemale(p));
            f.age = AgeHooks.arrival(s, p);
            assignPast(server, s, p, f, book);
            com.cybersicilian.exile_legends.tale.Kinships.arrive(server, s, p, f, book, Towns.day(server));
            data.folk.put(p.id, f);
            data.setDirty();
        } else if (!s.id.equals(f.town)) {
            f.town = s.id;
            data.setDirty();
        }
        return f;
    }

    private static void assignPast(MinecraftServer server, Settlement s, Townsperson p, Folk f, TraitBook book) {
        if (p.grownOn > 0 || p.isChild(s.day)) return;
        List<Site> sites = RealmData.sites(server);
        if (sites.isEmpty()) return;
        Past.pickFromAccounts(sites, RealmData.accounts(server), LandId.NONE,
                new Random(p.id.getLeastSignificantBits() ^ 0x7061_7374L)).ifPresent(facts -> {
            Optional<Site> origin = sites.stream().filter(st -> st.id().equals(facts.origin())).findFirst();
            Optional<SiteAccount> acc = RealmData.siteAccount(server, facts.origin().v());
            String originName = acc.map(SiteAccount::name).orElseGet(() -> origin
                    .map(st -> SiteNames.current(PeopleNames.peoples(), server.overworld().getSeed(), st))
                    .orElse(""));
            String detail = acc.flatMap(SiteAccount::house).orElse("");
            FolkRules.applyPast(f, book, facts, facts.line(originName, detail), Towns.day(server));
        });
    }

    /**
     * The trait book naming the town's newcomers in its globe ring's townsfolk (#1542): a Wake town's are Settlers,
     * an outlands town's mostly Starwatch and Artificer, as the land around them is named. No ring (another
     * dimension, no Exile Wilderness, a town not on the ledger yet) keeps the plain townsfolk.
     */
    static TraitBook localBook(MinecraftServer server, Settlement s) {
        String ring = Towns.town(server, s).map(t -> ExileServices.ring(Towns.level(server, t), t.center)).orElse(null);
        return FolkTraits.book().namedBy(FolkTraits.townsfolk(ring));
    }

    /** The sex Commons draws them as: a specialist's definition fixes it ({@code slim}, #454), else their id. */
    static boolean drawnFemale(Townsperson p) {
        return FolkRules.drawnFemale(p.id, specialist(p).flatMap(ResidentDefinition::slim));
    }

    private static Optional<ResidentDefinition> specialist(Townsperson p) {
        if (!p.isSpecialist()) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(p.specialist);
        return id == null ? Optional.empty() : Optional.ofNullable(ResidentDefinitions.get(id));
    }

    @Override
    public void arrived(Settlement s, Townsperson p) {
        Towns.server().ifPresent(server -> {
            Folk f = ensure(server, s, p);
            Towns.town(server, s).ifPresent(t -> Towns.chronicle(server, t, "townsperson_arrived",
                    Map.of("who", f.name, "town", s.name), List.of(p.id), false));
        });
    }

    /** A grown child sets out for a room of their own: they leave word, as anyone who goes does (#1720). */
    @Override
    public void setsOut(Settlement s, Townsperson p, Settlement to) {
        Towns.server().ifPresent(server -> {
            Folk f = ensure(server, s, p);
            long day = Towns.day(server);
            FolkRules.Thought why = p.livesAtHome(s.day) ? new FolkRules.Thought("letter.grown", "") : Breaks.why(f, p.needs, day);
            BreakHooks.letter(server, s, f, to.name, why, day);
            Towns.town(server, s).ifPresent(t -> Towns.chronicle(server, t, "townsfolk_moved_out",
                    Map.of("who", f.name, "town", s.name, "to", to.name), List.of(p.id), false));
        });
    }

    /** Moving between towns, not gone: they keep who they are for the town they come to. */
    @Override
    public void left(Settlement s, Townsperson p, String why) {
        if (!why.equals("migrated")) return;
        Towns.server().ifPresent(server -> {
            FolkData data = FolkData.get(server);
            Folk f = data.folk.get(p.id);
            if (f == null) return;
            f.town = null;
            data.setDirty();
        });
    }

    /** Someone took the road to another town: no town's until they arrive, and any body saved before this is stale. */
    public static void tookTheRoad(MinecraftServer server, UUID id) {
        FolkData data = FolkData.get(server);
        Folk f = data.folk.get(id);
        if (f == null) return;
        f.town = null;
        f.looming = null;
        f.breaking = null;
        f.moves++;
        data.setDirty();
    }

    /** They came in off the road to live here: the same person, with all they remember, and a new start. */
    public static void cameIn(MinecraftServer server, Settlement s, Townsperson p) {
        long day = Towns.day(server);
        Folk f = ensure(server, s, p);
        f.remember(new Memory("new_town", 5, day, 8, null, s.name), day);
        f.lastBlackDay = day;
        FolkData.get(server).setDirty();
    }

    /** The road took them and nobody knows where: forgotten. */
    public static void lost(MinecraftServer server, List<UUID> ids) {
        FolkData data = FolkData.get(server);
        if (data.folk.keySet().removeAll(ids)) data.setDirty();
    }

    /** They were cut down on the road: the town they left grieves. */
    public static void slain(MinecraftServer server, List<UUID> ids, UUID from) {
        FolkData data = FolkData.get(server);
        for (UUID id : ids) {
            Folk f = data.folk.remove(id);
            if (f != null) FolkRules.grieve(id, f.name, data.ofTown(from), Towns.day(server));
        }
        data.setDirty();
    }

    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> maybe = Towns.server();
        if (maybe.isEmpty()) return;
        MinecraftServer server = maybe.get();
        FolkData data = FolkData.get(server);
        Set<UUID> here = new HashSet<>();
        for (Townsperson p : s.people) {
            ensure(server, s, p);
            here.add(p.id);
        }
        // The dead are taken out when they die; those on the road or moving keep their record and have no town.
        FolkRules.forgetGone(data.folk, s.id, here);
        long day = Towns.day(server);
        Random r = new Random(s.id.getLeastSignificantBits() ^ day * 31);
        FolkRules.DayResult result = FolkRules.day(s, data.folk, FolkTraits.book(), DailyTick.professions, day, r,
                report.fedFraction(), BreakHooks.around(server, s));
        for (Townsperson p : s.people) { // turned away at the market today (#1905)
            Folk f = data.folk.get(p.id);
            if (f != null) FolkRules.marketDay(f, com.cybersicilian.exile_commons.economy.TownWants.content(s, p), day);
        }
        WordHooks.spread(server, s, data, day);   // word of players' deeds to kin and friends (§ Word gets around)
        data.letters.removeIf(l -> l.town().equals(s.id) && !l.posted(day));
        data.setDirty();
        Optional<SettlementData.Town> town = Towns.town(server, s);
        if (town.isEmpty()) return;
        for (FolkRules.TieFormed t : result.ties()) {
            String kind = switch (t.kind()) {
                case COUPLE -> "townsfolk_couple";
                case MENTOR -> "townsfolk_mentor";
                case RIVAL -> "townsfolk_rivals";
                default -> null;
            };
            if (kind != null) Towns.chronicle(server, town.get(), kind,
                    Map.of("a", data.name(t.a()), "b", data.name(t.b()), "town", s.name), List.of(t.a(), t.b()), false);
        }
        for (FolkRules.Black b : result.blackMoods()) {
            if (b.what() == FolkRules.BlackMood.QUARREL) {
                Towns.chronicle(server, town.get(), "townsfolk_quarrel",
                        Map.of("a", data.name(b.who()), "b", data.name(b.target()), "town", s.name),
                        List.of(b.who(), b.target()), false);
            } else if (b.what() == FolkRules.BlackMood.REFUSE) {
                // Nothing is said: the player finds out when this one turns away from them (onInteract).
            }
        }
        com.cybersicilian.exile_legends.tale.TaleHooks.day(server, town.get(), data, result, day);   // what grows out of it
        for (Breaks.Event b : result.breaks()) BreakHooks.happened(server, town.get(), b, day);
        WantHooks.day(server, town.get(), data, day);   // what each hopes for, and whose hope came today (#1899)
        AgeHooks.day(server, s, data, day);   // last: the dead of age leave the ledger (#1898)
    }

    // --- names ---

    /** Townsfolk carry their name from the moment they appear (shown when looked at, as vanilla does). */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) return;
        if (!(e.getEntity() instanceof com.cybersicilian.exile_commons.world.TownspersonEntity person)) return;
        MinecraftServer server = e.getLevel().getServer();
        if (server == null) return;
        Folk known = FolkData.get(server).folk.get(person.getUUID());
        if (known != null && known.moves > 0) {
            // A body from before they took the road, loading in the town they left: they live elsewhere now.
            if (e.loadedFromDisk() && person.getPersistentData().getInt(MOVES) < known.moves) {
                BreakHooks.freeBed(person);
                e.setCanceled(true);
                return;
            }
            person.getPersistentData().putInt(MOVES, known.moves);
        }
        Towns.find(server, person.getUUID()).ifPresent(found -> {
            Optional<ResidentDefinition> role = specialist(found.person());
            if (role.isEmpty() && person.hasCustomName()) return;
            Folk f = ensure(server, found.town().settlement, found.person());
            // A specialist living in a town keeps their role as a title (#454): "Mara Reed, the Mender".
            person.setCustomName(role.<Component>map(d -> Component.translatable("exile_legends.folk.titled", f.name,
                    Component.translatableWithFallback(d.name(), d.name()))).orElseGet(() -> Component.literal(f.name)));
            if (role.isEmpty()) person.setCustomNameVisible(false);
        });
    }

    // --- talking and gifts ---

    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        Entity target = e.getTarget();
        Optional<Towns.Found> found = Towns.find(server, target.getUUID());
        if (found.isEmpty()) return;
        Settlement s = found.get().town().settlement;
        Townsperson p = found.get().person();
        Folk f = ensure(server, s, p);
        long day = Towns.day(server);
        if (!target.hasCustomName()) {
            target.setCustomName(Component.literal(f.name));
            target.setCustomNameVisible(false);
        }
        UUID me = Characters.id(player);   // townsfolk know the character, not the account
        if (f.refuses(me, day)) {
            Cue.no(player, target, Why.TURNED);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.has(DataComponents.FOOD)
                && BreakHooks.headOff(server, found.get().town(), f, Breaks.How.FOOD, player, target, day)) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if (!stack.isEmpty() && (likes(f, stack) || com.cybersicilian.exile_legends.calendar.HarvestHome.giftable(server, found.get().town(), stack))) {
            Component what = stack.getHoverName();
            if (FolkRules.gift(f, me, what.getString(), day)) {
                p.feel(me, Relationship.Event.LIKED_GIFT, ExileSkills.bonus(player, "gift_giving.liking_gifts"));
                com.cybersicilian.exile_core.event.NicheActs.credit(player,
                        com.cybersicilian.exile_core.event.NicheActs.GIFT, null, 0);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                if (!BreakHooks.headOff(server, found.get().town(), f, Breaks.How.GIFT, player, target, day)) {
                    Cue.say(target, Component.translatable("exile_legends.folk.gift_thanks", what));
                }
                player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, target.getX(),
                        target.getEyeY() + 0.4, target.getZ(), 3, 0.3, 0.2, 0.3, 0);
                SettlementData.get(server).setDirty();
            } else {
                Cue.say(target, Component.translatable("exile_legends.folk.gift_enough"));
            }
            FolkData.get(server).setDirty();
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        // What they know you did and haven't said to you yet comes first; then what is on their mind.
        Cue.say(target, WordHooks.say(server, f, me, day)
                .orElseGet(() -> thought(FolkRules.onMind(f, p.needs, day, me, players(server)))));
    }

    /**
     * Whether an id is a player's character (#1900): one awake now, one asleep in an account's register, or an account's
     * first character (its id is the account's, known to the profile cache). Townsfolk ids are none of these.
     */
    public static java.util.function.Predicate<UUID> players(MinecraftServer server) {
        var register = com.cybersicilian.exile_core.character.SleeperRegister.get(server);
        var profiles = server.getProfileCache();
        return id -> Characters.awake(server, id) != null || register.find(id) != null || register.sleeper(id).isPresent()
                || (profiles != null && profiles.get(id).isPresent());
    }

    /** Made of their liked material (in its item tag) or their liked food. */
    public static boolean likes(Folk f, ItemStack stack) {
        if (!f.likes.food().isEmpty()
                && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(f.likes.food())) return true;
        if (f.likes.material().isEmpty()) return false;
        ResourceLocation tag = ResourceLocation.tryParse(f.likes.material());
        return tag != null && stack.is(TagKey.<Item>create(Registries.ITEM, tag));
    }

    public static MutableComponent thought(FolkRules.Thought t) {
        return Component.translatable("exile_legends.thought." + t.key(), t.detail());
    }

    // --- death ---

    public static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide() || !(dead.level() instanceof ServerLevel level)) return;
        // Most deaths are monsters, game and players: skip them before looking through the town ledgers.
        if (dead instanceof Player || dead instanceof net.minecraft.world.entity.monster.Enemy) return;
        Optional<Towns.Found> found = Towns.find(level.getServer(), dead.getUUID());
        found.ifPresent(f -> die(level.getServer(), f, how(e.getSource()), dead.blockPosition()));
    }

    /** A townsperson dies: off the ledger, then everyone who listens hears it (Legends records and grieves). */
    public static void die(MinecraftServer server, Towns.Found found, String how, @Nullable BlockPos at) {
        Settlement s = found.town().settlement;
        s.remove(found.person().id);
        SettlementData.get(server).setDirty();
        com.cybersicilian.exile_legends.tale.TaleHooks.died(server, found.town(), found.person(), how);   // before their ties are grieved away
        deathPos = at;
        try {
            TownEvents.died(s, found.person(), how);
        } finally {
            deathPos = null;
        }
        FolkData data = FolkData.get(server);
        data.folk.remove(found.person().id);
        data.setDirty();
    }

    static String how(DamageSource source) {
        Entity by = source.getEntity();
        if (by != null) return "slain by " + (by instanceof Player p ? Characters.name(p) : by.getName().getString());
        String id = source.getMsgId();
        return switch (id) {
            case "drown" -> "drowned";
            case "fall" -> "in a fall";
            case "inFire", "onFire", "lava", "hotFloor" -> "in fire";
            case "starve" -> "of hunger";
            case "freeze" -> "of the cold";
            case "cactus", "sweetBerryBush" -> "of thorns";
            default -> "by misfortune";
        };
    }

    // --- the census ---

    /** The census of a town as lines to read (the census command): residents, their work, what's on their mind; then the dead. */
    public static List<Component> census(MinecraftServer server, SettlementData.Town town) {
        Settlement s = town.settlement;
        long day = Towns.day(server);
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("exile_legends.census.head", s.name, s.population(),
                Component.translatable("exile_legends.tier." + s.tier.name().toLowerCase())).withStyle(ChatFormatting.GOLD));
        UUID reeve = ReeveData.get(server).reeve(s.id);
        int shown = 0;
        for (Townsperson p : s.people) {
            if (shown++ >= 24) {
                out.add(Component.translatable("exile_legends.census.more", s.population() - 24)
                        .withStyle(ChatFormatting.GRAY));
                break;
            }
            out.add(resident(server, s, p, reeve, day, true));
        }
        for (Breaks.Letter l : FolkData.get(server).letters) {
            if (l.town().equals(s.id) && l.posted(day)) out.add(letter(l, true));
        }
        for (Departed d : DeadData.get(server).ofTown(s.id)) {
            Component line = departed(d, day, true);
            if (line != null) out.add(line);
        }
        return out;
    }

    /**
     * One resident's census line: their name (and the reeve's mark), their work and what is on their mind. {@code chat}
     * colours it for chat; a board writes it in its own ink (#2146).
     */
    static MutableComponent resident(MinecraftServer server, Settlement s, Townsperson p, @Nullable UUID reeve, long day, boolean chat) {
        Folk f = ensure(server, s, p);
        String job = p.isSpecialist() ? p.specialist.substring(p.specialist.indexOf(':') + 1)
                : p.profession != null ? p.profession : "idle";
        MutableComponent line = tint(Component.literal(f.name), ChatFormatting.WHITE, chat);
        if (p.id.equals(reeve)) line.append(tint(Component.translatable("exile_legends.census.reeve"), ChatFormatting.YELLOW, chat));
        return line.append(tint(Component.literal(", "), ChatFormatting.GRAY, chat))
                .append(tint(Component.translatableWithFallback("exile_legends.job." + job, job), ChatFormatting.GRAY, chat))
                .append(tint(Component.literal(": "), ChatFormatting.GRAY, chat))
                .append(thought(FolkRules.onMind(f, p.needs, day)).withStyle(ChatFormatting.ITALIC));
    }

    /** The census line for a letter left by someone who went: who, to whom, and why. */
    static MutableComponent letter(Breaks.Letter l, boolean chat) {
        return tint(Component.translatable("exile_legends.census.letter", l.name(), l.toName(),
                thought(l.why()).withStyle(ChatFormatting.ITALIC)), ChatFormatting.GRAY, chat);
    }

    /** The census line for one of the town's dead, or null once they have rested long enough to drop off it. */
    @Nullable
    static MutableComponent departed(Departed d, long day, boolean chat) {
        if (d.buried()) {
            return day - d.buriedDay <= 24
                    ? tint(Component.translatable("exile_legends.census.resting", d.name), ChatFormatting.DARK_GRAY, chat) : null;
        }
        if (d.risen) return tint(Component.translatable("exile_legends.census.risen", d.name), ChatFormatting.DARK_AQUA, chat);
        return tint(Component.translatable(DeadRules.restless(d, day) ? "exile_legends.census.restless"
                : "exile_legends.census.unburied", d.name, day - d.diedDay), ChatFormatting.DARK_AQUA, chat);
    }

    private static MutableComponent tint(MutableComponent c, ChatFormatting colour, boolean chat) {
        return chat ? c.withStyle(colour) : c;
    }

    /** The census read out as text (the census command); the Census Board stands it up as a world board ({@link CensusBoard}). */
    public static void showCensus(Player player, ServerLevel level, BlockPos pos) {
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.PLACE);
            return;
        }
        if (player instanceof ServerPlayer sp) {
            List<Component> lines = new ArrayList<>(census(level.getServer(), town.get()));
            lines.addAll(CensusWaiting.lines(level, town.get()));
            Cue.read(sp, lines);
        }
    }
}
