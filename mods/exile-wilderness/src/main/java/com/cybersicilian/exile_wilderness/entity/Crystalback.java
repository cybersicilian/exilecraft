package com.cybersicilian.exile_wilderness.entity;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The crystalback, the gem critter (#1514, docs/gemstones.md § Gem critters): a small pale cave shrew that grows a
 * crystal of its home's gem on its back. One creature for every gem; which gem is the place's, picked when it spawns
 * ({@link GemCritterHomes#at}) and kept in its save data, so a netted or jarred one keeps its crystal. The crystal is
 * drawn in the gem's colour, synced to the client.
 * <ul>
 *   <li><b>Lives</b> in the dark: no sky light and little lamp light, standing on its gem's home rock at its depth,
 *   biome and ring. In the Nether and the End there is no sky light, so the home's rock is enough.</li>
 *   <li><b>Flees</b> a player who comes near and bolts when hurt.</li>
 *   <li><b>Hunted</b>, it drops one find of its gem (the rough, or the uncut gem at its floor purity), but only to a
 *   player's hand: a mob farm's drop chute gets nothing (rule 5, finite early).</li>
 *   <li><b>Caught</b> (the net or a jar, as every critter), it keeps its crystal. It never regrows one, and breeds not
 *   at all: crystal regrowth waits for Act 7 and later.</li>
 * </ul>
 */
public class Crystalback extends PathfinderMob {
    private static final EntityDataAccessor<String> GEM = SynchedEntityData.defineId(Crystalback.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(Crystalback.class, EntityDataSerializers.INT);
    /** The crystal's colour before it has a gem: a plain quartz white. */
    public static final int PLAIN = 0xEAF4F7;
    /** Most lamp light it spawns in: none in a lit tunnel or a base, so lighting a cave keeps them out. */
    static final int DARK = 7;

    public Crystalback(EntityType<? extends Crystalback> type, Level level) {
        super(type, level);
        if (level.isClientSide) return;
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.6));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.2, 1.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 3.0).add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GEM, "").define(COLOUR, PLAIN);
    }

    /** Its gem's roster id ({@code ruby}); empty for one that never had a gem. */
    public String gem() { return entityData.get(GEM); }

    /** Its crystal's colour, 0xRRGGBB. */
    public int colour() { return entityData.get(COLOUR); }

    public void setGem(GemCritterHomes.Home home) {
        entityData.set(GEM, home.gem());
        entityData.set(COLOUR, home.colour());
    }

    /**
     * Its home: dark (no sky light, lamp light at most {@link #DARK}), and a gem's home rock under it
     * ({@link GemCritterHomes#at}). Which dimensions it may spawn in is the biome modifier's.
     */
    public static boolean checkSpawnRules(EntityType<Crystalback> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        return dark(level.getBrightness(LightLayer.SKY, pos), level.getBrightness(LightLayer.BLOCK, pos))
                && GemCritterHomes.at(level, pos, random).isPresent();
    }

    /** The rule's light half, apart from the world: a GameTest checks it. */
    static boolean dark(int skyLight, int blockLight) {
        return skyLight == 0 && blockLight <= DARK;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        if (gem().isEmpty()) {
            Optional<GemCritterHomes.Home> home = GemCritterHomes.at(level, blockPosition(), random);
            home.or(() -> GemCritterHomes.any(random)).ifPresent(this::setGem);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** What a hunter takes: its gem's find, from the home table; empty for a critter with no gem, or a gem gone. */
    public ItemStack find() {
        return GemCritterHomes.of(gem()).map(h -> h.place().plainFind()).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (!recentlyHit) return;   // a player hit it lately (vanilla's own rule for player-only drops): never a farm's
        ItemStack find = find();
        if (!find.isEmpty()) spawnAtLocation(find);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!gem().isEmpty()) tag.putString("Gem", gem());
        tag.putInt("Colour", colour());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Gem")) entityData.set(GEM, tag.getString("Gem"));
        if (tag.contains("Colour")) entityData.set(COLOUR, tag.getInt("Colour"));
    }

    /** "Ruby Crystalback": its gem's name in front, read from the lang ({@code exile_wilderness.gem.<id>}). */
    @Override
    protected Component getTypeName() {
        return gem().isEmpty() ? super.getTypeName()
                : Component.translatable("entity.exile_wilderness.crystalback.of", Component.translatable("exile_wilderness.gem." + gem()));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_CLUSTER_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SILVERFISH_STEP, 0.1F, 1.4F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.3F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }
}
