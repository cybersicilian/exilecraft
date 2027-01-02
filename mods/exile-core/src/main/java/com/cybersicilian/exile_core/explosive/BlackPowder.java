package com.cybersicilian.exile_core.explosive;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Black powder mixed by ratio (#986). Sneak-use the mortar and pestle with saltpeter, sulphur or charcoal in the other
 * hand and one goes into its bowl; use it with the other hand empty and the bowl is ground into gunpowder. The closer
 * the mix is to 75/10/15 (saltpeter, sulphur, charcoal), the higher its grade, carried on the powder as
 * {@link #GRADE} (0 to 100). A charge made with graded powder carries the grade too ({@link #carry}) and blasts
 * {@link #power} times as big. Powder with no grade (a creeper's, a chest's) counts as {@link #PLAIN_POWER}.
 */
public final class BlackPowder {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** What is in the mortar's bowl, part by part. */
    public record Mix(int saltpeter, int sulphur, int charcoal) {
        public static final Mix EMPTY = new Mix(0, 0, 0);
        public static final Codec<Mix> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("saltpeter").forGetter(Mix::saltpeter),
                Codec.INT.fieldOf("sulphur").forGetter(Mix::sulphur),
                Codec.INT.fieldOf("charcoal").forGetter(Mix::charcoal)
        ).apply(i, Mix::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mix> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);

        public int total() { return saltpeter + sulphur + charcoal; }

        Mix plus(Part p) {
            return switch (p) {
                case SALTPETER -> new Mix(saltpeter + 1, sulphur, charcoal);
                case SULPHUR -> new Mix(saltpeter, sulphur + 1, charcoal);
                case CHARCOAL -> new Mix(saltpeter, sulphur, charcoal + 1);
            };
        }

        /**
         * The grade this mix grinds to, 0 to 100: 100 at 75/10/15, falling with the summed distance of the three
         * shares from it (0 at a distance of {@link #SPREAD}; equal thirds are 0). Without saltpeter or charcoal it
         * will not burn, so -1.
         */
        public int grade() {
            if (saltpeter == 0 || charcoal == 0) return -1;
            double t = total();
            double d = Math.abs(saltpeter / t - 0.75) + Math.abs(sulphur / t - 0.10) + Math.abs(charcoal / t - 0.15);
            return (int) Math.round(100 * Math.max(0, 1 - d / SPREAD));
        }
    }

    /** The three parts of black powder. */
    enum Part { SALTPETER, SULPHUR, CHARCOAL }

    /** Summed share distance from 75/10/15 at which the grade reaches 0. */
    static final double SPREAD = 0.8;
    /** The most parts a mortar's bowl holds. */
    static final int BOWL = 20;
    /** Blast scale of ungraded gunpowder (a grade of about 67). */
    static final float PLAIN_POWER = 1.0F;
    /** Blast scale at grade 0 and grade 100. */
    static final float WORST = 0.6F, BEST = 1.2F;
    /** Chemistry XP per part ground. */
    static final double XP_PER_PART = 0.5;

    private static final TagKey<Item> SALTPETER = tag("c:dusts/saltpeter"), SULPHUR = tag("c:dusts/sulfur"),
            CHARCOAL = tag("c:dusts/charcoal");
    /** ChemLib's sulphur, by name, in case its dust tag is spelt otherwise. */
    private static final ResourceLocation CHEMLIB_SULPHUR = ResourceLocation.parse("chemlib:sulfur_dust");

    /** The powder's grade, 0 to 100, on gunpowder and on what is made with it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GRADE =
            COMPONENTS.registerComponentType("powder_grade",
                    b -> b.persistent(Codec.intRange(0, 100)).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** What lies in a mortar's bowl, waiting to be ground. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Mix>> BOWL_MIX =
            COMPONENTS.registerComponentType("powder_mix", b -> b.persistent(Mix.CODEC).networkSynchronized(Mix.STREAM));

    private BlackPowder() {}

    static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(BlackPowder::onTooltip);
        NeoForge.EVENT_BUS.addListener(BlackPowder::onCrafted);
    }

    /** Chemistry's Pyrochemist perk True Ratio: powder you grind comes out one grade (ten points) better. */
    static final String TRUE_RATIO = "chemistry.true_ratio";
    static final int TRUE_RATIO_STEP = 10;

    /** Rounds made from powder at a crafting grid keep its grade (#986): {@code #exile_core:graded_rounds}. */
    public static final TagKey<Item> GRADED_ROUNDS = tag("exile_core:graded_rounds");

    private static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        ItemStack out = e.getCrafting();
        if (!out.is(GRADED_ROUNDS)) return;
        List<ItemStack> consumed = new ArrayList<>();
        for (int i = 0; i < e.getInventory().getContainerSize(); i++) consumed.add(e.getInventory().getItem(i));
        carry(out, consumed);
    }

    private static TagKey<Item> tag(String id) { return TagKey.create(Registries.ITEM, ResourceLocation.parse(id)); }

    @Nullable
    static Part part(ItemStack stack) {
        if (stack.is(SALTPETER)) return Part.SALTPETER;
        if (stack.is(SULPHUR) || BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(CHEMLIB_SULPHUR)) return Part.SULPHUR;
        if (stack.is(Items.CHARCOAL) || stack.is(CHARCOAL)) return Part.CHARCOAL;
        return null;
    }

    public static Mix mix(ItemStack mortar) { return mortar.getOrDefault(BOWL_MIX.get(), Mix.EMPTY); }

    /**
     * Whether the mortar takes this use for powder: sneaking with a part in the other hand (load it), or the other
     * hand empty while the bowl holds a mix (grind it). Both sides ask, so the swing agrees.
     */
    public static boolean takes(Player player, ItemStack mortar, ItemStack other) {
        if (other.isEmpty()) return mix(mortar).total() > 0;
        return player.isShiftKeyDown() && part(other) != null;
    }

    /** Preview and actual use must agree, including unworkable mixes. */
    public static int predictedGrade(Mix mix, boolean trained) {
        int grade = mix.grade();
        return grade < 0 || !trained ? grade : Math.min(100, grade + TRUE_RATIO_STEP);
    }

    public static int yieldCount(Mix mix) {
        return mix.grade() < 0 ? 0 : Math.max(1, (mix.total() + 1) / 2);
    }

    /** The server's half of {@link #takes}: loads one part into the bowl, or grinds the bowl to gunpowder. */
    public static void use(ServerPlayer player, ItemStack mortar, ItemStack other) {
        Mix mix = mix(mortar);
        if (!other.isEmpty()) {
            Part p = part(other);
            if (p == null) return;
            if (mix.total() >= BOWL) { Cue.no(player, Why.FULL); return; }
            Mix next = mix.plus(p);
            mortar.set(BOWL_MIX.get(), next);
            Beats.beat(player, WorkBeat.TIP_IN, "lab");
            player.level().playSound(null, player.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.5f, 1.2f);
            Cue.glance(player, Cue.hands(player), Cue.Gauge.PROGRESS, next.total() / (double) BOWL, other.copyWithCount(1));
            if (!player.getAbilities().instabuild) other.shrink(1);
            return;
        }
        boolean trained = ExileSkills.has(player, TRUE_RATIO);
        int grade = predictedGrade(mix, trained);
        if (grade < 0 && trained && !player.isShiftKeyDown()) {
            Cue.no(player, Why.MISSING);
            return;
        }
        Beats.beat(player, WorkBeat.GRIND, "lab");
        mortar.remove(BOWL_MIX.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6f, 1.0f);
        if (grade < 0) {
            // no oxidiser or no fuel: the bowl is ground to a grey dust that will not burn, and is lost
            Cue.no(player, Why.MISSING);
            return;
        }
        ItemStack powder = new ItemStack(Items.GUNPOWDER, yieldCount(mix));
        powder.set(GRADE.get(), grade);
        if (!player.getInventory().add(powder)) player.drop(powder, false);
        Skill.byId("chemistry").ifPresent(s -> ExileXp.award(player, s, XP_PER_PART * mix.total()));
        Cue.glance(player, Cue.hands(player), Cue.Gauge.PROGRESS, grade / 100.0, powder.copyWithCount(1));
    }

    /** The blast scale of a charge or powder: {@link #PLAIN_POWER} without a grade, {@link #WORST} to {@link #BEST} with one. */
    public static float power(ItemStack stack) {
        Integer g = stack.get(GRADE.get());
        return g == null ? PLAIN_POWER : WORST + (BEST - WORST) * g / 100F;
    }

    /**
     * Gives {@code out} the grade of the gunpowder among {@code consumed} (averaged by count; ungraded powder counts as
     * a plain grade), when it is a charge or a round ({@link #GRADED_ROUNDS}) and some of that powder was graded.
     * Called where the bench makes things, and at a crafting grid for rounds.
     */
    public static void carry(ItemStack out, List<ItemStack> consumed) {
        if (!(out.getItem() instanceof ChargeItem) && !out.is(GRADED_ROUNDS)) return;
        int sum = 0, n = 0;
        boolean graded = false;
        for (ItemStack s : consumed) {
            if (s.isEmpty() || !s.is(Items.GUNPOWDER)) continue;
            Integer g = s.get(GRADE.get());
            graded |= g != null;
            sum += (g == null ? plainGrade() : g) * s.getCount();
            n += s.getCount();
        }
        if (graded && n > 0) out.set(GRADE.get(), Math.round(sum / (float) n));
    }

    /**
     * The grade a load of {@code rounds} carries: their grades averaged by count, ungraded ones as plain; null when
     * none was graded (#986, a gun's magazine).
     */
    @Nullable
    public static Integer blend(Iterable<ItemStack> rounds) {
        int sum = 0, n = 0;
        boolean graded = false;
        for (ItemStack s : rounds) {
            if (s.isEmpty()) continue;
            Integer g = s.get(GRADE.get());
            graded |= g != null;
            sum += (g == null ? plainGrade() : g) * s.getCount();
            n += s.getCount();
        }
        return graded && n > 0 ? Math.round(sum / (float) n) : null;
    }

    /** The grade whose power is {@link #PLAIN_POWER}. */
    static int plainGrade() { return Math.round(100 * (PLAIN_POWER - WORST) / (BEST - WORST)); }

    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        Integer g = stack.get(GRADE.get());
        if (g != null) {
            e.getToolTip().add(Component.translatableWithFallback("exile_core.powder.grade", "Powder grade %s: blast x%s",
                    g, String.format(java.util.Locale.ROOT, "%.2f", power(stack))).withStyle(ChatFormatting.GRAY));
        }
        Mix m = stack.get(BOWL_MIX.get());
        if (m != null && m.total() > 0) {
            e.getToolTip().add(Component.translatableWithFallback("exile_core.powder.bowl",
                    "In the bowl: %s saltpeter, %s sulphur, %s charcoal", m.saltpeter(), m.sulphur(), m.charcoal())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
