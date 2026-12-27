package ru.shtolnya.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.shtolnya.Module;

@Mixin(BackgroundRenderer.class)
public class FogMixin {
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void shtolnya$noFog(Camera camera, BackgroundRenderer.FogType type, float distance, boolean thick, CallbackInfo ci) {
        if (!Module.NO_FOG.on() || !camera.getSubmergedFluidState().isEmpty()) return;
        Entity e = camera.getFocusedEntity();
        if (e instanceof LivingEntity && ((LivingEntity) e).hasStatusEffect(StatusEffects.BLINDNESS)) return;
        RenderSystem.fogStart(distance * 4);
        RenderSystem.fogEnd(distance * 5);
    }
}
