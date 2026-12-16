package ru.pprere.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.behaviour.base.FirstApplicableBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.base.OneRandomBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.custom.attack.AnimatableMeleeAttack;
import net.tslat.smartbrainlib.api.core.behaviour.custom.look.LookAtTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.AvoidSun;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Idle;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.EscapeSun;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.FollowOwner;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.MoveToWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetRandomWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetWalkTargetToAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.InvalidateAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetPlayerLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetRandomLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.TargetOrRetaliate;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.HurtBySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyPlayersSensor;

import java.util.List;
import java.util.UUID;

public final class TeammateEntity extends Skeleton implements SmartBrainOwner<TeammateEntity>, OwnableEntity {
    private UUID ownerUuid;
    private boolean following = true;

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

    @Override
    public UUID getOwnerUUID() {
        return this.ownerUuid;
    }

    public boolean isFollowing() {
        return this.following;
    }

    public void setFollowing(boolean following) {
        this.following = following;
    }

    @Override
    public List<? extends ExtendedSensor<?>> getSensors(TeammateEntity owner) {
        return List.of(
                new NearbyPlayersSensor<TeammateEntity>().setRadius(48),
                new NearbyLivingEntitySensor<TeammateEntity>()
                        .setRadius(48)
                        .setPredicate((self, target) ->
                                target.getType().getCategory() == MobCategory.MONSTER
                                        || (self.getOwner() != null && target.getUUID().equals(self.getOwner().getUUID()))),
                new HurtBySensor<>()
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
                                .canRetaliateAgainst(target -> target.getType().getCategory() == MobCategory.MONSTER),
                        new FollowOwner<TeammateEntity>()
                                .startCondition(entity -> entity.isFollowing() && entity.getOwner() != null),
                        new SetPlayerLookTarget<>(),
                        new SetRandomLookTarget<>()
                ),
                new OneRandomBehaviour<TeammateEntity>(
                        new SetRandomWalkTarget<TeammateEntity>()
                                .speedModifier(1.0F)
                                .startCondition(entity -> !entity.isFollowing()),
                        new Idle<TeammateEntity>()
                                .runFor(entity -> entity.getRandom().nextInt(15, 35))
                )
        );
    }

    @Override
    public List<? extends BehaviorControl<?>> getFightingBehaviours(TeammateEntity owner) {
        return List.of(
                new InvalidateAttackTarget<>(),
                new SetWalkTargetToAttackTarget<>(),
                new AnimatableMeleeAttack<>(0)
                        .whenStarting(entity -> entity.setAggressive(true))
                        .whenStopping(entity -> entity.setAggressive(false))
        );
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);

        if (this.ownerUuid != null) {
            output.putString("pprere_owner", this.ownerUuid.toString());
        }
        output.putBoolean("pprere_following", this.following);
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
        this.following = input.getBoolean("pprere_following").orElse(true);
    }
}
