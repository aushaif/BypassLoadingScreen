package dev.aushaif.bls.mixin;

import dev.aushaif.bls.Session;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// Minecraft calls configureForServerControl from this connection thread.
// The selected address is available even before Netty publishes its remote address.
@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$1")
abstract class Join implements Session.Target {
    @Shadow @Final ServerData val$server;

    public String bls$address() {
        return val$server.ip;
    }
}
