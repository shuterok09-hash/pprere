package ru.pprere.command;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.pprere.entity.ModEntities;
import ru.pprere.entity.TeammateEntity;

public final class TeammateCommands {
    private TeammateCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerRecruitmentCommand(dispatcher)
        );
    }

    /**
     * This is a one-time recruitment action only. There are deliberately no
     * commands for controlling the companion's movement or combat decisions.
     */
    private static void registerRecruitmentCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("teammate")
                .then(Commands.literal("spawn").executes(context -> spawn(context.getSource())))
        );
    }

    private static int spawn(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();

        if (!level.getEntitiesOfClass(
                TeammateEntity.class,
                player.getBoundingBox().inflate(128.0D),
                teammate -> player.getUUID().equals(teammate.getOwnerUuid())
        ).isEmpty()) {
            source.sendSuccess(() -> Component.literal("Твой напарник уже рядом. Он самостоятельно следует за тобой и действует без приказов."), false);
            return 0;
        }

        TeammateEntity teammate = new TeammateEntity(ModEntities.TEAMMATE, level);
        teammate.snapTo(
                player.getX() + 1.25D,
                player.getY(),
                player.getZ() + 1.25D,
                player.getYRot(),
                0.0F
        );
        teammate.setOwnerUUID(player.getUUID());
        teammate.setHomePosition(player.blockPosition());
        teammate.setCustomName(Component.literal("Teammate · Lv. 1"));
        teammate.setCustomNameVisible(true);
        teammate.setPersistenceRequired();
        teammate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        teammate.setHealth(teammate.getMaxHealth());

        if (!level.addFreshEntity(teammate)) {
            source.sendFailure(Component.literal("Не получилось встретить напарника."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal(
                "Твой напарник присоединился к приключению. Дальше он сам выбирает цели, защищает тебя, собирает добычу и развивается."
        ), false);
        return 1;
    }
}
