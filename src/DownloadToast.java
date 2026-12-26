package dev.aushaif.bls.mixin;

import dev.aushaif.bls.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Only the server pack download listener, never the consent dialog or unrelated toasts.
@Mixin(targets = "net.minecraft.client.resources.server.DownloadedPackSource$3")
abstract class DownloadToast {
    @Shadow private int failCount;

    @Inject(method = "updateToast", at = @At("HEAD"), cancellable = true)
    private void bls$progress(CallbackInfo ci) {
        if (Options.HIDE_DOWNLOAD && failCount == 0) ci.cancel();
    }
}
