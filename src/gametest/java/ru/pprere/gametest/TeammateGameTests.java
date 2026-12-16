package ru.pprere.gametest;

import java.lang.reflect.Method;
import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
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
        teammate.setHomePosition(new BlockPos(1, 1, 1));
        teammate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

        context.getLevel().addFreshEntity(teammate);

        context.assertTrue(teammate.getMaxHealth() >= 40.0F,
                "The teammate must have its configured survival health.");
        context.assertTrue(teammate.getOwnerUuid() != null,
                "The teammate must retain its owner identity.");
        context.assertTrue(teammate.getHomePosition() != null,
                "The teammate must remember its home position.");
        context.succeed();
    }

    @GameTest
    public void plannerStartsWithWood(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 0, 0, 0, 0, 0,
                false, false, false, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.OAK_LOG,
                "An unequipped teammate must gather wood first.");
        context.assertTrue(plan.longTermGoal().equals("Освоить каменные инструменты"),
                "The first milestone must be stone tools.");
        context.succeed();
    }

    @GameTest
    public void plannerCraftsWoodenPickaxeWhenReady(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 5, 2, 0, 0, 0, 0,
                false, false, false, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must stop mining when wooden pickaxe ingredients are ready.");
        context.assertTrue(plan.shortTermGoal().equals("Крафчу первую кирку на верстаке"),
                "The immediate goal must become wooden pickaxe crafting.");
        context.succeed();
    }

    @GameTest
    public void plannerGathersSticksBeforeCobblestone(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 0, 2, 0, 0, 0,
                true, false, false, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.OAK_LOG,
                "The teammate must secure wood for sticks before mining more stone.");
        context.succeed();
    }

    @GameTest
    public void plannerGathersCobblestoneForStonePickaxe(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 2, 0, 0, 0,
                true, false, false, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.STONE,
                "The teammate must mine cobblestone after securing sticks.");
        context.succeed();
    }

    @GameTest
    public void plannerBuildsFurnaceBeforeIronAge(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 3, 0, 0, 0,
                true, true, false, false, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.STONE,
                "The teammate must collect enough cobblestone for a furnace.");
        context.assertTrue(plan.longTermGoal().equals("Построить нашу базу"),
                "The next milestone must be base infrastructure.");
        context.succeed();
    }

    @GameTest
    public void plannerSearchesForIronAfterBuildingFurnace(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 8, 0, 0, 0,
                true, true, false, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.IRON_ORE,
                "With a stone pickaxe and furnace, the teammate must seek iron.");
        context.succeed();
    }

    @GameTest
    public void plannerSearchesForCoalWhenItHasRawIron(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 8, 2, 0, 0,
                true, true, false, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.COAL_ORE,
                "Raw iron without fuel must make coal the next target.");
        context.succeed();
    }

    @GameTest
    public void plannerWaitsForFurnaceToSmelt(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 8, 0, 0, 0,
                true, true, false, true, true));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must wait for the furnace instead of gathering duplicate ore.");
        context.assertTrue(plan.longTermGoal().equals("Освоить железный век"),
                "Smelting must advance the iron-age milestone.");
        context.succeed();
    }

    @GameTest
    public void plannerCraftsIronPickaxeWhenIngotsAreReady(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 8, 0, 3, 0,
                true, true, false, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must craft once three ingots are available.");
        context.assertTrue(plan.shortTermGoal().equals("Крафчу железную кирку"),
                "The short-term objective must become iron-pickaxe crafting.");
        context.succeed();
    }

    @GameTest
    public void plannerSwitchesToExplorationAfterIronPickaxe(GameTestHelper context) {
        var plan = CompanionSurvivalPlanner.choose(snapshot(0, 0, 2, 8, 0, 0, 0,
                true, true, true, true, false));
        context.assertTrue(plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE,
                "The teammate must stop gathering starter materials after reaching iron tools.");
        context.assertTrue(plan.longTermGoal().equals("Исследовать новые земли"),
                "The next milestone must become exploration.");
        context.succeed();
    }

    private static CompanionSurvivalPlanner.Snapshot snapshot(
            int logs, int planks, int sticks, int cobblestone,
            int rawIron, int ironIngots, int coal,
            boolean woodenPickaxe, boolean stonePickaxe, boolean ironPickaxe,
            boolean hasFurnace, boolean furnaceProcessing) {
        return new CompanionSurvivalPlanner.Snapshot(
                logs, planks, sticks, cobblestone, rawIron, ironIngots, coal,
                woodenPickaxe, stonePickaxe, ironPickaxe, hasFurnace, furnaceProcessing);
    }

    @Override
    public void invokeTestMethod(GameTestHelper context, Method method) throws ReflectiveOperationException {
        context.setBlock(0, 0, 0, Blocks.AIR);
        method.invoke(this, context);
    }
}
