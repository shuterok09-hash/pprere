package ru.pprere;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.pprere.command.TeammateCommands;
import ru.pprere.entity.ModEntities;

public final class TeammateMod implements ModInitializer {
    public static final String MOD_ID = "pprere";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(
                ModEntities.TEAMMATE,
                ModEntities.createAttributes()
        );
        TeammateCommands.register();
        LOGGER.info("PPRERE Teammate initialized — deterministic companion, no external AI.");
    }
}
