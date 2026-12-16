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
import ru.pprere.entity.CompanionSurvivalPlanner;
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

    @GameTest
    public void plannerStartsWithWood(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 0, 0, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.OAK_LOG,
                "An unequipped teammate must gather oak logs first.");
        context.assertTrue(plan.longTermGoal().equals("Освоить каменные инструменты"),
                "The first milestone must be stone tools.");
        context.succeed();
    }

    @GameTest
    public void plannerCraftsWoodenPickaxeWhenReady(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 5, 2, 0, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must stop mining when wooden pickaxe ingredients are ready.");
        context.assertTrue(plan.shortTermGoal().equals("Крафчу первую кирку"),
                "The immediate goal must become wooden pickaxe crafting.");
        context.succeed();
    }

    @GameTest
    public void plannerGathersSticksBeforeCobblestone(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 0, 2, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.OAK_LOG,
                "The teammate must secure wood for sticks before mining more stone.");
        context.succeed();
    }

    @GameTest
    public void plannerGathersCobblestoneForStonePickaxe(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 2, 2, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.STONE,
                "The teammate must mine cobblestone after securing sticks.");
        context.succeed();
    }

    @GameTest
    public void plannerCraftsStonePickaxeWhenReady(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 2, 3, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must craft instead of mining once enough cobblestone is available.");
        context.assertTrue(plan.shortTermGoal().equals("Крафчу каменную кирку"),
                "The immediate goal must become stone pickaxe crafting.");
        context.succeed();
    }

    @GameTest
    public void plannerMovesToIronAgeAfterStonePickaxe(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 2, 0, true, true));
        context.assertTrue(plan.longTermGoal().equals("Найти железо и подготовить плавку"),
                "The long-term goal must advance after acquiring a stone pickaxe.");
        context.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        context.setBlock(0, 0, 0, Blocks.AIR);
        method.invoke(this, context);
    }
}
