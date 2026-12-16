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

import java.util.List;

public final class TeammateCommands {
    private TeammateCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher)
        );
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("teammate")
                .then(Commands.literal("spawn").executes(context -> spawn(context.getSource())))
                .then(Commands.literal("follow").executes(context -> setFollowing(context.getSource(), true)))
                .then(Commands.literal("stay").executes(context -> setFollowing(context.getSource(), false)))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
        );
    }

    private static int spawn(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();

        if (!ownedNearby(player).isEmpty()) {
            source.sendSuccess(() -> Component.literal("У тебя уже есть напарник поблизости. Используй /teammate follow или /teammate stay."), false);
            return 0;
        }

        TeammateEntity teammate = new TeammateEntity(ModEntities.TEAMMATE, level);
        teammate.moveTo(player.getX() + 1.25D, player.getY(), player.getZ() + 1.25D, player.getYRot(), 0.0F);
        teammate.setOwnerUUID(player.getUUID());
        teammate.setFollowing(true);
        teammate.setCustomName(Component.literal("Teammate"));
        teammate.setCustomNameVisible(true);
        teammate.setPersistenceRequired();
        teammate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        teammate.setHealth(teammate.getMaxHealth());

        if (!level.addFreshEntity(teammate)) {
            source.sendFailure(Component.literal("Не получилось создать напарника."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Напарник создан. Команды: /teammate follow, /teammate stay, /teammate status."), false);
        return 1;
    }

    private static int setFollowing(CommandSourceStack source, boolean following) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<TeammateEntity> teammates = ownedNearby(player);

        if (teammates.isEmpty()) {
            source.sendFailure(Component.literal("Рядом нет твоего напарника. Создай его командой /teammate spawn."));
            return 0;
        }

        teammates.forEach(teammate -> teammate.setFollowing(following));
        String message = following
                ? "Напарник снова следует за тобой."
                : "Напарник остаётся на месте и отбивается от врагов.";
        source.sendSuccess(() -> Component.literal(message), false);
        return teammates.size();
    }

    private static int status(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<TeammateEntity> teammates = ownedNearby(player);

        if (teammates.isEmpty()) {
            source.sendFailure(Component.literal("Твоего напарника поблизости нет."));
            return 0;
        }

        for (TeammateEntity teammate : teammates) {
            String mode = teammate.isFollowing() ? "следует за тобой" : "стоит на месте";
            String health = String.format("%.0f/%.0f HP", teammate.getHealth(), teammate.getMaxHealth());
            source.sendSuccess(() -> Component.literal("Teammate: " + mode + " · " + health), false);
        }

        return teammates.size();
    }

    private static List<TeammateEntity> ownedNearby(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(
                TeammateEntity.class,
                player.getBoundingBox().inflate(128.0D),
                teammate -> player.getUUID().equals(teammate.getOwnerUUID())
        );
    }
}
