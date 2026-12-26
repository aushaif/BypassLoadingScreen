package dev.aushaif.bls.mixin;

import dev.aushaif.bls.Options;
import dev.aushaif.bls.PackState;
import dev.aushaif.bls.Session;
import java.net.URL;
import java.util.UUID;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackReloadConfig;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DownloadedPackSource.class)
abstract class Packs implements Session {
    @Shadow public abstract void popAll();
    @Shadow @Final private ServerPackManager manager;
    @Shadow private PackReloadConfig.Callbacks pendingReload;
    @Unique private final PackState bls$state = new PackState();

    @Inject(method = "configureForServerControl", at = @At("HEAD"))
    private void bls$connect(Connection link, ServerPackManager.PackPromptStatus prompt, CallbackInfo ci) {
        String key = Session.key(Thread.currentThread(), link.getRemoteAddress());
        if (bls$state.connect(key,
                prompt == ServerPackManager.PackPromptStatus.DECLINED)) popAll();
    }

    @Inject(method = {"configureForLocalWorld", "rejectServerPacks"}, at = @At("HEAD"))
    private void bls$reset(CallbackInfo ci) {
        bls$local();
    }

    public void bls$pump() {
        ((Session.Batch)manager).bls$poll(System.nanoTime());
    }

    public void bls$local() {
        if (bls$state.leave()) popAll();
    }

    @Inject(method = "pushPack", at = @At("HEAD"))
    private void bls$request(UUID uuid, URL url, String hash, CallbackInfo ci) {
        if (bls$state.request(uuid, hash)) manager.popAll();
    }

    // Leave permission reset and feedback cleanup to vanilla.
    @Redirect(method = "cleanupAfterDisconnect", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/resources/server/ServerPackManager;popAll()V"))
    private void bls$disconnect(ServerPackManager manager) {
        if (!bls$state.disconnect(Options.KEEP, pendingReload != null)) manager.popAll();
    }

    // Only reached after vanilla consent, cache lookup and verification.
    @Inject(method = "startReload", at = @At("HEAD"), cancellable = true)
    private void bls$reuse(PackReloadConfig.Callbacks task, CallbackInfo ci) {
        if (Options.KEEP && bls$state.begin(bls$files(task), pendingReload != null)) {
            ci.cancel();
            task.onSuccess();
        }
    }

    @Unique private static java.util.List<PackState.FileRef> bls$files(PackReloadConfig.Callbacks task) {
        var files = new java.util.ArrayList<PackState.FileRef>();
        for (var pack : task.packsToLoad()) files.add(new PackState.FileRef(pack.id(), pack.path()));
        return files;
    }

    @Inject(method = "onReloadSuccess", at = @At("HEAD"))
    private void bls$loaded(CallbackInfo ci) {
        if (pendingReload != null) bls$state.success(bls$files(pendingReload));
    }

    @Inject(method = "popPack", at = @At("HEAD"))
    private void bls$remove(UUID uuid, CallbackInfo ci) {
        bls$state.remove(uuid);
    }

    @Inject(method = {"onRecovery", "onRecoveryFailure", "popAll"}, at = @At("HEAD"))
    private void bls$invalidate(CallbackInfo ci) {
        bls$state.clear();
    }
}
