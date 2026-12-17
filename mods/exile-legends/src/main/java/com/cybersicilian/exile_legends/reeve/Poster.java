package com.cybersicilian.exile_legends.reeve;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One sheet pinned on the town's notice board: what it is, whose picture is on it, what it says and what it pays.
 *
 * @param id       what using it takes on ({@link NoticeBoard#pick}); empty for a notice that is only read
 * @param kind     the sort of sheet: its paper, its heading and its size
 * @param title    its few large words: the beast, the good and how many, the leader's name
 * @param body     all of it, read when pointed at
 * @param by       who put it up; empty for the town itself
 * @param hint     what using it does now, or what is still wanted; empty when there is nothing to do
 * @param icon     the picture: the goods, or what stands in for a creature that cannot be drawn
 * @param face     the face of who asks, or of who is wanted; empty for none
 * @param creature the entity type whose portrait it shows; empty for none
 * @param count    how many are still wanted (0: none to count)
 * @param pay      what it pays, in copper (0: thanks)
 * @param stars    how hard it is, one to five (0: unrated)
 * @param taken    the reader has taken it on
 * @param ready    the reader can hand it in now
 * @param tally    {@code count} as its writer writes it, in their own figures when they have them
 */
public record Poster(String id, Kind kind, Component title, Component body, Component by, Component hint, ItemStack icon,
                     ItemStack face, String creature, int count, long pay, int stars, boolean taken, boolean ready, Component tally) {
    /** A sheet that counts in our figures. */
    public Poster(String id, Kind kind, Component title, Component body, Component by, Component hint, ItemStack icon,
                  ItemStack face, String creature, int count, long pay, int stars, boolean taken, boolean ready) {
        this(id, kind, title, body, by, hint, icon, face, creature, count, pay, stars, taken, ready, Component.literal(String.valueOf(count)));
    }

    /** The sorts of sheet, in the order a board deals them out. {@code tall} ones take a whole place, slips half of one. */
    public enum Kind {
        /** A town just struck asks for help. */
        RELIEF(true),
        /** A face or a beast with a price on it: outlaws, raid leaders, the reeve's bounties and great hunts. */
        WANTED(true),
        /** What the town is short of, over the reeve's name. */
        NEED(true),
        /** Monsters the townsfolk want thinned out, or a place cleared. */
        HUNT(true),
        /** A townsperson's own note. */
        ERRAND(false),
        /** Materials the builders wait on. */
        BUILD(false),
        /** Word of an undertaking. */
        TALE(false),
        /** News: hands wanted, prices, beds to let, a feast, the dead. */
        NOTICE(false);

        public final boolean tall;

        Kind(boolean tall) {
            this.tall = tall;
        }

        /** The heading printed across its top. */
        public Component heading() {
            return Component.translatable("exile_legends.poster.head." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** A sheet that is read and not taken. */
    static Poster notice(String key, ItemStack icon, ItemStack face, Object... args) {
        return new Poster("", Kind.NOTICE, Component.translatable("exile_legends.town_notice." + key),
                Component.translatable("exile_legends.town_notice." + key + ".body", args), Component.empty(),
                Component.empty(), icon, face, "", 0, 0, 0, false, false);
    }

    /** What it shows, so a board is sent again only when something on it changed. */
    String fingerprint() {
        return id + '|' + kind + '|' + title.getString() + '|' + body.getString() + '|' + hint.getString() + '|' + count + '|' + tally.getString() + '|' + pay
                + '|' + taken + '|' + ready;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Poster> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.id);
                buf.writeEnum(p.kind);
                for (Component c : new Component[]{p.title, p.body, p.by, p.hint}) ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, c);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.icon);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.face);
                buf.writeUtf(p.creature);
                buf.writeVarInt(p.count);
                buf.writeVarLong(p.pay);
                buf.writeVarInt(p.stars);
                buf.writeBoolean(p.taken);
                buf.writeBoolean(p.ready);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, p.tally);
            },
            buf -> new Poster(buf.readUtf(), buf.readEnum(Kind.class),
                    ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                    ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readUtf(),
                    buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                    ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));
}
