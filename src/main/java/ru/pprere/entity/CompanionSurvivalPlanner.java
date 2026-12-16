package ru.pprere.entity;

/**
 * Deterministic survival milestone planner.
 *
 * The planner is side-effect free: it maps a snapshot of the shared inventory
 * and the home furnace to the next small task and the current long-term milestone.
 */
public final class CompanionSurvivalPlanner {
    private CompanionSurvivalPlanner() {
    }

    public enum ResourceTarget {
        OAK_LOG,
        STONE,
        COAL_ORE,
        IRON_ORE,
        NONE
    }

    public record Snapshot(
            int oakLogs,
            int oakPlanks,
            int sticks,
            int cobblestone,
            int rawIron,
            int ironIngots,
            int coal,
            boolean woodenPickaxe,
            boolean stonePickaxe,
            boolean ironPickaxe,
            boolean hasFurnace,
            boolean furnaceProcessing
    ) {
        public Snapshot {
            oakLogs = Math.max(0, oakLogs);
            oakPlanks = Math.max(0, oakPlanks);
            sticks = Math.max(0, sticks);
            cobblestone = Math.max(0, cobblestone);
            rawIron = Math.max(0, rawIron);
            ironIngots = Math.max(0, ironIngots);
            coal = Math.max(0, coal);
        }
    }

    public record Plan(String longTermGoal, String shortTermGoal, ResourceTarget target) {
    }

    public static Plan choose(Snapshot inventory) {
        if (!inventory.woodenPickaxe() && !inventory.stonePickaxe() && !inventory.ironPickaxe()) {
            if (inventory.oakLogs() == 0 && inventory.oakPlanks() < 5) {
                return new Plan("Освоить каменные инструменты",
                        "Ищу древесину для первого набора", ResourceTarget.OAK_LOG);
            }
            if (inventory.oakPlanks() < 3 || inventory.sticks() < 2) {
                return new Plan("Освоить каменные инструменты",
                        "Готовлю доски и палки", ResourceTarget.OAK_LOG);
            }
            return new Plan("Освоить каменные инструменты",
                    "Крафчу первую кирку на верстаке", ResourceTarget.NONE);
        }

        if (!inventory.stonePickaxe() && !inventory.ironPickaxe()) {
            if (inventory.sticks() < 2 && inventory.oakPlanks() < 2) {
                return new Plan("Перейти к железному веку",
                        "Собираю древесину для новых палок", ResourceTarget.OAK_LOG);
            }
            if (inventory.sticks() < 2) {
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

        if (inventory.ironPickaxe()) {
            return new Plan("Исследовать новые земли",
                    "Разведываю окрестности и прикрываю тебя", ResourceTarget.NONE);
        }

        if (!inventory.hasFurnace()) {
            if (inventory.cobblestone() < 8) {
                return new Plan("Построить нашу базу",
                        "Собираю булыжник для печи", ResourceTarget.STONE);
            }
            return new Plan("Построить нашу базу",
                    "Ставлю печь рядом с верстаком", ResourceTarget.NONE);
        }

        if (inventory.furnaceProcessing()) {
            return new Plan("Освоить железный век",
                    "Выплавляю железо в нашей печи", ResourceTarget.NONE);
        }

        if (inventory.ironIngots() >= 3 && !inventory.ironPickaxe()) {
            return new Plan("Освоить железный век",
                    "Крафчу железную кирку", ResourceTarget.NONE);
        }

        if (inventory.rawIron() > 0 && inventory.coal() == 0) {
            return new Plan("Освоить железный век",
                    "Ищу уголь для плавки железа", ResourceTarget.COAL_ORE);
        }

        if (inventory.ironIngots() < 3 && inventory.rawIron() == 0) {
            return new Plan("Освоить железный век",
                    "Ищу железную руду", ResourceTarget.IRON_ORE);
        }

        if (inventory.rawIron() > 0) {
            return new Plan("Освоить железный век",
                    "Загружаю руду и топливо в печь", ResourceTarget.NONE);
        }

        return new Plan("Исследовать новые земли",
                "Разведываю окрестности и прикрываю тебя", ResourceTarget.NONE);
    }
}
