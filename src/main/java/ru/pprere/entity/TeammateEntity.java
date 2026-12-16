package ru.pprere.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class TeammateEntity extends Skeleton implements SmartBrainOwner<TeammateEntity>, OwnableEntity {
    private static final double TARGET_SCAN_RANGE = 32.0D;
    private static final double LOOT_SCAN_RANGE = 10.0D;
    private static final int MAX_REMEMBERED_BIOMES = 64;
    private static final int MAX_LEVEL = 20;

    private UUID ownerUuid;

    // Persistent personal progression. It grows through shared combat and exploration.
    private int companionLevel = 1;
    private int companionExperience;
    private int companionKills;
    private final Set<String> visitedBiomes = new LinkedHashSet<>();

    // Transient reference used to recognise a kill after the target disappears.
    private LivingEntity observedTarget;

    // Autonomous survival loop. The owner inventory is the shared team inventory.
    private BlockPos miningTarget;
    private int miningProgress;
    private BlockPos homePosition;
    private String homeDimension = "";
    private String shortTermGoal = "Следую за тобой";
    private String longTermGoal = "Освоить каменные инструменты";

    public TeammateEntity(EntityType<? extends TeammateEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void registerGoals() {
        // SmartBrainLib owns the brain. Registering vanilla goals as well would cause conflicting decisions.
    }

    @Override
    public void reassessWeaponGoal() {
        // The companion is a melee teammate; keep its assigned weapon instead of switching to a bow.
    }

    public void setOwnerUUID(UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
    }

    public UUID getOwnerUuid() {
        return this.ownerUuid;
    }

    public int getCompanionLevel() {
        return this.companionLevel;
    }

    public int getCompanionExperience() {
        return this.companionExperience;
    }

    public int getCompanionKills() {
        return this.companionKills;
    }

    public int getRememberedBiomeCount() {
        return this.visitedBiomes.size();
    }

    public String getShortTermGoal() {
        return this.shortTermGoal;
    }

    public String getLongTermGoal() {
        return this.longTermGoal;
    }

    public void setHomePosition(BlockPos homePosition) {
        this.homePosition = homePosition.immutable();
        this.homeDimension = this.level().dimension().toString();
    }

    public BlockPos getHomePosition() {
        return this.homePosition;
    }

    @Override
    public EntityReference<LivingEntity> getOwnerReference() {
        return this.ownerUuid == null ? null : EntityReference.of(this.ownerUuid);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);

        // These decisions are automatic. No player-issued follow/guard/focus modes are needed.
        updateCombatProgression();

        if (this.tickCount % 20 == 0) {
            updateAutonomousSurvival(level);
        }

        if (this.tickCount % 10 == 0) {
            selectTacticalTarget();
            collectAndShareNearbyLoot(level);
        }

        if (this.tickCount % 200 == 0) {
            rememberCurrentBiome(level);
        }
    }

    private void updateCombatProgression() {
        LivingEntity currentTarget = BrainUtil.getTargetOfEntity(this);

        if (this.observedTarget != null && !this.observedTarget.isAlive()) {
            LivingEntity killer = this.observedTarget.getLastHurtByMob();
            LivingEntity owner = getOwner();

            // Reward the team only when the teammate or its owner actually contributed.
            if (killer == this || (owner != null && killer == owner)) {
                this.companionKills++;
                if (owner instanceof ServerPlayer serverPlayer) {
                    gainExperience(serverPlayer, 30, "за совместный бой");
                }
            }

            this.observedTarget = null;
        }

        if (currentTarget != null && currentTarget.isAlive()) {
            this.observedTarget = currentTarget;
        }
    }

    private void gainExperience(ServerPlayer owner, int amount, String reason) {
        if (this.companionLevel >= MAX_LEVEL || amount <= 0) {
            return;
        }

        this.companionExperience += amount;
        boolean levelledUp = false;

        while (this.companionLevel < MAX_LEVEL) {
            int required = experienceForNextLevel();
            if (this.companionExperience < required) {
                break;
            }

            this.companionExperience -= required;
            this.companionLevel++;
            levelledUp = true;
            applyProgressionAttributes();
        }

        if (levelledUp) {
            setCustomName(Component.literal("Teammate · Lv. " + this.companionLevel));
            setCustomNameVisible(true);
            owner.sendSystemMessage(Component.literal(
                    "Твой напарник повысил уровень до " + this.companionLevel
                            + "! Он стал сильнее. (" + reason + ")"
            ));
        }
    }

    private int experienceForNextLevel() {
        return 100 + (this.companionLevel - 1) * 50;
    }

    private void applyProgressionAttributes() {
        double levelBonus = this.companionLevel - 1.0D;

        var maxHealth = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(40.0D + levelBonus * 2.0D);
        }

        var attackDamage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(5.0D + levelBonus * 0.35D);
        }

        var movementSpeed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (movementSpeed != null) {
            movementSpeed.setBaseValue(0.34D + Math.min(levelBonus * 0.004D, 0.06D));
        }

        setHealth(Math.min(getMaxHealth(), getHealth() + 2.0F));
    }

    private void rememberCurrentBiome(ServerLevel level) {
        String biomeId = level.getBiome(blockPosition())
                .unwrapKey()
                .map(Object::toString)
                .orElse("");

        if (biomeId.isBlank() || !this.visitedBiomes.add(biomeId)) {
            return;
        }

        while (this.visitedBiomes.size() > MAX_REMEMBERED_BIOMES) {
            this.visitedBiomes.remove(this.visitedBiomes.iterator().next());
        }

        if (getOwner() instanceof ServerPlayer owner) {
            gainExperience(owner, 20, "за исследование нового биома");
        }
    }

    /**
     * The companion gathers nearby world drops while travelling with its owner.
     * Items are delivered directly to the owner's inventory; player-thrown items
     * are deliberately ignored so the companion does not pick up things the
     * owner intentionally dropped.
     */
    private void collectAndShareNearbyLoot(ServerLevel level) {
        if (BrainUtil.getTargetOfEntity(this) != null || this.miningTarget != null) {
            return;
        }

        if (!(getOwner() instanceof ServerPlayer owner)
                || !owner.isAlive()
                || owner.level() != level
                || this.distanceToSqr(owner) > 18.0D * 18.0D) {
            return;
        }

        List<ItemEntity> nearbyItems = level.getEntitiesOfClass(
                ItemEntity.class,
                getBoundingBox().inflate(LOOT_SCAN_RANGE, 4.0D, LOOT_SCAN_RANGE),
                item -> {
                    if (!item.isAlive() || item.getItem().isEmpty()) {
                        return false;
                    }

                    Entity thrower = item.getOwner();
                    return thrower == null || !(thrower instanceof Player);
                }
        );

        ItemEntity nearestItem = nearbyItems.stream()
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);

        if (nearestItem == null) {
            return;
        }

        if (distanceToSqr(nearestItem) <= 2.25D) {
            ItemStack offered = nearestItem.getItem().copy();
            owner.getInventory().add(offered);

            if (offered.isEmpty()) {
                nearestItem.discard();
                BrainUtil.clearMemory(this, MemoryModuleType.WALK_TARGET);
            } else if (offered.getCount() != nearestItem.getItem().getCount()) {
                // Keep any remainder in the world if the owner's inventory was full.
                nearestItem.setItem(offered);
            }
            return;
        }

        // Move to the nearest useful drop only while not fighting.
        BrainUtil.setMemory(
                this,
                MemoryModuleType.WALK_TARGET,
                new WalkTarget(nearestItem, 1.12F, 1)
        );
    }

    /**
     * Chooses and executes one small survival task at a time. Mining is deliberately
     * limited to nearby oak logs and stone; blocks close to the owner are protected.
     * Drops are picked up by the existing loot-sharing routine and enter the shared
     * player inventory, which is also the source for automatic crafting.
     */
    private void updateAutonomousSurvival(ServerLevel level) {
        if (!(getOwner() instanceof ServerPlayer owner)
                || !owner.isAlive()
                || owner.level() != level
                || this.distanceToSqr(owner) > 20.0D * 20.0D) {
            clearMiningTask();
            return;
        }

        // The first meeting becomes the companion's home. If the owner changes
        // dimensions, the teammate establishes a new local camp instead of
        // trying to path to stale coordinates in another world.
        String currentDimension = level.dimension().toString();
        if (this.homePosition == null || !currentDimension.equals(this.homeDimension)) {
            setHomePosition(owner.blockPosition());
        }

        if (owner.isSleeping()) {
            setHomePosition(owner.blockPosition());
        }

        if (BrainUtil.getTargetOfEntity(this) != null) {
            ensureCombatWeapon();
            clearMiningTask();
            return;
        }

        craftAvailableTools(level, owner);
        ensureHomeBase(level, owner);
        runHomeFurnace(level, owner);
        craftAvailableTools(level, owner);
        ensureHomeBase(level, owner);

        CompanionSurvivalPlanner.Plan plan = CompanionSurvivalPlanner.choose(
                new CompanionSurvivalPlanner.Snapshot(
                        countItem(owner, Items.OAK_LOG),
                        countItem(owner, Items.OAK_PLANKS),
                        countItem(owner, Items.STICK),
                        countItem(owner, Items.COBBLESTONE),
                        countItem(owner, Items.RAW_IRON),
                        countItem(owner, Items.IRON_INGOT),
                        countItem(owner, Items.COAL),
                        hasTool(owner, Items.WOODEN_PICKAXE),
                        hasTool(owner, Items.STONE_PICKAXE),
                        hasTool(owner, Items.IRON_PICKAXE),
                        hasFurnaceAtHome(level),
                        hasFurnaceAtHome(level)
                                && level.getBlockEntity(furnacePosition()) instanceof AbstractFurnaceBlockEntity furnace
                                && !furnace.getItem(0).isEmpty()
                )
        );
        updateGoalText(owner, plan);

        if (plan.target() == CompanionSurvivalPlanner.ResourceTarget.NONE) {
            clearMiningTask();
            return;
        }

        Item requiredTool = switch (plan.target()) {
            case STONE -> hasTool(owner, Items.STONE_PICKAXE)
                    ? Items.STONE_PICKAXE : Items.WOODEN_PICKAXE;
            case COAL_ORE, IRON_ORE -> Items.STONE_PICKAXE;
            case OAK_LOG, NONE -> null;
        };
        if (requiredTool != null) {
            if (!hasTool(owner, requiredTool)) {
                clearMiningTask();
                return;
            }
            equipMiningTool(owner, requiredTool);
        }

        if (this.miningTarget == null || !isWantedResource(level, this.miningTarget, plan.target())) {
            this.miningTarget = findNearestResource(level, owner, plan.target());
            this.miningProgress = 0;
        }

        if (this.miningTarget == null) {
            return;
        }

        double targetX = this.miningTarget.getX() + 0.5D;
        double targetY = this.miningTarget.getY() + 0.5D;
        double targetZ = this.miningTarget.getZ() + 0.5D;
        double distance = this.distanceToSqr(targetX, targetY, targetZ);

        if (distance > 6.25D) {
            this.miningProgress = 0;
            getNavigation().moveTo(targetX, targetY, targetZ, 0.95D);
            return;
        }

        getNavigation().stop();
        this.miningProgress++;
        if (this.miningProgress >= 3) {
            BlockPos completed = this.miningTarget;
            this.miningTarget = null;
            this.miningProgress = 0;
            level.destroyBlock(completed, true, this);
        }
    }

    private void ensureHomeBase(ServerLevel level, ServerPlayer owner) {
        if (this.homePosition == null || !level.dimension().toString().equals(this.homeDimension)
                || owner.distanceToSqr(
                        this.homePosition.getX() + 0.5D,
                        this.homePosition.getY() + 0.5D,
                        this.homePosition.getZ() + 0.5D) > 32.0D * 32.0D) {
            return;
        }

        BlockPos tablePos = craftingTablePosition();
        if (!level.getBlockState(tablePos).is(Blocks.CRAFTING_TABLE)
                && level.getBlockState(tablePos).isAir()
                && level.getBlockState(tablePos.below()).isSolid()
                && consumeItems(owner, Items.CRAFTING_TABLE, 1)) {
            level.setBlockAndUpdate(tablePos, Blocks.CRAFTING_TABLE.defaultBlockState());
            owner.sendSystemMessage(Component.literal("Я поставил верстак у нашего лагеря."));
        }

        BlockPos furnacePos = furnacePosition();
        if (!level.getBlockState(furnacePos).is(Blocks.FURNACE)
                && level.getBlockState(furnacePos).isAir()
                && level.getBlockState(furnacePos.below()).isSolid()
                && consumeItems(owner, Items.FURNACE, 1)) {
            level.setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
            owner.sendSystemMessage(Component.literal("Печь готова. Теперь можно переплавлять железо."));
        }
    }

    private void runHomeFurnace(ServerLevel level, ServerPlayer owner) {
        if (!hasFurnaceAtHome(level)
                || !(level.getBlockEntity(furnacePosition()) instanceof AbstractFurnaceBlockEntity furnace)) {
            return;
        }

        ItemStack output = furnace.getItem(2);
        if (!output.isEmpty()) {
            ItemStack delivered = furnace.removeItem(2, output.getCount());
            owner.getInventory().add(delivered);
            if (!delivered.isEmpty()) {
                furnace.setItem(2, delivered);
            }
        }

        if (furnace.getItem(0).isEmpty()
                && countItem(owner, Items.RAW_IRON) > 0
                && (!furnace.getItem(1).isEmpty() || countItem(owner, Items.COAL) > 0)) {
            int amount = Math.min(3, countItem(owner, Items.RAW_IRON));
            ItemStack rawIron = takeItems(owner, Items.RAW_IRON, amount);
            if (!rawIron.isEmpty()) {
                furnace.setItem(0, rawIron);
            }
        }

        if (furnace.getItem(1).isEmpty() && countItem(owner, Items.COAL) > 0) {
            ItemStack fuel = takeItems(owner, Items.COAL, 1);
            if (!fuel.isEmpty()) {
                furnace.setItem(1, fuel);
            }
        }
    }

    private BlockPos craftingTablePosition() {
        return this.homePosition.offset(2, 0, 0);
    }

    private BlockPos furnacePosition() {
        return this.homePosition.offset(-2, 0, 0);
    }

    private boolean hasCraftingTableAtHome(ServerLevel level) {
        return this.homePosition != null
                && level.dimension().toString().equals(this.homeDimension)
                && level.getBlockState(craftingTablePosition()).is(Blocks.CRAFTING_TABLE);
    }

    private boolean hasFurnaceAtHome(ServerLevel level) {
        return this.homePosition != null
                && level.dimension().toString().equals(this.homeDimension)
                && level.getBlockState(furnacePosition()).is(Blocks.FURNACE);
    }

    private void updateGoalText(ServerPlayer owner, CompanionSurvivalPlanner.Plan plan) {
        boolean changed = !this.shortTermGoal.equals(plan.shortTermGoal())
                || !this.longTermGoal.equals(plan.longTermGoal());
        this.shortTermGoal = plan.shortTermGoal();
        this.longTermGoal = plan.longTermGoal();

        if (changed) {
            owner.sendSystemMessage(Component.literal("Напарник: " + this.shortTermGoal
                    + " · Долгая цель: " + this.longTermGoal));
        }
    }

    private void craftAvailableTools(ServerLevel level, ServerPlayer owner) {
        // Convert gathered oak into the materials needed for real 3x3 tool recipes.
        if (countItem(owner, Items.OAK_LOG) > 0 && countItem(owner, Items.OAK_PLANKS) < 8) {
            if (consumeItems(owner, Items.OAK_LOG, 1)) {
                owner.getInventory().add(new ItemStack(Items.OAK_PLANKS, 4));
            }
        }

        if (countItem(owner, Items.STICK) < 2 && countItem(owner, Items.OAK_PLANKS) >= 2) {
            if (consumeItems(owner, Items.OAK_PLANKS, 2)) {
                owner.getInventory().add(new ItemStack(Items.STICK, 4));
            }
        }

        if (!hasCraftingTableAtHome(level)
                && countItem(owner, Items.CRAFTING_TABLE) == 0
                && hasTool(owner, Items.WOODEN_PICKAXE)
                && countItem(owner, Items.OAK_PLANKS) >= 4
                && consumeItems(owner, Items.OAK_PLANKS, 4)) {
            owner.getInventory().add(new ItemStack(Items.CRAFTING_TABLE));
            owner.sendSystemMessage(Component.literal("Я изготовил верстак для нашей базы."));
        }

        if (hasCraftingTableAtHome(level)
                && !hasTool(owner, Items.WOODEN_PICKAXE)
                && !hasTool(owner, Items.STONE_PICKAXE)
                && !hasTool(owner, Items.IRON_PICKAXE)
                && countItem(owner, Items.OAK_PLANKS) >= 3
                && countItem(owner, Items.STICK) >= 2) {
            if (consumeItems(owner, Items.OAK_PLANKS, 3)
                    && consumeItems(owner, Items.STICK, 2)) {
                equipMiningTool(owner, Items.WOODEN_PICKAXE);
                owner.sendSystemMessage(Component.literal("Я скрафтил деревянную кирку."));
            }
        }

        if (hasCraftingTableAtHome(level)
                && !hasTool(owner, Items.STONE_PICKAXE)
                && hasTool(owner, Items.WOODEN_PICKAXE)
                && countItem(owner, Items.COBBLESTONE) >= 3
                && countItem(owner, Items.STICK) >= 2) {
            if (consumeItems(owner, Items.COBBLESTONE, 3)
                    && consumeItems(owner, Items.STICK, 2)) {
                equipMiningTool(owner, Items.STONE_PICKAXE);
                owner.sendSystemMessage(Component.literal("Я улучшил кирку до каменной."));
            }
        }

        if (hasTool(owner, Items.STONE_PICKAXE)
                && !hasFurnaceAtHome(level)
                && countItem(owner, Items.FURNACE) == 0
                && countItem(owner, Items.COBBLESTONE) >= 8
                && consumeItems(owner, Items.COBBLESTONE, 8)) {
            owner.getInventory().add(new ItemStack(Items.FURNACE));
            owner.sendSystemMessage(Component.literal("Я скрафтил печь для нашего лагеря."));
        }

        if (hasCraftingTableAtHome(level)
                && !hasTool(owner, Items.IRON_PICKAXE)
                && countItem(owner, Items.IRON_INGOT) >= 3
                && countItem(owner, Items.STICK) >= 2) {
            if (consumeItems(owner, Items.IRON_INGOT, 3)
                    && consumeItems(owner, Items.STICK, 2)) {
                equipMiningTool(owner, Items.IRON_PICKAXE);
                owner.sendSystemMessage(Component.literal("Я скрафтил железную кирку. Теперь можно копать глубже."));
            }
        }
    }

    private ItemStack takeItems(ServerPlayer owner, Item item, int amount) {
        int remaining = Math.max(0, amount);
        var inventory = owner.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(item)) {
                continue;
            }

            int consumed = Math.min(remaining, stack.getCount());
            stack.shrink(consumed);
            remaining -= consumed;
        }

        int taken = amount - remaining;
        return taken > 0 ? new ItemStack(item, taken) : ItemStack.EMPTY;
    }

    private int countItem(ServerPlayer owner, Item item) {
        int count = 0;
        var inventory = owner.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private boolean consumeItems(ServerPlayer owner, Item item, int amount) {
        int remaining = amount;
        var inventory = owner.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(item)) {
                continue;
            }

            int consumed = Math.min(remaining, stack.getCount());
            stack.shrink(consumed);
            remaining -= consumed;
        }
        return remaining == 0;
    }

    private boolean hasTool(ServerPlayer owner, Item tool) {
        return getMainHandItem().is(tool)
                || getOffhandItem().is(tool)
                || countItem(owner, tool) > 0;
    }

    private void equipMiningTool(ServerPlayer owner, Item tool) {
        if (getMainHandItem().is(tool)) {
            return;
        }

        if (getOffhandItem().is(tool)) {
            ItemStack main = getMainHandItem().copy();
            ItemStack off = getOffhandItem().copy();
            setItemSlot(EquipmentSlot.MAINHAND, off);
            setItemSlot(EquipmentSlot.OFFHAND, main);
            return;
        }

        if (!consumeItems(owner, tool, 1)) {
            return;
        }

        ItemStack current = getMainHandItem().copy();
        if (isSword(current)) {
            setItemSlot(EquipmentSlot.OFFHAND, current);
        } else if (!current.isEmpty()) {
            owner.getInventory().add(current);
        }
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
    }

    private void ensureCombatWeapon() {
        if (isSword(getMainHandItem())) {
            return;
        }

        if (isSword(getOffhandItem())) {
            ItemStack main = getMainHandItem().copy();
            ItemStack off = getOffhandItem().copy();
            setItemSlot(EquipmentSlot.MAINHAND, off);
            setItemSlot(EquipmentSlot.OFFHAND, main);
        }
    }

    private boolean isSword(ItemStack stack) {
        return stack.is(Items.WOODEN_SWORD)
                || stack.is(Items.STONE_SWORD)
                || stack.is(Items.IRON_SWORD)
                || stack.is(Items.GOLDEN_SWORD)
                || stack.is(Items.DIAMOND_SWORD)
                || stack.is(Items.NETHERITE_SWORD);
    }

    private boolean isWantedResource(ServerLevel level, BlockPos pos,
                                     CompanionSurvivalPlanner.ResourceTarget target) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        var state = level.getBlockState(pos);
        return switch (target) {
            case OAK_LOG -> state.is(Blocks.OAK_LOG);
            case STONE -> state.is(Blocks.STONE);
            case COAL_ORE -> state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE);
            case IRON_ORE -> state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE);
            case NONE -> false;
        };
    }

    private BlockPos findNearestResource(ServerLevel level, ServerPlayer owner,
                                         CompanionSurvivalPlanner.ResourceTarget target) {
        BlockPos origin = blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int dx = -10; dx <= 10; dx++) {
            for (int dy = -4; dy <= 3; dy++) {
                for (int dz = -10; dz <= 10; dz++) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) {
                        continue;
                    }

                    var state = level.getBlockState(candidate);
                    boolean matches = switch (target) {
                        case OAK_LOG -> state.is(Blocks.OAK_LOG);
                        case STONE -> state.is(Blocks.STONE);
                        case COAL_ORE -> state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE);
                        case IRON_ORE -> state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE);
                        case NONE -> false;
                    };
                    if (!matches || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
                        continue;
                    }

                    double ownerDx = candidate.getX() + 0.5D - owner.getX();
                    double ownerDy = candidate.getY() + 0.5D - owner.getY();
                    double ownerDz = candidate.getZ() + 0.5D - owner.getZ();
                    // Do not tear apart the player's immediate build area.
                    if (ownerDx * ownerDx + ownerDy * ownerDy + ownerDz * ownerDz < 36.0D) {
                        continue;
                    }

                    double dxToEntity = candidate.getX() + 0.5D - getX();
                    double dyToEntity = candidate.getY() + 0.5D - getY();
                    double dzToEntity = candidate.getZ() + 0.5D - getZ();
                    double distance = dxToEntity * dxToEntity
                            + dyToEntity * dyToEntity + dzToEntity * dzToEntity;
                    if (distance < nearestDistance) {
                        nearest = candidate;
                        nearestDistance = distance;
                    }
                }
            }
        }
        return nearest;
    }

    private void clearMiningTask() {
        this.miningTarget = null;
        this.miningProgress = 0;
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

        return hostile || attacksOwner || attacksTeammate || ownerFocusedTarget;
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
                                .startCondition(entity -> entity.getOwner() != null),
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
                        .speedModifier(1.16F)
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

        if (this.homePosition != null) {
            output.putInt("pprere_home_x", this.homePosition.getX());
            output.putInt("pprere_home_y", this.homePosition.getY());
            output.putInt("pprere_home_z", this.homePosition.getZ());
            output.putString("pprere_home_dimension", this.homeDimension);
        }

        output.putInt("pprere_level", this.companionLevel);
        output.putInt("pprere_experience", this.companionExperience);
        output.putInt("pprere_kills", this.companionKills);
        output.putString("pprere_short_term_goal", this.shortTermGoal);
        output.putString("pprere_long_term_goal", this.longTermGoal);
        output.putString("pprere_visited_biomes", String.join(";", this.visitedBiomes));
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

        int homeX = input.getIntOr("pprere_home_x", Integer.MIN_VALUE);
        int homeY = input.getIntOr("pprere_home_y", Integer.MIN_VALUE);
        int homeZ = input.getIntOr("pprere_home_z", Integer.MIN_VALUE);
        if (homeX != Integer.MIN_VALUE && homeY != Integer.MIN_VALUE && homeZ != Integer.MIN_VALUE) {
            this.homePosition = new BlockPos(homeX, homeY, homeZ);
            this.homeDimension = input.getString("pprere_home_dimension").orElse("");
        }

        this.companionLevel = Math.max(1, Math.min(MAX_LEVEL, input.getIntOr("pprere_level", 1)));
        this.companionExperience = Math.max(0, input.getIntOr("pprere_experience", 0));
        this.companionKills = Math.max(0, input.getIntOr("pprere_kills", 0));
        this.shortTermGoal = input.getString("pprere_short_term_goal")
                .orElse("Следую за тобой");
        this.longTermGoal = input.getString("pprere_long_term_goal")
                .orElse("Освоить каменные инструменты");

        input.getString("pprere_visited_biomes").ifPresent(value -> {
            if (!value.isBlank()) {
                for (String biome : value.split(";")) {
                    if (!biome.isBlank()) {
                        this.visitedBiomes.add(biome);
                    }
                }
            }
        });

        while (this.visitedBiomes.size() > MAX_REMEMBERED_BIOMES) {
            this.visitedBiomes.remove(this.visitedBiomes.iterator().next());
        }

        applyProgressionAttributes();
    }
}
