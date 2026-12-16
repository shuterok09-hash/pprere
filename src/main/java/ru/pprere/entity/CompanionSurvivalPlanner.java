package ru.pprere.entity;

/**
 * Deterministic survival milestone planner.
 *
 * The planner is intentionally side-effect free: it only converts an inventory
 * snapshot into the next short-term task and the current long-term milestone.
 * World interaction and crafting are performed by TeammateEntity.
 */
public final class CompanionSurvivalPlanner {
    private CompanionSurvivalPlanner() {
    }

    public enum ResourceTarget {
        OAK_LOG,
        STONE,
        NONE
    }

    public record Snapshot(
            int oakLogs,
            int oakPlanks,
            int sticks,
            int cobblestone,
            boolean woodenPickaxe,
            boolean stonePickaxe
    ) {
        public Snapshot {
            oakLogs = Math.max(0, oakLogs);
            oakPlanks = Math.max(0, oakPlanks);
            sticks = Math.max(0, sticks);
            cobblestone = Math.max(0, cobblestone);
        }
    }

    public record Plan(String longTermGoal, String shortTermGoal, ResourceTarget target) {
    }

    public static Plan choose(Snapshot inventory) {
        if (!inventory.woodenPickaxe() && !inventory.stonePickaxe()) {
            if (inventory.oakLogs() == 0 && inventory.oakPlanks() < 5) {
                return new Plan("Освоить каменные инструменты",
                        "Ищу дубовую древесину", ResourceTarget.OAK_LOG);
            }
            if (inventory.oakPlanks() < 3 || inventory.sticks() < 2) {
                return new Plan("Освоить каменные инструменты",
                        "Готовлю доски и палки", ResourceTarget.OAK_LOG);
            }
            return new Plan("Освоить каменные инструменты",
                    "Крафчу первую кирку", ResourceTarget.NONE);
        }

        if (!inventory.stonePickaxe()) {
            if (inventory.sticks() < 2 && inventory.oakPlanks() < 2) {
                return new Plan("Перейти к железному веку",
                        "Собираю древесину для новых палок", ResourceTarget.OAK_LOG);
            }
            if (inventory.sticks() < 2 && inventory.oakPlanks() >= 2) {
                return new Plan("Перейти к железному веку",
                        "Готовлю палки для каменной кирки", ResourceTarget.NONE);
            }
            if (inventory.cobblestone() < 3) {
                return new Plan("Перейти к железному веку",
                        "Добываю камень для улучшения кирки", ResourceTarget.STONE);
            }
            return new Plan("Перейти к железному веку",
                    "Крафчу каменную кирку", ResourceTarget.NONE);
        }

        return new Plan("Найти железо и подготовить плавку",
                "Исследую окрестности в поисках железной руды", ResourceTarget.NONE);
    }
}
