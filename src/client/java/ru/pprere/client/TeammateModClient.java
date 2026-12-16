package ru.pprere.client;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import ru.pprere.entity.ModEntities;

@SuppressWarnings({"rawtypes", "unchecked"})
public final class TeammateModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Reuse the vanilla skeleton renderer for the first playable prototype.
        // TeammateEntity extends Skeleton, so its vanilla model and texture are compatible.
        EntityRenderers.register(ModEntities.TEAMMATE, (EntityRendererProvider) SkeletonRenderer::new);
    }
}
