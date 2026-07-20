package ru.zaralx.pauth.mixin;

import ru.zaralx.pauth.i18n.Messages;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.zaralx.pauth.Config;
import ru.zaralx.pauth.Pauth;
import ru.zaralx.pauth.auth.AuthManager;
import ru.zaralx.pauth.auth.PremiumResolver;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Premium (licensed) account detection on an offline-mode server (1.20.2+ login flow).
 *
 * 1. handleHello (client sent its username) is intercepted before vanilla runs. The decision
 *    "attempt premium auth?" may need a Mojang API call, so the packet is cancelled and resolved
 *    asynchronously, then handleHello is re-invoked with the decision cached.
 * 2. A redirect on {@code MinecraftServer#usesAuthentication()} makes vanilla take its own
 *    online-mode branch (encryption request -> client key -> Mojang hasJoined) for premium
 *    candidates only. Genuine licensed clients pass; others are kicked as "unverified username".
 * 3. startClientVerification(GameProfile) receives the finished profile (real Mojang profile for
 *    verified premium players); we record the verification there and optionally swap the UUID.
 */
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {

    @Shadow @Final MinecraftServer server;
    @Shadow @Final public Connection connection;

    @Shadow public abstract void disconnect(Component reason);

    @Unique private volatile PremiumResolver.Decision pauth$decision;
    @Unique private volatile boolean pauth$resolving;

    @Inject(method = "handleHello", at = @At("HEAD"), cancellable = true)
    private void pauth$resolvePremium(ServerboundHelloPacket packet, CallbackInfo ci) {
        if (this.server.usesAuthentication()) return; // online-mode server: vanilla handles everything
        if (this.pauth$decision != null) return; // decision made, let vanilla run (see redirect)

        ci.cancel();
        if (this.pauth$resolving) return; // duplicate hello while resolving
        this.pauth$resolving = true;

        PremiumResolver.resolve(packet.name()).thenAccept(decision -> {
            if (!this.connection.isConnected()) return;
            if (decision == PremiumResolver.Decision.DISCONNECT) {
                this.disconnect(Component.literal(
                        Messages.t(Messages.Key.LICENSE_CHECK_FAILED)));
                return;
            }
            this.pauth$decision = decision;
            try {
                ((ServerLoginPacketListenerImpl) (Object) this).handleHello(packet);
            } catch (Exception e) {
                Pauth.LOGGER.error("PAuth: login failed for {}", packet.name(), e);
                this.disconnect(Component.literal(Messages.t(Messages.Key.INTERNAL_LOGIN_ERROR)));
            }
        });
    }

    @Redirect(method = "handleHello",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;usesAuthentication()Z"))
    private boolean pauth$forceAuthForPremium(MinecraftServer server) {
        if (server.usesAuthentication()) return true;
        return this.pauth$decision == PremiumResolver.Decision.PREMIUM;
    }

    /**
     * Called with the finished profile for both the premium (post hasJoined) and offline paths.
     * We only act on premium candidates: record the verification, and optionally replace the real
     * Mojang UUID with the offline-style one so player data stays stable across auth modes.
     */
    @ModifyVariable(method = "startClientVerification", at = @At("HEAD"), argsOnly = true)
    private GameProfile pauth$onVerify(GameProfile profile) {
        if (this.server.usesAuthentication()) return profile;
        if (this.pauth$decision != PremiumResolver.Decision.PREMIUM) return profile;
        if (profile == null || profile.getId() == null) return profile;

        // Session server confirmed this player owns the account
        AuthManager.onPremiumVerified(profile.getName(), profile.getId());

        if (!Config.OFFLINE_UUID_FOR_PREMIUM.get()) return profile;
        GameProfile offline = new GameProfile(
                UUID.nameUUIDFromBytes(("OfflinePlayer:" + profile.getName()).getBytes(StandardCharsets.UTF_8)),
                profile.getName());
        offline.getProperties().putAll(profile.getProperties());
        return offline;
    }
}
