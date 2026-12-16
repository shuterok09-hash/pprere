package ru.pprere.gametest;

import java.lang.reflect.Method;
import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import ru.pprere.entity.ModEntities;
import ru.pprere.entity.TeammateEntity;

public final class TeammateGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void teammateHasSurvivalAttributes(GameTestHelper context) {
        TeammateEntity teammate = new TeammateEntity(ModEntities.TEAMMATE, context.getLevel());
        teammate.setOwnerUUID(UUID.randomUUID());
        teammate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

        context.getLevel().addFreshEntity(teammate);

        context.assertTrue(teammate.getMaxHealth() >= 40.0F,
                "The teammate must have its configured survival health.");
        context.assertTrue(teammate.getOwnerUuid() != null,
                "The teammate must retain its owner identity.");
        context.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        context.setBlock(0, 0, 0, Blocks.AIR);
        method.invoke(this, context);
    }
}
