package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitRules;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Creation;
import com.cybersicilian.exile.rules.character.TraitDraw;
import com.cybersicilian.exile.rules.character.DialogueTags;
import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.character.Garment;
import com.cybersicilian.exile.rules.character.Origin;
import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.character.Sheet;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.SkillTable;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The character screens' wire (docs/characters.md): the server sends what creation chooses from
 * ({@link CreationView}) and the register of sleepers ({@link RegisterView}); the client asks for them, sends a
 * finished {@link Sheet}, and wakes or retires a sleeper. Client handlers live in {@code character/client}.
 */
public final class CharacterNet {
    private CharacterNet() {}

    // ---- server to client ------------------------------------------------------------------------------------------

    /**
     * A species as the sheet shows it; {@code scale} is its body's height against a Human's (Smallfolk 0.5) and
     * {@code recommended} the ids of the backgrounds that suit it; {@code spared} those of the flaws it can't take.
     */
    public record SpeciesLine(String id, String name, String text, String verb, String verbText, String price,
                              String priceText, String culture, int points, float scale, List<String> recommended,
                              List<String> spared, List<String> bare) {}

    /**
     * A background as the sheet shows it, under its group's heading; {@code kit} is what it hands over, in words, and
     * {@code boon} its feat (empty: drawn); {@code clothes} what its people wear, which the sheet starts on.
     */
    public record BackgroundLine(String id, String name, String group, String headStart, String kit, String flaw, String flawText,
                                 String boon, String boonText, Map<String, Garment> clothes) {}

    /**
     * An origin as the sheet's Background page shows it (the life before the pod): a line on it, the skills it starts
     * in words, and its keepsake in words.
     */
    public record OriginLine(String id, String name, String text, String headStart, String keepsake) {}

    /** A boon or flaw as the sheet shows it, under its trait group ({@code CharacterTable.traitGroup}; "" when in none). */
    public record Line(String id, String name, String text, String group) {}

    /**
     * A home offered to a species ({@link Homes}): the place's key and name, how far and which way it lies from the Wake
     * Hall ({@code distance} -1 in another dimension) and its folk, largest share first.
     */
    public record HomeLine(String species, String key, String name, int distance, String bearing, List<Folk.Share> folk) {}

    /**
     * What creation chooses from; {@code first} when this is the account's first character (no way back out),
     * {@code homes} the homes offered to each species and {@code tags} the dialogue tags table, for the sheet to show
     * which tags the picks give (#2116).
     */
    public record CreationView(boolean first, List<SpeciesLine> species, List<BackgroundLine> backgrounds, List<Line> feats,
                               List<Line> flaws, int maxBoons, int maxFlaws, List<HomeLine> homes,
                               List<OriginLine> origins, List<DialogueTags.Tag> tags, TraitRules traits) implements CustomPacketPayload {
        public static final Type<CreationView> TYPE = payloadType("creation_view");
        public static final StreamCodec<FriendlyByteBuf, CreationView> CODEC = StreamCodec.of((b, v) -> {
            b.writeBoolean(v.first);
            list(b, v.species, (o, s) -> {
                strings(o, s.id, s.name, s.text, s.verb, s.verbText, s.price, s.priceText, s.culture)
                        .writeVarInt(s.points).writeFloat(s.scale);
                list(o, s.recommended, FriendlyByteBuf::writeUtf);
                list(o, s.spared, FriendlyByteBuf::writeUtf);
                list(o, s.bare, FriendlyByteBuf::writeUtf);
            });
            list(b, v.backgrounds, (o, g) -> clothes(strings(o, g.id, g.name, g.group, g.headStart, g.kit, g.flaw, g.flawText,
                    g.boon, g.boonText), g.clothes));
            list(b, v.feats, (o, l) -> strings(o, l.id, l.name, l.text, l.group));
            list(b, v.flaws, (o, l) -> strings(o, l.id, l.name, l.text, l.group));
            b.writeVarInt(v.maxBoons);
            b.writeVarInt(v.maxFlaws);
            list(b, v.homes, (o, h) -> {
                strings(o, h.species, h.key, h.name, h.bearing).writeVarInt(h.distance);
                list(o, h.folk, (f, share) -> f.writeUtf(share.species()).writeVarInt(share.percent()));
            });
            list(b, v.origins, (o, l) -> strings(o, l.id, l.name, l.text, l.headStart, l.keepsake));
            list(b, v.tags, CharacterNet::writeTag);
            b.writeMap(v.traits.points(), FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarInt);
            b.writeMap(v.traits.substitutes(), FriendlyByteBuf::writeUtf, (o, id) -> o.writeUtf(id));
            b.writeMap(v.traits.exclusions(), FriendlyByteBuf::writeUtf,
                    (o, ids) -> o.writeCollection(ids, (buf, id) -> buf.writeUtf(id)));
        }, b -> new CreationView(b.readBoolean(),
                list(b, i -> new SpeciesLine(s(i), s(i), s(i), s(i), s(i), s(i), s(i), s(i), i.readVarInt(), i.readFloat(),
                        list(i, CharacterNet::s), list(i, CharacterNet::s), list(i, CharacterNet::s))),
                list(b, i -> new BackgroundLine(s(i), s(i), s(i), s(i), s(i), s(i), s(i), s(i), s(i), clothes(i))),
                list(b, i -> new Line(s(i), s(i), s(i), s(i))),
                list(b, i -> new Line(s(i), s(i), s(i), s(i))),
                b.readVarInt(), b.readVarInt(),
                list(b, CharacterNet::home),
                list(b, i -> new OriginLine(s(i), s(i), s(i), s(i), s(i))),
                list(b, CharacterNet::readTag),
                new TraitRules(b.readMap(CharacterNet::s, FriendlyByteBuf::readVarInt),
                        b.readMap(CharacterNet::s, CharacterNet::s),
                        b.readMap(CharacterNet::s, buf -> Set.copyOf(buf.readList(CharacterNet::s))))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SleeperLine(UUID id, String name, String species, String background, int level, String dimension,
                              int x, int y, int z, long lastAwake, boolean created) {}

    /** The account's sleepers, how many it may keep, who is awake and, if any, why no one else can wake now. */
    public record RegisterView(int slots, UUID awake, String refusal, List<SleeperLine> sleepers) implements CustomPacketPayload {
        public static final Type<RegisterView> TYPE = payloadType("register_view");
        public static final StreamCodec<FriendlyByteBuf, RegisterView> CODEC = StreamCodec.of((b, v) -> {
            b.writeVarInt(v.slots);
            b.writeUUID(v.awake);
            b.writeUtf(v.refusal);
            list(b, v.sleepers, (o, s) -> {
                o.writeUUID(s.id);
                strings(o, s.name, s.species, s.background).writeVarInt(s.level);
                o.writeUtf(s.dimension);
                o.writeVarInt(s.x).writeVarInt(s.y).writeVarInt(s.z).writeVarLong(s.lastAwake).writeBoolean(s.created);
            });
        }, b -> new RegisterView(b.readVarInt(), b.readUUID(), b.readUtf(), list(b, i -> new SleeperLine(i.readUUID(),
                s(i), s(i), s(i), i.readVarInt(), s(i), i.readVarInt(), i.readVarInt(), i.readVarInt(), i.readVarLong(),
                i.readBoolean()))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The world's rules for sleepers the client needs before any screen: whether the pause menu carries the register. */
    public record Rules(boolean anywhere) implements CustomPacketPayload {
        public static final Type<Rules> TYPE = payloadType("sleeper_rules");
        public static final StreamCodec<FriendlyByteBuf, Rules> CODEC =
                StreamCodec.of((b, r) -> b.writeBoolean(r.anywhere), b -> new Rules(b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What everyone knows of an account's awake character, in view or not: its name, species and look. */
    public record Face(UUID account, String name, String species, Appearance look) {
        static Face of(ServerPlayer p) {
            CharacterData d = p.getData(Characters.DATA);
            return new Face(p.getUUID(), Characters.name(p), d.species, d.look);
        }
    }

    /** The faces of players online: the tab list, chat heads, maps and player heads show them (docs/characters.md). */
    public record Faces(List<Face> faces) implements CustomPacketPayload {
        public static final Type<Faces> TYPE = payloadType("faces");
        public static final StreamCodec<FriendlyByteBuf, Faces> CODEC = StreamCodec.of(
                (b, v) -> list(b, v.faces, (o, f) -> {
                    o.writeUUID(f.account);
                    CharacterData.writeLook(strings(o, f.name, f.species), f.look);
                }), b -> new Faces(list(b, i -> new Face(i.readUUID(), s(i), s(i), CharacterData.readLook(i)))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * The account's roster as the server list shows it (docs/characters.md § The door): sent at login and after every
     * change, kept by the client under the server's address. Its shape is {@link SleeperRegister#view}.
     */
    public record Slots(CompoundTag roster) implements CustomPacketPayload {
        public static final Type<Slots> TYPE = payloadType("sleeper_slots");
        public static final StreamCodec<ByteBuf, Slots> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Slots::new, Slots::roster);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The door's question, while connecting: who arrives? ({@link SleeperArrival}) */
    public record Door() implements CustomPacketPayload {
        public static final Type<Door> TYPE = payloadType("door");
        public static final StreamCodec<ByteBuf, Door> CODEC = StreamCodec.unit(new Door());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The awake character and its current look, for the pod's look editor. */
    public record LookView(UUID character, String species, float scale, Appearance look) implements CustomPacketPayload {
        public static final Type<LookView> TYPE = payloadType("look_view");
        public static final StreamCodec<FriendlyByteBuf, LookView> CODEC = StreamCodec.of((b, v) -> {
            b.writeUUID(v.character); b.writeUtf(v.species); b.writeFloat(v.scale); CharacterData.writeLook(b, v.look);
        }, b -> new LookView(b.readUUID(), s(b), b.readFloat(), CharacterData.readLook(b)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record EditLook(UUID character, Appearance look) implements CustomPacketPayload {
        public static final Type<EditLook> TYPE = payloadType("edit_look");
        public static final StreamCodec<FriendlyByteBuf, EditLook> CODEC = StreamCodec.of((b, v) -> {
            b.writeUUID(v.character); CharacterData.writeLook(b, v.look);
        }, b -> new EditLook(b.readUUID(), CharacterData.readLook(b)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record AskLook() implements CustomPacketPayload {
        public static final Type<AskLook> TYPE = payloadType("ask_look");
        public static final StreamCodec<ByteBuf, AskLook> CODEC = StreamCodec.unit(new AskLook());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // ---- client to server ------------------------------------------------------------------------------------------

    /** Opens the register ({@code NEW} asks for the creation screen of a new sleeper). */
    public record Ask(boolean newSleeper) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = payloadType("ask_sleepers");
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC =
                StreamCodec.of((b, a) -> b.writeBoolean(a.newSleeper), b -> new Ask(b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A finished creation sheet, and the key of the home picked with it ("" for none). */
    public record Create(Sheet sheet, String home) implements CustomPacketPayload {
        public static final Type<Create> TYPE = payloadType("create_character");
        public static final StreamCodec<FriendlyByteBuf, Create> CODEC = StreamCodec.of((b, c) -> {
            strings(b, c.sheet.name(), c.sheet.species(), c.sheet.background(), c.sheet.origin());
            list(b, c.sheet.boons(), FriendlyByteBuf::writeUtf);
            list(b, c.sheet.flaws(), FriendlyByteBuf::writeUtf);
            CharacterData.writeLook(b, c.sheet.look());
            clothes(b, c.sheet.clothes());
            b.writeBoolean(c.sheet.onePattern());
            b.writeUtf(c.home);
        }, b -> new Create(new Sheet(s(b), s(b), s(b), s(b), list(b, CharacterNet::s), list(b, CharacterNet::s),
                CharacterData.readLook(b), clothes(b), b.readBoolean()), s(b)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Wakes ({@code retire} false) or retires a sleeper. */
    public record Act(UUID sleeper, boolean retire) implements CustomPacketPayload {
        public static final Type<Act> TYPE = payloadType("sleeper_act");
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of(
                (b, a) -> b.writeUUID(a.sleeper).writeBoolean(a.retire), b -> new Act(b.readUUID(), b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * The door's answer: whoever was awake, a kept sleeper by id, or a new character; and the characters deleted from
     * the lists since the last join ({@code retire}).
     */
    public record Arrival(SleeperArrival.Choice choice, List<UUID> retire) implements CustomPacketPayload {
        public static final Type<Arrival> TYPE = payloadType("arrival");
        public static final StreamCodec<FriendlyByteBuf, Arrival> CODEC = StreamCodec.of((b, a) -> {
            b.writeEnum(a.choice.kind());
            b.writeBoolean(a.choice.sleeper() != null);
            if (a.choice.sleeper() != null) b.writeUUID(a.choice.sleeper());
            b.writeCollection(a.retire, (buf, id) -> buf.writeUUID(id));
        }, b -> {
            SleeperArrival.Kind kind = b.readEnum(SleeperArrival.Kind.class);
            SleeperArrival.Choice choice = new SleeperArrival.Choice(kind, b.readBoolean() ? b.readUUID() : null);
            return new Arrival(choice, b.readList(buf -> buf.readUUID()));
        });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var r = e.registrar("1");
            if (FMLEnvironment.dist.isClient()) {
                r.configurationToClient(Door.TYPE, Door.CODEC,
                        (msg, ctx) -> ctx.reply(com.cybersicilian.exile_core.character.client.DoorSlots.answer()));
                r.playToClient(LookView.TYPE, LookView.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.CharacterClient.open(msg)));
                r.playToClient(Slots.TYPE, Slots.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.DoorSlots.remember(msg.roster())));
                e.registrar("4").playToClient(CreationView.TYPE, CreationView.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.CharacterClient.open(msg)));
                r.playToClient(RegisterView.TYPE, RegisterView.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.CharacterClient.open(msg)));
                r.playToClient(Rules.TYPE, Rules.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.CharacterClient.rules(msg)));
                r.playToClient(Faces.TYPE, Faces.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile_core.character.client.KnownFaces.learn(msg)));
            } else {
                r.playToClient(LookView.TYPE, LookView.CODEC, (msg, ctx) -> {});
                r.configurationToClient(Door.TYPE, Door.CODEC, (msg, ctx) -> {});
                r.playToClient(Slots.TYPE, Slots.CODEC, (msg, ctx) -> {});
                r.playToClient(Faces.TYPE, Faces.CODEC, (msg, ctx) -> {});
                r.playToClient(Rules.TYPE, Rules.CODEC, (msg, ctx) -> {});
                e.registrar("4").playToClient(CreationView.TYPE, CreationView.CODEC, (msg, ctx) -> {});
                r.playToClient(RegisterView.TYPE, RegisterView.CODEC, (msg, ctx) -> {});
            }
            r.configurationToServer(Arrival.TYPE, Arrival.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.listener() instanceof ServerCommonPacketListenerImpl door) SleeperArrival.answered(door.getOwner().getId(), msg.choice, msg.retire);
                ctx.finishCurrentTask(SleeperArrival.Task.TYPE);
            }));
            r.playToServer(AskLook.TYPE, AskLook.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer p) || !Characters.created(p) || !Characters.atHandOverPlace(p)) return;
                sendLook(p);
            }));
            r.playToServer(EditLook.TYPE, EditLook.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer p) || !Characters.created(p) || !Characters.is(p, msg.character)
                        || !Characters.mayEditLook(p) || !msg.look.wellFormed()) return;
                p.getData(Characters.DATA).look = msg.look;
                p.syncData(Characters.DATA);
                SleeperRegister reg = SleeperRegister.get(p.getServer());
                reg.of(p.getUUID()).put(Characters.summary(p, System.currentTimeMillis()));
                reg.setDirty();
                CharacterNet.showFace(p, false);
                CharacterNet.sendSlots(p);
            }));
            r.playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer p)) return;
                if (msg.newSleeper) Sleepers.newSleeper(p);
                else sendRegister(p);
            }));
            r.playToServer(Create.TYPE, Create.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer p)) return;
                Homes.ask(p, msg.home);   // taken when the character made wakes
                Sleepers.create(p, msg.sheet);
            }));
            r.playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (!(ctx.player() instanceof ServerPlayer p)) return;
                if (msg.retire) Sleepers.retire(p, msg.sleeper);
                else Sleepers.wake(p, msg.sleeper);
            }));
        });
        modBus.addListener((RegisterConfigurationTasksEvent e) -> {
            if (e.getListener().hasChannel(Door.TYPE)) e.register(new SleeperArrival.Task());
        });
    }

    /** Tells the player's client its roster here, for the server list's character slots. */
    static void sendSlots(ServerPlayer p) {
        ToClient.send(p, new Slots(SleeperRegister.get(p.getServer()).view(p.getUUID())));
    }

    /** Shows everyone online the character a player is now, and (when they just came) the player everyone's. */
    static void showFace(ServerPlayer p, boolean joined) {
        Faces mine = new Faces(List.of(Face.of(p)));
        List<ServerPlayer> online = p.getServer().getPlayerList().getPlayers();
        for (ServerPlayer other : online) if (other != p) ToClient.send(other, mine);
        ToClient.send(p, joined ? new Faces(online.stream().map(Face::of).toList()) : mine);
    }

    // ---- building views --------------------------------------------------------------------------------------------

    static void openCreation(ServerPlayer p, boolean first) {
        List<SpeciesLine> species = new ArrayList<>();
        for (Species s : CharacterTable.species().values()) species.add(new SpeciesLine(s.id(), s.name(), s.text(), s.verb(),
                s.verbText(), s.price(), s.priceText(), s.culture(), s.effects().traitPoints(), scale(s), s.recommended(), spared(s), bare(s)));
        List<BackgroundLine> backgrounds = new ArrayList<>();
        for (Background b : SkillTable.backgrounds().values()) backgrounds.add(new BackgroundLine(b.id(), b.name(),
                b.group().id(), headStart(b), b.kitText(), b.flaw(), b.flawText(), b.boon(), boonText(b),
                CharacterTable.clothes(b.id())));
        TraitDraw draw = Sleepers.draw(p, CharacterTable.catalog());
        List<Line> feats = draw.boons().stream().map(SkillTable.feats()::get)
                .map(f -> trait(f.id(), f.name(), f.text())).toList();
        List<Line> flaws = draw.flaws().stream().map(CharacterTable.flaws()::get)
                .map(f -> trait(f.id(), f.name(), f.text())).toList();
        List<OriginLine> origins = new ArrayList<>();
        for (Origin o : CharacterTable.origins().values()) origins.add(new OriginLine(o.id(), o.name(), o.text(),
                skills(o.headStart()), o.keepsakeText()));
        ToClient.send(p, new CreationView(first, species, backgrounds, feats, flaws, Creation.MAX_BOONS, Creation.MAX_FLAWS,
                Homes.lines(p), origins, List.copyOf(CharacterTable.dialogueTags().all().values()), CharacterTable.traits()));
    }

    private static Line trait(String id, String name, String text) {
        return new Line(id, name, text, CharacterTable.traitGroup(id));
    }

    /** A species' height against a Human's, from its scale modifiers (added to the base scale of 1). */
    /** Sends the player's own look to their look editor, which opens on it. */
    static void sendLook(ServerPlayer p) {
        CharacterData d = p.getData(Characters.DATA);
        Species species = Characters.species(p);
        ToClient.send(p, new LookView(Characters.id(p), d.species, species == null ? 1f : scale(species), d.look));
    }

    private static float scale(Species s) {
        double scale = 1;
        for (Effects.AttributeMod m : s.effects().attributes()) {
            if (m.attribute().equals("minecraft:generic.scale") && m.operation() == Effects.Operation.ADD_VALUE) scale += m.amount();
        }
        return (float) Math.max(0.1, scale);
    }

    /** The flaws a species can't take, by id. */
    /** The armour places a species' body takes nothing in (BareBody), head to feet, as EquipmentSlot names. */
    private static List<String> bare(Species s) {
        return Stream.of("head", "chest", "legs", "feet").filter(slot -> s.effects().verbs().contains("bare_" + slot)).toList();
    }

    private static List<String> spared(Species s) {
        return CharacterTable.flaws().values().stream().filter(f -> f.spares().contains(s.id())).map(Flaw::id).toList();
    }

    /** The boon a background starts with, its name and what it does; empty when it draws its boons. */
    private static String boonText(Background b) {
        Feats.Feat f = SkillTable.feats().get(b.boon());
        return f == null ? "" : f.name() + ". " + f.text();
    }

    /** The skills a background starts, in words; empty when it draws them. */
    public static String headStart(Background b) { return skills(b.headStart()); }

    /** Skills by name, in words. */
    private static String skills(List<Skill> skills) {
        return String.join(", ", skills.stream().map(s -> SkillTable.name(s.id()).getString()).toList());
    }

    static void sendRegister(ServerPlayer p) {
        Roster roster = Sleepers.roster(p);
        List<SleeperLine> lines = new ArrayList<>();
        for (Roster.Sleeper s : roster.sleepers()) {
            Species sp = CharacterTable.species().get(s.species());
            Background bg = SkillTable.backgrounds().get(s.background());
            lines.add(new SleeperLine(s.id(), s.name(), sp == null ? s.species() : sp.name(), bg == null ? "" : bg.name(),
                    s.level(), s.dimension(), s.x(), s.y(), s.z(), s.lastAwake(), s.created()));
        }
        UUID awake = roster.awake() == null ? Characters.id(p) : roster.awake();
        ToClient.send(p, new RegisterView(Sleepers.slots(), awake, Sleepers.refusal(p).orElse(""), lines));
    }

    // ---- codec helpers ---------------------------------------------------------------------------------------------

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    private static String s(FriendlyByteBuf b) { return b.readUtf(); }

    /** A dialogue tag on the wire: its id, name, and the picks that give it, by source. */
    private static void writeTag(FriendlyByteBuf b, DialogueTags.Tag t) {
        strings(b, t.id(), t.name());
        list(b, List.copyOf(t.from().entrySet()), (o, e) -> {
            o.writeUtf(e.getKey().id());
            list(o, List.copyOf(e.getValue()), FriendlyByteBuf::writeUtf);
        });
    }

    private static DialogueTags.Tag readTag(FriendlyByteBuf b) {
        String id = s(b), name = s(b);
        Map<DialogueTags.Source, Set<String>> from = new EnumMap<>(DialogueTags.Source.class);
        int n = b.readVarInt();
        for (int i = 0; i < n; i++) from.put(DialogueTags.Source.byId(s(b)), Set.copyOf(list(b, CharacterNet::s)));
        return new DialogueTags.Tag(id, name, from);
    }

    private static HomeLine home(FriendlyByteBuf b) {
        String species = s(b), key = s(b), name = s(b), bearing = s(b);
        int distance = b.readVarInt();
        return new HomeLine(species, key, name, distance, bearing, list(b, i -> new Folk.Share(s(i), i.readVarInt())));
    }

    private static FriendlyByteBuf strings(FriendlyByteBuf b, String... values) {
        for (String v : values) b.writeUtf(v == null ? "" : v);
        return b;
    }

    private static void clothes(FriendlyByteBuf b, Map<String, Garment> clothes) {
        b.writeMap(clothes, FriendlyByteBuf::writeUtf, (o, g) -> strings(o, g.item(), g.colour(), g.design(), g.second(), g.cut()));
    }

    private static Map<String, Garment> clothes(FriendlyByteBuf b) {
        return b.readMap(FriendlyByteBuf.limitValue(HashMap::new, Garment.PLACES.size()), CharacterNet::s,
                i -> new Garment(s(i), s(i), s(i), s(i), s(i)));
    }

    private static <T> void list(FriendlyByteBuf b, List<T> items, BiConsumer<FriendlyByteBuf, T> write) {
        b.writeVarInt(items.size());
        for (T t : items) write.accept(b, t);
    }

    private static <T> List<T> list(FriendlyByteBuf b, Function<FriendlyByteBuf, T> read) {
        int n = b.readVarInt();
        List<T> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(read.apply(b));
        return out;
    }

}
