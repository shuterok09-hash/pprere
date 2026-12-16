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
                .then(Commands.literal("follow").executes(context -> setOrder(context.getSource(), TeammateEntity.Order.FOLLOW)))
                .then(Commands.literal("guard").executes(context -> setOrder(context.getSource(), TeammateEntity.Order.GUARD)))
                .then(Commands.literal("stay").executes(context -> setOrder(context.getSource(), TeammateEntity.Order.HOLD)))
                .then(Commands.literal("focus").executes(context -> focus(context.getSource())))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
        );
    }

    private static int spawn(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();

        if (!ownedNearby(player).isEmpty()) {
            source.sendSuccess(() -> Component.literal("У тебя уже есть напарник поблизости. Используй /teammate follow, /teammate guard или /teammate stay."), false);
            return 0;
        }

        TeammateEntity teammate = new TeammateEntity(ModEntities.TEAMMATE, level);
        teammate.snapTo(player.getX() + 1.25D, player.getY(), player.getZ() + 1.25D, player.getYRot(), 0.0F);
        teammate.setOwnerUUID(player.getUUID());
        teammate.setOrder(TeammateEntity.Order.FOLLOW);
        teammate.setCustomName(Component.literal("Teammate"));
        teammate.setCustomNameVisible(true);
        teammate.setPersistenceRequired();
        teammate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        teammate.setHealth(teammate.getMaxHealth());

        if (!level.addFreshEntity(teammate)) {
            source.sendFailure(Component.literal("Не получилось создать напарника."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Напарник создан. Он прикрывает тебя и сам выбирает угрозы. Команды: /teammate follow, /teammate guard, /teammate stay, /teammate status."), false);
        return 1;
    }

    private static int setOrder(CommandSourceStack source, TeammateEntity.Order order)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<TeammateEntity> teammates = ownedNearby(player);

        if (teammates.isEmpty()) {
            source.sendFailure(Component.literal("Рядом нет твоего напарника. Создай его командой /teammate spawn."));
            return 0;
        }

        teammates.forEach(teammate -> teammate.setOrder(order));
        String message = switch (order) {
            case FOLLOW -> "Напарник следует за тобой и вступает в бой с ближайшими угрозами.";
            case GUARD -> "Режим охраны: напарник держится рядом и в первую очередь атакует врагов, нацелившихся на тебя.";
            case HOLD -> "Напарник удерживает позицию и защищает ближайшую область.";
        };
        source.sendSuccess(() -> Component.literal(message), false);
        return teammates.size();
    }

    private static int focus(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<TeammateEntity> teammates = ownedNearby(player);

        if (teammates.isEmpty()) {
            source.sendFailure(Component.literal("Рядом нет твоего напарника."));
            return 0;
        }

        int focused = 0;
        for (TeammateEntity teammate : teammates) {
            if (teammate.focusOwnerTarget()) {
                focused++;
            }
        }

        if (focused == 0) {
            source.sendFailure(Component.literal("Сначала атакуй противника сам — напарник подхватит твою цель. Он не будет фокусировать мирных существ."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Напарник переключился на твою цель. Команда получила общий фокус."), false);
        return focused;
    }

    private static int status(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<TeammateEntity> teammates = ownedNearby(player);

        if (teammates.isEmpty()) {
            source.sendFailure(Component.literal("Твоего напарника поблизости нет."));
            return 0;
        }

        for (TeammateEntity teammate : teammates) {
            String mode = switch (teammate.getOrder()) {
                case FOLLOW -> "следует за тобой";
                case GUARD -> "охраняет тебя";
                case HOLD -> "удерживает позицию";
            };
            String health = String.format("%.0f/%.0f HP", teammate.getHealth(), teammate.getMaxHealth());
            String target = teammate.getTarget() == null
                    ? "цель: нет"
                    : "цель: " + teammate.getTarget().getDisplayName().getString();
            source.sendSuccess(() -> Component.literal("Teammate: " + mode + " · " + health + " · " + target), false);
        }

        return teammates.size();
    }

    private static List<TeammateEntity> ownedNearby(ServerPlayer player) {
        return player.level().getEntitiesOfClass(
                TeammateEntity.class,
                player.getBoundingBox().inflate(128.0D),
                teammate -> player.getUUID().equals(teammate.getOwnerUuid())
        );
    }
}
