package ru.pprere.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanionSurvivalPlannerTest {
    @Test
    void startsByGatheringWoodWhenInventoryIsEmpty() {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 0, 0, false, false));

        assertEquals(CompanionSurvivalPlanner.ResourceTarget.OAK_LOG, plan.target());
        assertEquals("Освоить каменные инструменты", plan.longTermGoal());
    }

    @Test
    void craftsWoodenPickaxeWhenIngredientsAreReady() {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 5, 2, 0, false, false));

        assertEquals(CompanionSurvivalPlanner.ResourceTarget.NONE, plan.target());
        assertEquals("Крафчу первую кирку", plan.shortTermGoal());
    }

    @Test
    void gathersCobblestoneAfterGettingWoodenPickaxe() {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 0, 2, true, false));

        assertEquals(CompanionSurvivalPlanner.ResourceTarget.STONE, plan.target());
        assertEquals("Перейти к железному веку", plan.longTermGoal());
    }

    @Test
    void craftsStonePickaxeWhenEnoughCobblestoneIsAvailable() {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 2, 3, true, false));

        assertEquals(CompanionSurvivalPlanner.ResourceTarget.NONE, plan.target());
        assertEquals("Крафчу каменную кирку", plan.shortTermGoal());
    }

    @Test
    void exploresAfterStonePickaxeMilestone() {
        var plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(0, 0, 2, 0, true, true));

        assertEquals(CompanionSurvivalPlanner.ResourceTarget.NONE, plan.target());
        assertEquals("Найти железо и подготовить плавку", plan.longTermGoal());
    }
}
