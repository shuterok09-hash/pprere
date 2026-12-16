package ru.pprere.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import ru.pprere.TeammateMod;

public final class ModEntities {
    public static final EntityType<TeammateEntity> TEAMMATE = register(
            "teammate",
            EntityType.Builder.of(TeammateEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.99F)
    );

    private ModEntities() {
    }

    public static AttributeSupplier createAttributes() {
        return Skeleton.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.ARMOR, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .build();
    }

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        Identifier identifier = TeammateMod.id(name);
        return Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                identifier,
                builder.build(ResourceKey.create(Registries.ENTITY_TYPE, identifier))
        );
    }
}
