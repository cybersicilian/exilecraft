package com.cybersicilian.exile_core.explosive;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What Bomb Squad and Siegecraft do to a lit charge (#1958, docs/explosives.md § Skills). Anyone snuffs a lit charge
 * with an empty hand and gets it back, which trains Bomb Squad (the {@code exile_core:snuff} act); its bonus adds
 * gunpowder. Bomb Squad 99 (Return to Sender) throws it back instead, still lit; sneak to snuff. Smother: wool set
 * against a lit charge or TNT muffles it to a puff. Chain Break: snuffing one snuffs those beside it. Siegecraft's
 * charge strength scales a thrower's blasts; Fuse Lore halves the fuse of a charge thrown sneaking; Mines buries one
 * that waits for a hostile ({@link ChargeItem}).
 */
public final class Defusing {
    public static final ResourceLocation SNUFF = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "snuff");
    static final String SMOTHER = "bomb_squad.smother", CHAIN_BREAK = "bomb_squad.chain_break",
            FUSE_LORE = "siegecraft.fuse_lore", MINES = "siegecraft.mines";
    private static final String GUNPOWDER = "bomb_squad.gunpowder_creepers_charges", STRENGTH = "siegecraft.charge_strength";
    private static final int RETURN_TO_SENDER = 99;
    /** How far Chain Break reaches from the charge you snuff, and how near wool must be to smother. */
    private static final double CHAIN = 3.0, SMOTHER_REACH = 0.6;

    private Defusing() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Defusing::smother);
    }

    /** How much stronger a charge is for who lit it (Siegecraft's bonus); 1 for anyone else. */
    static float strength(@Nullable Entity owner) {
        return owner instanceof ServerPlayer p ? 1.0F + (float) ExileSkills.bonus(p, STRENGTH) : 1.0F;
    }

    static boolean has(Player player, String perk) {
        return player instanceof ServerPlayer p && ExileSkills.has(p, perk);
    }

    /** A player using a lit charge: snuff it, or throw it back at Bomb Squad 99 unless sneaking. */
    static InteractionResult use(ThrownCharge charge, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean water = held.is(Items.WATER_BUCKET);
        if (!held.isEmpty() && !water) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (!water && !p.isShiftKeyDown() && ExileSkills.level(p, Skill.require("bomb_squad")) >= RETURN_TO_SENDER) {
            charge.throwBack(p);
            return InteractionResult.SUCCESS;
        }
        snuff(charge, p);
        if (has(p, CHAIN_BREAK)) {
            for (ThrownCharge near : charge.level().getEntitiesOfClass(ThrownCharge.class, charge.getBoundingBox().inflate(CHAIN))) {
                if (near != charge && near.isAlive()) snuff(near, p);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** The charge out, back in hand (or at its feet), with a little gunpowder by Bomb Squad's bonus. */
    static void snuff(ThrownCharge charge, ServerPlayer p) {
        ItemStack back = charge.getItem().copy();
        charge.discard();
        give(p, back, charge);
        if (p.getRandom().nextDouble() < ExileSkills.bonus(p, GUNPOWDER)) give(p, new ItemStack(Items.GUNPOWDER), charge);
        puff(charge);
        ActXpTable.award(p, SNUFF, BuiltInRegistries.ITEM.getKey(back.getItem()), 0);
    }

    /** A bomb rabbit with its bomb taken off: a plain rabbit again, and a powder bomb back. */
    static void unstrap(BombRabbit bomb, ServerPlayer p) {
        Rabbit rabbit = EntityType.RABBIT.create(bomb.level());
        if (rabbit == null) return;
        rabbit.moveTo(bomb.getX(), bomb.getY(), bomb.getZ(), bomb.getYRot(), bomb.getXRot());
        rabbit.setVariant(bomb.getVariant());
        if (bomb.hasCustomName()) rabbit.setCustomName(bomb.getCustomName());
        bomb.defuse();
        bomb.level().addFreshEntity(rabbit);
        give(p, new ItemStack(Explosives.CHARGES.get(ChargeKind.POWDER_BOMB).get()), bomb);
        puff(bomb);
        ActXpTable.award(p, SNUFF, BuiltInRegistries.ENTITY_TYPE.getKey(bomb.getType()), 0);
    }

    /**
     * Puts out every lit charge and primed TNT in {@code near} for {@code p}, as something thrown over them would
     * (Chemistry's Sand Bucket, #3461): a charge comes back as Snuff gives it, primed TNT drops as a TNT block.
     * Returns how many went out.
     */
    public static int quench(ServerPlayer p, AABB near) {
        int out = 0;
        for (Entity x : p.level().getEntities((Entity) null, near, e -> e instanceof ThrownCharge || e instanceof PrimedTnt)) {
            if (!x.isAlive()) continue;
            if (x instanceof ThrownCharge charge) {
                snuff(charge, p);
            } else {
                puff(x);
                x.spawnAtLocation(com.cybersicilian.exile_core.skills.ChargeMarks.snuffed());
                x.discard();
                ActXpTable.award(p, SNUFF, BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()), 0);
            }
            out++;
        }
        return out;
    }

    /** Smother: wool placed against lit charges or TNT muffles them to a puff. */
    private static void smother(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getPlacedBlock().is(BlockTags.WOOL) || !has(p, SMOTHER)) return;
        AABB near = new AABB(e.getPos()).inflate(SMOTHER_REACH);
        List<Entity> lit = p.level().getEntities((Entity) null, near, x -> x instanceof ThrownCharge || x instanceof PrimedTnt);
        for (Entity x : lit) {
            puff(x);
            x.discard();
            ActXpTable.award(p, SNUFF, BuiltInRegistries.ENTITY_TYPE.getKey(x.getType()), 0);
        }
    }

    private static void give(ServerPlayer p, ItemStack stack, Entity at) {
        if (!p.getInventory().add(stack)) at.spawnAtLocation(stack);
    }

    private static void puff(Entity at) {
        if (!(at.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SMOKE, at.getX(), at.getY() + 0.2, at.getZ(), 8, 0.15, 0.1, 0.15, 0.01);
        level.playSound(null, at.getX(), at.getY(), at.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.6F);
    }
}
