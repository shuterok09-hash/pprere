package ru.pprere.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.behaviour.base.FirstApplicableBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.custom.attack.AnimatableMeleeAttack;
import net.tslat.smartbrainlib.api.core.behaviour.custom.look.LookAtTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.AvoidSun;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Idle;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.ReactToUnreachableTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.EscapeSun;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.FollowOwner;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.MoveToWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.StrafeTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetWalkTargetToAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.InvalidateAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetPlayerLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetRandomLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.TargetOrRetaliate;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.custom.UnreachableTargetSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.HurtBySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyPlayersSensor;
import net.tslat.smartbrainlib.util.BrainUtil;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class TeammateEntity extends Skeleton implements SmartBrainOwner<TeammateEntity>, OwnableEntity {
    private static final double TARGET_SCAN_RANGE = 32.0D;
    private static final double HOLD_DEFENCE_RANGE_SQUARED = 144.0D;

    public enum Order {
        FOLLOW,
        GUARD,
        HOLD
    }

    private UUID ownerUuid;
    private Order order = Order.FOLLOW;

    public TeammateEntity(EntityType<? extends TeammateEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void registerGoals() {
        // SmartBrainLib owns the brain. Registering vanilla goals as well would cause conflicting decisions.
    }

    @Override
    public void reassessWeaponGoal() {
        // Keep the sword assigned by the spawn command instead of switching to a bow.
    }

    public void setOwnerUUID(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public UUID getOwnerUuid() {
        return this.ownerUuid;
    }

    @Override
    public EntityReference<LivingEntity> getOwnerReference() {
        return this.ownerUuid == null ? null : EntityReference.of(this.ownerUuid);
    }

    public Order getOrder() {
        return this.order;
    }

    public void setOrder(Order order) {
        this.order = order == null ? Order.FOLLOW : order;
        this.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);

        if (this.order == Order.HOLD) {
            this.getNavigation().stop();
        }
    }

    public boolean isFollowing() {
        return this.order != Order.HOLD;
    }

    public void setFollowing(boolean following) {
        setOrder(following ? Order.FOLLOW : Order.HOLD);
    }

    /**
     * Focus the most recent hostile target engaged by the owner.
     * Every companion owned by the same player can call this method, so a team
     * naturally converges on the same opponent.
     */
    public boolean focusOwnerTarget() {
        LivingEntity owner = getOwner();
        if (owner == null) {
            return false;
        }

        LivingEntity focusedTarget = owner.getLastHurtMob();
        if (!isValidCombatTarget(focusedTarget)) {
            return false;
        }

        BrainUtil.setTargetOfEntity(this, focusedTarget);
        return true;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);

        if (this.tickCount % 10 == 0) {
            selectTacticalTarget();
        }
    }

    private void selectTacticalTarget() {
        LivingEntity currentTarget = BrainUtil.getTargetOfEntity(this);

        if (currentTarget != null && !isValidCombatTarget(currentTarget)) {
            BrainUtil.setTargetOfEntity(this, null);
            currentTarget = null;
        }

        List<LivingEntity> candidates = this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(TARGET_SCAN_RANGE),
                this::isValidCombatTarget
        );

        LivingEntity bestTarget = candidates.stream()
                .min(Comparator.comparingDouble(this::threatScore))
                .orElse(null);

        if (bestTarget == null) {
            return;
        }

        if (currentTarget == null || bestTarget == currentTarget
                || threatScore(bestTarget) + 16.0D < threatScore(currentTarget)) {
            BrainUtil.setTargetOfEntity(this, bestTarget);
        }
    }

    private boolean isValidCombatTarget(LivingEntity target) {
        if (target == null || target == this || !target.isAlive() || target.isAlliedTo(this)) {
            return false;
        }

        LivingEntity owner = getOwner();
        if (target == owner) {
            return false;
        }

        boolean hostile = target.getType().getCategory() == MobCategory.MONSTER;
        boolean ownerFocusedTarget = owner != null
                && owner.getLastHurtMob() == target
                && (hostile || target instanceof Player);

        boolean attacksOwner = owner != null && owner.getLastHurtByMob() == target;
        boolean attacksTeammate = this.getLastHurtByMob() == target;

        if (target instanceof Mob mob) {
            attacksOwner |= owner != null && mob.getTarget() == owner;
            attacksTeammate |= mob.getTarget() == this;
        }

        if (!hostile && !attacksOwner && !attacksTeammate && !ownerFocusedTarget) {
            return false;
        }

        if (this.order == Order.GUARD
                && !attacksOwner && !attacksTeammate && !ownerFocusedTarget) {
            return false;
        }

        return this.order != Order.HOLD
                || this.distanceToSqr(target) <= HOLD_DEFENCE_RANGE_SQUARED
                || attacksOwner
                || attacksTeammate;
    }

    private double threatScore(LivingEntity target) {
        double score = this.distanceToSqr(target);

        LivingEntity owner = getOwner();

        if (owner != null && owner.getLastHurtByMob() == target) {
            score -= 2048.0D;
        } else if (owner != null && owner.getLastHurtMob() == target) {
            score -= 1024.0D;
        }

        if (target instanceof Mob mob) {
            if (owner != null && mob.getTarget() == owner) {
                score -= 2048.0D;
            } else if (mob.getTarget() == this) {
                score -= 512.0D;
            }
        }

        if (this.getLastHurtByMob() == target) {
            score -= 512.0D;
        }

        return score;
    }

    @Override
    public List<? extends ExtendedSensor<?>> getSensors(TeammateEntity owner) {
        return List.of(
                new NearbyPlayersSensor<TeammateEntity>().setRadius(48),
                new NearbyLivingEntitySensor<TeammateEntity>()
                        .setRadius((int) TARGET_SCAN_RANGE)
                        .setPredicate((self, target) ->
                                target == self.getOwner() || self.isValidCombatTarget(target)),
                new HurtBySensor<>(),
                new UnreachableTargetSensor<>()
        );
    }

    @Override
    public List<? extends BehaviorControl<?>> getAlwaysRunningBehaviours(TeammateEntity owner) {
        return List.of(
                new AvoidSun<>(),
                new EscapeSun<>().cooldownFor(20),
                new LookAtTarget<>(),
                new MoveToWalkTarget<>()
        );
    }

    @Override
    public List<? extends BehaviorControl<?>> getIdleBehaviours(TeammateEntity owner) {
        return List.of(
                new FirstApplicableBehaviour<TeammateEntity>(
                        new TargetOrRetaliate<TeammateEntity>()
                                .canRetaliateAgainst(this::isValidCombatTarget),
                        new FollowOwner<TeammateEntity>()
                                .startCondition(entity -> entity.isFollowing() && entity.getOwner() != null),
                        new SetPlayerLookTarget<>(),
                        new SetRandomLookTarget<>()
                ),
                new Idle<TeammateEntity>()
                        .runFor(entity -> entity.getRandom().nextInt(15, 35))
        );
    }

    @Override
    public List<? extends BehaviorControl<?>> getFightingBehaviours(TeammateEntity owner) {
        return List.of(
                new InvalidateAttackTarget<>(),
                new SetWalkTargetToAttackTarget<TeammateEntity>()
                        .speedModifier((entity, target) ->
                                entity.getOrder() == Order.FOLLOW ? 1.18F : 1.08F)
                        .closeEnoughDist(2)
                        .startCondition(entity ->
                                entity.getTarget() != null
                                        && entity.distanceToSqr(entity.getTarget()) > 25.0D),
                new StrafeTarget<TeammateEntity>()
                        .speedModifier(1.12F)
                        .strafeDistance(3.2F)
                        .startCondition(entity -> {
                            LivingEntity target = entity.getTarget();
                            if (target == null) {
                                return false;
                            }

                            double distance = entity.distanceToSqr(target);
                            return distance > 4.0D && distance <= 25.0D;
                        }),
                new AnimatableMeleeAttack<TeammateEntity>(0)
                        .attackInterval((entity, target) -> entity.getRandom().nextInt(10, 14))
                        .whenStarting(entity -> entity.setAggressive(true))
                        .whenStopping(entity -> entity.setAggressive(false)),
                new ReactToUnreachableTarget<TeammateEntity>()
                        .timeBeforeReacting((entity, target) -> 60)
                        .reaction((entity, walkTarget, isUnreachable) -> {
                            entity.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                            BrainUtil.setTargetOfEntity(entity, null);
                        })
                        .cooldownFor(entity -> 40)
        );
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);

        if (this.ownerUuid != null) {
            output.putString("pprere_owner", this.ownerUuid.toString());
        }

        output.putString("pprere_order", this.order.name());
        output.putBoolean("pprere_following", isFollowing());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);

        input.getString("pprere_owner").ifPresent(value -> {
            try {
                this.ownerUuid = UUID.fromString(value);
            } catch (IllegalArgumentException ignored) {
                this.ownerUuid = null;
            }
        });

        input.getString("pprere_order").ifPresentOrElse(value -> {
            try {
                this.order = Order.valueOf(value);
            } catch (IllegalArgumentException ignored) {
                this.order = Order.FOLLOW;
            }
        }, () -> this.order = input.getBooleanOr("pprere_following", true)
                ? Order.FOLLOW
                : Order.HOLD);
    }
}
