package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Server snapshots include the resolved datapack patterns. A cast request carries no prices or effect parameters. */
public final class HeartbloodMessages {
    private HeartbloodMessages() {}
    public enum Action { NONE, CANCEL, REFRESH,
        STORM_SIGHT(RiteMotion.STORM_SIGHT),
        FEATHERFALL(RiteMotion.FEATHERFALL),
        WINDSTEP(RiteMotion.WINDSTEP),
        WOLF_CALL(RiteMotion.WOLF_CALL),
        SUNBREAK(RiteMotion.SUNBREAK),
        RIME_BIND(RiteMotion.RIME_BIND),
        TIDE_LUNG(RiteMotion.TIDE_LUNG),
        BLOOM(RiteMotion.BLOOM),
        RAIN_SONG(RiteMotion.RAIN_SONG),
        SOUL_STITCH(RiteMotion.SOUL_STITCH),
        CINDER_SKIN(RiteMotion.CINDER_SKIN),
        NIGHT_VEIL(RiteMotion.NIGHT_VEIL),
        HEART_WARD(RiteMotion.HEART_WARD),
        IRON_OATH(RiteMotion.IRON_OATH),
        TEMPEST(RiteMotion.TEMPEST),
        FROST_THORN(RiteMotion.FROST_THORN),
        GALE_NAIL(RiteMotion.GALE_NAIL),
        BELL_BRAND(RiteMotion.BELL_BRAND),
        OWL_EYE(RiteMotion.OWL_EYE),
        DEEP_PICK(RiteMotion.DEEP_PICK),
        FORKED_SKY(RiteMotion.FORKED_SKY),
        RED_BRIAR(RiteMotion.RED_BRIAR),
        HOLLOW_BELL(RiteMotion.HOLLOW_BELL),
        RALLY(RiteMotion.RALLY),
        WHITE_ASH(RiteMotion.WHITE_ASH),
        STAR_HASTE(StarMotion.HASTE), STAR_SPEED(StarMotion.SPEED), STAR_LEAP(StarMotion.LEAP),
        STAR_GUARD(StarMotion.GUARD), STAR_MIGHT(StarMotion.MIGHT), STAR_RENEWAL(StarMotion.RENEWAL),
        BATTLE(RiteMotion.BATTLE), PEACE(RiteMotion.PEACE);

        public final StarMotion motion;
        private final String key = name().toLowerCase(java.util.Locale.ROOT);
        public final RiteMotion sign;
        Action() { this(StarMotion.GOLD); }
        Action(StarMotion motion) { this.motion = motion; sign = null; }
        Action(RiteMotion sign) { this.sign = sign; motion = StarMotion.GOLD; }
        public boolean star() { return motion != StarMotion.GOLD; }
        public boolean ward() {
            return this==FROST_THORN || this==GALE_NAIL || this==BELL_BRAND || this==FORKED_SKY || this==RED_BRIAR;
        }
        public boolean spawns() { return this==BATTLE || this==PEACE; }
        public boolean aid() { return this==RALLY || this==WHITE_ASH; }
        public boolean weather() { return this==SUNBREAK || this==RAIN_SONG || this==TEMPEST; }
        public boolean summon() { return this==WOLF_CALL || this==IRON_OATH; }
        public boolean worldly() { return summon() || weather() || this==SOUL_STITCH; }
        public String key() { return key; }
    }
    public static final List<Action> RITES = List.of(Action.values()).subList(Action.STORM_SIGHT.ordinal(), Action.values().length);
    public enum State { BUILD, PATTERN, TIER, OFFERING, LOCKED, EMPTY, LOW, ACTIVE, BUSY, READY, CHANNEL, QUIET, BROKEN, DONE, SKY, WEATHER, WAIT, GEAR, SOUL, SPACE, LIMIT, ROD, PRIMED, STAR }

    public record Spell(Action action, School school, List<Item> pattern, int seconds, int radius, int cost,
                        int ticks, int tier, int blood, Item offering, int count) {
        public int leaf() { return action.star() ? 6 : tier; }

        void write(RegistryFriendlyByteBuf b) {
            b.writeEnum(action); b.writeEnum(school);
            for (Item i : pattern) b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(i));
            b.writeVarInt(seconds); b.writeVarInt(radius); b.writeVarInt(cost); b.writeVarInt(ticks);
            b.writeVarInt(tier); b.writeVarInt(blood);
            b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(offering)); b.writeVarInt(count);
        }
        static Spell read(RegistryFriendlyByteBuf b) {
            Action action = b.readEnum(Action.class);
            School school = b.readEnum(School.class);
            var items = new java.util.ArrayList<Item>(6);
            for (int n=0; n<6; n++) items.add(BuiltInRegistries.ITEM.get(b.readResourceLocation()));
            return new Spell(action, school, List.copyOf(items), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), BuiltInRegistries.ITEM.get(b.readResourceLocation()), b.readVarInt());
        }
    }

    public record Course(int placed, Item field, Item corners) {
        void write(RegistryFriendlyByteBuf b) {
            b.writeVarInt(placed);
            b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(field));
            b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(corners));
        }
        static Course read(RegistryFriendlyByteBuf b) {
            return new Course(b.readVarInt(), BuiltInRegistries.ITEM.get(b.readResourceLocation()),
                    BuiltInRegistries.ITEM.get(b.readResourceLocation()));
        }
    }

    public record Panel(BlockPos pos, boolean open, List<Spell> rites, int act, State state, Action matched,
                        int tier, int cups, int mana, int elapsed, int pots, List<Course> courses, boolean rod, boolean tap, Action ward, int shots,
                        String soul, boolean localSky, boolean charged, Action primary, boolean renewal) implements CustomPacketPayload {
        public static final Type<Panel> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_panel_v7"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Panel> CODEC = StreamCodec.of(
                (b, m) -> {
                    b.writeBlockPos(m.pos); b.writeBoolean(m.open);
                    for (Spell spell : m.rites) spell.write(b);
                    b.writeVarInt(m.act);
                    b.writeEnum(m.state); b.writeEnum(m.matched);
                    b.writeVarInt(m.tier); b.writeVarInt(m.cups); b.writeVarInt(m.mana);
                    b.writeVarInt(m.elapsed); b.writeVarInt(m.pots);
                    for (Course row : m.courses) row.write(b);
                    b.writeBoolean(m.rod); b.writeBoolean(m.tap); b.writeEnum(m.ward); b.writeVarInt(m.shots);
                    b.writeUtf(m.soul,256); b.writeBoolean(m.localSky);
                    b.writeBoolean(m.charged); b.writeEnum(m.primary); b.writeBoolean(m.renewal);
                }, b -> new Panel(b.readBlockPos(), b.readBoolean(), RITES.stream().map(a -> Spell.read(b)).toList(), b.readVarInt(),
                        b.readEnum(State.class), b.readEnum(Action.class), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                        b.readVarInt(), b.readVarInt(), List.of(Course.read(b), Course.read(b), Course.read(b), Course.read(b)),
                        b.readBoolean(), b.readBoolean(), b.readEnum(Action.class), b.readVarInt(), b.readUtf(256), b.readBoolean(),
                        b.readBoolean(), b.readEnum(Action.class), b.readBoolean()));
        @Override public Type<Panel> type() { return TYPE; }
    }

    public record Cast(BlockPos pos, Action action) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_cast_v7"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.of(
                (b, m) -> { b.writeBlockPos(m.pos); b.writeEnum(m.action); },
                b -> new Cast(b.readBlockPos(), b.readEnum(Action.class)));
        @Override public Type<Cast> type() { return TYPE; }
    }
}
