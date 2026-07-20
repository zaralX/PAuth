package ru.zaralx.pauth.event;

import ru.zaralx.pauth.i18n.Messages;
import com.mojang.brigadier.context.ParsedCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import ru.zaralx.pauth.Pauth;
import ru.zaralx.pauth.auth.AuthManager;
import ru.zaralx.pauth.command.AuthCommands;
import ru.zaralx.pauth.data.PlayerDatabase;
import ru.zaralx.pauth.data.PlayerEntry;

import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = Pauth.MODID)
public class AuthEvents {

    private static final Set<String> ALLOWED_COMMANDS = Set.of("register", "reg", "login", "l");

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        AuthCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null || server.usesAuthentication()) return; // online-mode: nothing to do

        PlayerEntry entry = PlayerDatabase.get(player.getGameProfile().getName());
        if (entry != null && entry.premium) {
            AuthManager.recordLogin(player);
            player.sendSystemMessage(Component.literal(Messages.t(Messages.Key.PREMIUM_OK)));
            return;
        }
        boolean registered = entry != null && entry.passwordHash != null;
        if (registered && AuthManager.sessionValid(entry, player.getIpAddress())) {
            AuthManager.recordLogin(player);
            player.sendSystemMessage(Component.literal(Messages.t(Messages.Key.SESSION_RESTORED)));
            return;
        }
        AuthManager.lock(player, registered);
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!AuthManager.isLocked(player)) {
            AuthManager.recordLogin(player); // refresh session ip/time
        }
        AuthManager.onDisconnect(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AuthManager.tick(player);
        }
    }

    @SubscribeEvent
    public static void onChat(ServerChatEvent event) {
        if (AuthManager.isLocked(event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().sendSystemMessage(Component.literal(Messages.t(Messages.Key.MUST_LOGIN_FIRST)));
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent event) {
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !AuthManager.isLocked(player)) return;

        List<ParsedCommandNode<CommandSourceStack>> nodes = event.getParseResults().getContext().getNodes();
        String root = nodes.isEmpty() ? "" : nodes.get(0).getNode().getName();
        if (!ALLOWED_COMMANDS.contains(root)) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal(Messages.t(Messages.Key.ONLY_AUTH_COMMANDS)));
        }
    }

    // NeoForge's PlayerInteractEvent is abstract; each concrete subclass must be subscribed
    // separately (unlike Forge, where subscribing to the base type covered all of them).
    private static void cancelInteract(PlayerInteractEvent event) {
        if (event instanceof ICancellableEvent cancellable && AuthManager.isLocked(event.getEntity())) {
            cancellable.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        cancelInteract(event);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        cancelInteract(event);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        cancelInteract(event);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        cancelInteract(event);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        cancelInteract(event);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (AuthManager.isLocked(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingIncomingDamageEvent event) {
        // No damage to or from players in limbo
        if (event.getEntity() instanceof ServerPlayer victim && AuthManager.isLocked(victim)) {
            event.setCanceled(true);
        } else if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && AuthManager.isLocked(attacker)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() != null && AuthManager.isLocked(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && AuthManager.isLocked(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        if (AuthManager.isLocked(event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().getInventory().add(event.getEntity().getItem());
        }
    }

    @SubscribeEvent
    public static void onItemPickup(ItemEntityPickupEvent.Pre event) {
        if (AuthManager.isLocked(event.getPlayer())) {
            event.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
        }
    }
}
