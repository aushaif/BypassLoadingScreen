package dev.aushaif.bls.mixin;

import dev.aushaif.bls.Options;
import dev.aushaif.bls.Session;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only postpone the reload decision. Vanilla can accept and download each pack immediately. */
@Mixin(ServerPackManager.class)
abstract class Batch implements Session.Batch {
    @Shadow @Final private Runnable updateRequest;
    @Unique private long bls$first, bls$deadline;
    @Unique private boolean bls$waiting;

    @Inject(method = "pushPack", at = @At("HEAD"))
    private void bls$offer(CallbackInfo ci) {
        if (Options.WINDOW_MS == 0) return;
        long now = System.nanoTime();
        if (!bls$waiting) bls$first = now;
        bls$waiting = true;
        bls$deadline = bls$first + Math.min(4_000_000_000L,
                now - bls$first + Options.WINDOW_MS * 1_000_000L);
    }

    @Inject(method = "triggerReloadIfNeeded", at = @At("HEAD"), cancellable = true)
    private void bls$delay(CallbackInfo ci) {
        if (!bls$waiting) return;
        if (System.nanoTime() - bls$deadline < 0) ci.cancel();
        else bls$waiting = false;
    }

    // The manager is event driven. Wake it once, even if every download was cached.
    public void bls$poll(long now) {
        if (bls$waiting && now - bls$deadline >= 0) {
            bls$waiting = false;
            updateRequest.run();
        }
    }

    @Inject(method = {"popAll", "resetPromptStatus", "rejectServerPacks", "pushLocalPack"}, at = @At("HEAD"))
    private void bls$cancel(CallbackInfo ci) {
        bls$waiting = false;
    }
}
