package com.cybersicilian.exile_commons.look;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownFolk;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A person's face as a picture (#2146): who the look kit draws them as ({@link Looks.Who}), carried on the face item
 * ({@link #stack}) so a world board can hang it beside their name and its mirror shows it to everyone near. The client
 * draws the head as {@code FolkRenderer} draws the whole body ({@code client/FolkFaceRenderer}); the item is only shown,
 * never had (hidden from the recipe viewers, in no creative tab).
 */
public record FolkFace(UUID seed, boolean slender, boolean child, String species, String person, String outfit, String village) {
    public static final Codec<FolkFace> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("seed").forGetter(FolkFace::seed),
            Codec.BOOL.fieldOf("slender").forGetter(FolkFace::slender),
            Codec.BOOL.optionalFieldOf("child", false).forGetter(FolkFace::child),
            Codec.STRING.optionalFieldOf("species", Looks.HUMAN).forGetter(FolkFace::species),
            Codec.STRING.optionalFieldOf("person", "").forGetter(FolkFace::person),
            Codec.STRING.optionalFieldOf("outfit", "").forGetter(FolkFace::outfit),
            Codec.STRING.optionalFieldOf("village", "").forGetter(FolkFace::village)
    ).apply(i, FolkFace::new));

    public static final StreamCodec<ByteBuf, FolkFace> STREAM_CODEC = StreamCodec.of(
            (buf, f) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeUUID(f.seed);
                out.writeBoolean(f.slender);
                out.writeBoolean(f.child);
                out.writeUtf(f.species);
                out.writeUtf(f.person);
                out.writeUtf(f.outfit);
                out.writeUtf(f.village);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                return new FolkFace(in.readUUID(), in.readBoolean(), in.readBoolean(), in.readUtf(), in.readUtf(), in.readUtf(),
                        in.readUtf());
            });

    /** Who the look kit draws. */
    public Looks.Who who() {
        return new Looks.Who(seed, slender, child, species, person, outfit, village);
    }

    /** The face item showing this face. */
    public ItemStack stack() {
        ItemStack stack = new ItemStack(CommonsRegistries.FOLK_FACE_ITEM.get());
        stack.set(CommonsRegistries.FOLK_FACE.get(), this);
        return stack;
    }

    /** Someone drawn by the folk renderer, as they are drawn now. */
    public static FolkFace of(Wearer w, boolean child) {
        return new FolkFace(w.lookSeed(), w.slender(), child, w.species(), w.person(), w.outfit(), w.village());
    }

    /**
     * A townsperson's face: their body's own when it is loaded, else worked out as the town dresses them when it spawns
     * them ({@code DailyTick}: a specialist wears their definition's look, anyone else their trade and the town's accent).
     */
    public static FolkFace of(ServerLevel level, SettlementData.Town town, Townsperson p) {
        if (level.getEntity(p.id) instanceof TownspersonEntity body) return of(body, body.isBaby());
        if (p.isSpecialist()) {
            ResourceLocation id = ResourceLocation.tryParse(p.specialist);
            ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
            boolean slender = def == null ? Looks.female(p.id) : def.slim().orElse(Looks.female(p.id));
            String species = def == null ? Looks.HUMAN : def.species().orElse(Looks.HUMAN);
            String outfit = def == null ? "" : def.profession().orElse("");
            return new FolkFace(p.id, slender, false, species, p.specialist, outfit, town.village);
        }
        String species = TownFolk.species(level.getServer(), town, p);
        return new FolkFace(p.id, Looks.female(p.id), p.isChild(town.settlement.day), species.isEmpty() ? Looks.HUMAN : species, "",
                p.profession == null ? "" : p.profession, town.village);
    }
}
