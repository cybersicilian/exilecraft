package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The formed foot keeps the real altar above it. Rites never read or debit the shared boss tray. */
public final class HeartbloodCircle implements FormedBehaviour {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_circle");
    public static final String KEY = "exile_core.heartblood.";
    public enum Rite {
        STORM_SIGHT("storm_sight"), FEATHERFALL("featherfall");
        public final String key;
        Rite(String key) { this.key = key; }

        Terms terms() {
            JsonObject o = MultiblockTable.INSTANCE.get(ID).orElseThrow().section("rites").getAsJsonObject(key);
            School school = School.byId(GsonHelper.getAsString(o, "school")).orElseThrow();
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "offering")));
            int seconds = GsonHelper.getAsInt(o, "seconds");
            int radius = GsonHelper.getAsInt(o, "radius", 0);
            if (item == Items.AIR || seconds < 1 || seconds > 600 || radius < 0 || radius > 32
                    || (this == STORM_SIGHT && radius == 0)) throw new IllegalArgumentException(key);
            return new Terms(school, item, seconds, radius);
        }
    }

    public record Terms(School school, Item offering, int seconds, int radius) {
        public ItemStack payment(Player p) {
            return p.getInventory().items.stream().filter(s -> !s.isEmpty() && s.is(offering))
                    .findFirst().orElse(ItemStack.EMPTY);
        }
    }

    public static boolean formed(Level level, BlockPos altar) {
        return CraftingStumpBlock.kind(level.getBlockState(altar)) == StationKind.HEARTBLOOD_ALTAR
                && level.getBlockEntity(altar.below()) instanceof FormedMasterBlockEntity master
                && ID.equals(master.definition());
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand,
                                     ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos altar = machine.controllerPos().above();
        if (player instanceof ServerPlayer sp) {
            if (formed(machine.level(), altar)) open(sp, altar);
            else message(sp, "replace");
        }
        return ItemInteractionResult.SUCCESS;
    }

    private static boolean reachable(ServerPlayer p, BlockPos pos) {
        return p.isAlive() && !p.isSpectator() && p.canInteractWithBlock(pos, 0.0)
                && p.level().hasChunkAt(pos) && p.level().mayInteract(p, pos)
                && CraftingStumpBlock.kind(p.level().getBlockState(pos)) == StationKind.HEARTBLOOD_ALTAR;
    }

    static void open(ServerPlayer p, BlockPos pos) {
        if (!reachable(p, pos)) return;
        try {
            ToClient.send(p, new HeartbloodMessages.Panel(pos, Acts.of(p), Rite.STORM_SIGHT.terms(), Rite.FEATHERFALL.terms()));
        } catch (RuntimeException badData) {
            message(p, "unavailable");
            ExileCore.LOGGER.error("Cannot read Heartblood rites", badData);
        }
    }

    static void cast(ServerPlayer p, HeartbloodMessages.Cast request) {
        BlockPos pos = request.pos();
        if (!reachable(p, pos)) return;
        if (!formed(p.level(), pos)) { message(p, "unformed"); return; }
        Terms terms;
        try {
            terms = request.rite().terms();
        } catch (RuntimeException badData) {
            message(p, "unavailable");
            return;
        }
        if (!p.isCreative() && Acts.of(p) < terms.school().openAct()) { message(p, "locked", terms.school().openAct()); return; }
        perform(p, pos, request.rite(), terms);
    }

    private static boolean perform(ServerPlayer p, BlockPos pos, Rite rite, Terms terms) {
        ItemStack pay = terms.payment(p);
        if (pay.isEmpty()) {
            message(p, "need", new ItemStack(terms.offering()).getHoverName());
            return false;
        }
        int ticks = terms.seconds() * 20;
        Vec3 center = Vec3.atCenterOf(pos);
        int count = 0;
        switch (rite) {
            case STORM_SIGHT -> {
                int r = terms.radius();
                for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(pos).inflate(r),
                        m -> m instanceof Enemy && m.isAlive() && !m.isAlliedTo(p) && m.distanceToSqr(center) <= r * r)) {
                    if (!mob.hasEffect(MobEffects.GLOWING)
                            && mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks), p)) count++;
                }
                if (count == 0) { message(p, "quiet"); return false; }
            }
            case FEATHERFALL -> {
                if (p.hasEffect(MobEffects.SLOW_FALLING)
                        || !p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ticks), p)) {
                    message(p, "active");
                    return false;
                }
            }
        }
        pay.consume(1, p);
        p.getInventory().setChanged();
        Spellcraft.mark(p, List.of(terms.school()));
        Cue.burst(p.serverLevel(), center, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.25f,
                rite == Rite.STORM_SIGHT ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CLOUD, 24);
        message(p, rite.key + ".cast", terms.seconds(), count);
        return true;
    }

    private static void message(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(KEY + key, args), true);
    }
}
