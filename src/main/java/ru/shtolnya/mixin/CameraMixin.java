package ru.shtolnya.mixin;

import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.shtolnya.Shtolnya;

@Mixin(Camera.class)
public class CameraMixin {
    @ModifyArgs(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V", ordinal = 0))
    private void shtolnya$rotate(Args args) {
        if (!Shtolnya.freeLooking) return;
        args.set(0, Shtolnya.camYaw);
        args.set(1, Shtolnya.camPitch);
    }
}
