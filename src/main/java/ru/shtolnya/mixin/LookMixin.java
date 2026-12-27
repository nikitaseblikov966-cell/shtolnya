package ru.shtolnya.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.shtolnya.Shtolnya;

@Mixin(Entity.class)
public class LookMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void shtolnya$freeLook(double dx, double dy, CallbackInfo ci) {
        if (!Shtolnya.freeLooking || (Object) this != MinecraftClient.getInstance().player) return;
        Shtolnya.camYaw += (float) dx * 0.15F;
        Shtolnya.camPitch = MathHelper.clamp(Shtolnya.camPitch + (float) dy * 0.15F, -90F, 90F);
        ci.cancel();
    }
}
