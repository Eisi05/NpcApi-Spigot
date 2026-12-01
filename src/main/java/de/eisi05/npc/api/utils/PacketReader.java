package de.eisi05.npc.api.utils;

import de.eisi05.npc.api.NpcApi;
import de.eisi05.npc.api.enums.ClickActionType;
import de.eisi05.npc.api.events.NpcInteractEvent;
import de.eisi05.npc.api.manager.NpcManager;
import de.eisi05.npc.api.objects.NPC;
import de.eisi05.npc.api.wrapper.enums.InteractionHand;
import de.eisi05.npc.api.wrapper.objects.WrappedMinecraftServer;
import de.eisi05.npc.api.wrapper.objects.WrappedServerPlayer;
import de.eisi05.npc.api.wrapper.packets.*;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Difficulty;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * The {@link PacketReader} class is responsible for injecting a custom Netty channel handler into a player's network pipeline to intercept incoming packets. It
 * specifically listens for packets related to entity interaction (e.g., attacking or interacting with NPCs) and dispatches custom events based on these
 * interactions. It also allows for custom packet readers to be added.
 */
public class PacketReader
{
    private static final Map<UUID, Channel> channels = new HashMap<>();
    private static final List<BiConsumer<Player, Object>> readers = new ArrayList<>();
    private static final Map<UUID, Integer> cancelUseUntilTick = new ConcurrentHashMap<>();

    /**
     * Adds a custom packet reader to the list of readers. This reader will be called for every incoming packet processed by the injected handler.
     *
     * @param reader The {@link BiConsumer} to add. It accepts the {@link Player} and the raw packet {@link Object}. Must not be {@code null}.
     */
    public static void addReader(@NotNull BiConsumer<Player, Object> reader)
    {
        readers.add(reader);
    }

    /**
     * Injects a custom {@link ChannelDuplexHandler} into the specified player's Netty pipeline. This handler intercepts incoming packets to check for NPC
     * interactions. The handler is named after the plugin's name to avoid conflicts and ensure proper removal.
     *
     * @param player The {@link Player} whose pipeline is to be injected. Must not be {@code null}.
     */
    public static void inject(@NotNull Player player)
    {
        WrappedServerPlayer serverPlayer = WrappedServerPlayer.fromPlayer(player);

        Channel channel = serverPlayer.playerConnection().networkManager().channel();

        if(channel == null || NpcApi.plugin == null)
            return;

        channels.put(player.getUniqueId(), channel);

        if(channel.pipeline().get(NpcApi.plugin.getName()) != null)
            return;

        ChannelDuplexHandler duplexHandler = new ChannelDuplexHandler()
        {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception
            {
                try
                {
                    checkForPacket(msg, player);
                }
                catch(Exception e)
                {
                    NpcApi.plugin.getLogger().severe("Error processing packet in checkForPacket: ");
                    e.printStackTrace();
                }

                readers.forEach(consumer -> consumer.accept(player, msg));

                super.channelRead(ctx, msg);
            }

            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception
            {
                if(PacketWrapper.PacketHolder.is(msg, DifficultyPacket.class))
                {
                    DifficultyPacket difficultyPacket = PacketWrapper.PacketHolder.wrap(msg, DifficultyPacket.class);
                    if(difficultyPacket.getDifficulty() == Difficulty.PEACEFUL)
                    {
                        Bukkit.getScheduler().runTask(NpcApi.plugin, () ->
                        {
                            long amount = NpcManager.unloadMonsterNpcs(player.getWorld());
                            if(amount <= 0)
                                return;

                            if(!player.isOp() && !player.hasPermission("npc.admin"))
                                return;

                            player.sendMessage(ChatColor.RED + "Unloaded " + amount + " NPC(s) because the difficulty changed to peaceful!");
                        });
                    }
                    else
                    {
                        NpcManager.loadMonsterNpcs((location, runnable) ->
                        {
                            if(location.getWorld().equals(player.getWorld()))
                                Bukkit.getScheduler().runTask(NpcApi.plugin, runnable);
                        });
                    }
                }
                super.write(ctx, msg, promise);
            }
        };

        if(channel.pipeline().get("packet_handler") == null)
            channel.pipeline().addLast(NpcApi.plugin.getName(), duplexHandler);
        else
            channel.pipeline().addBefore("packet_handler", NpcApi.plugin.getName(), duplexHandler);
    }

    /**
     * Checks if the given packet is a {@link UseEntityPacket} and, if so, processes the interaction to dispatch a {@link NpcInteractEvent}. This method
     * is responsible for determining if a player has clicked or attacked an NPC.
     *
     * @param packet The raw packet object received from the Netty pipeline. Must not be {@code null}.
     * @param player The {@link Player} who sent the packet. Must not be {@code null}.
     */
    private static void checkForPacket(@NotNull Object packet, @NotNull Player player)
    {
        if(!PacketWrapper.PacketHolder.is(packet, PacketWrapper.PacketHolder.class))
            return;

        if(PacketWrapper.PacketHolder.is(packet, UseItemPacket.class))
        {
            int currentTick = WrappedMinecraftServer.getCurrentTick();
            Integer until = cancelUseUntilTick.remove(player.getUniqueId());

            if(until == null || currentTick > until)
                return;

            Bukkit.getScheduler().runTask(NpcApi.plugin, () ->
            {
                WrappedServerPlayer serverPlayer = WrappedServerPlayer.fromPlayer(player);
                serverPlayer.stopUsingItem();
                serverPlayer.sendPacket(AnimatePacket.create(serverPlayer, AnimatePacket.Animation.SWING_MAIN_HAND));
                player.updateInventory();
            });
        }

        int currentTick = WrappedMinecraftServer.getCurrentTick();
        if(!Versions.isCurrentVersionSmallerThan(Versions.V26_1) && PacketWrapper.PacketHolder.is(packet, AttackPacket.class))
        {
            NPC npc = NpcManager.fromId(PacketWrapper.PacketHolder.wrap(packet, AttackPacket.class).getId()).orElse(null);
            if(npc == null)
                return;

            callNpc(player, npc, ClickActionType.LEFT);
            cancelUseUntilTick.put(player.getUniqueId(), currentTick + 10);
            return;
        }

        if(!Versions.isCurrentVersionSmallerThan(Versions.V1_21_11) && PacketWrapper.PacketHolder.is(packet, PlayerActionPacket.class) &&
                PacketWrapper.PacketHolder.wrap(packet, PlayerActionPacket.class).getAction() == PlayerActionPacket.Action.STAB)
        {
            ItemStack mainItem = player.getInventory().getItemInMainHand();
            Object nmsItem = Var.toNmsItemStack(mainItem);

            Object component = Var.getComponent(nmsItem, Var.DataComponents.ATTACK_RANGE);

            boolean obfuscated = Versions.isCurrentVersionSmallerThan(Versions.V26_1);
            float minRange = (float) Reflections.invokeMethod(component, obfuscated ? "a" : "minReach").get();
            float maxRange = (float) Reflections.invokeMethod(component, obfuscated ? "b" : "maxReach").get();
            float hitboxMargin = (float) Reflections.invokeMethod(component, obfuscated ? "e" : "hitboxMargin").get();

            NPC targetNpc = NpcHitboxUtil.getHitNpcAlongStab(player, minRange, maxRange, hitboxMargin);
            if(targetNpc != null)
            {
                callNpc(player, targetNpc, ClickActionType.LEFT);
                cancelUseUntilTick.put(player.getUniqueId(), currentTick + 10);
            }
            return;
        }

        if(!PacketWrapper.PacketHolder.is(packet, UseEntityPacket.class))
            return;

        UseEntityPacket useEntityPacket = PacketWrapper.PacketHolder.wrap(packet, UseEntityPacket.class);

        int id = useEntityPacket.getId();

        NPC npc = NpcManager.fromId(id).orElse(null);
        if(npc == null)
            return;

        if(!Versions.isCurrentVersionSmallerThan(Versions.V26_1))
        {
            if(useEntityPacket.usingSecondaryAction() || useEntityPacket.getHand() == InteractionHand.OFF_HAND)
                return;

            callNpc(player, npc, ClickActionType.RIGHT);
            cancelUseUntilTick.put(player.getUniqueId(), currentTick + 10);
            return;
        }

        UseEntityPacket.Action action = useEntityPacket.getAction();
        if(action.getActionType() == UseEntityPacket.ActionType.ATTACK)
        {
            callNpc(player, npc, ClickActionType.LEFT);
            cancelUseUntilTick.put(player.getUniqueId(), currentTick + 10);
        }
        else if(action.getActionType() == UseEntityPacket.ActionType.INTERACT && action.getHand() == InteractionHand.MAIN_HAND)
        {
            callNpc(player, npc, ClickActionType.RIGHT);
            cancelUseUntilTick.put(player.getUniqueId(), currentTick + 10);
        }
    }

    /**
     * Calls the {@link NpcInteractEvent} for the specified player and NPC.
     *
     * @param player The {@link Player} who interacted with the NPC. Must not be {@code null}.
     * @param npc    The {@link NPC} that was interacted with. Must not be {@code null}.
     * @param type   The type of interaction (left or right click). Must not be {@code null}.
     */
    public static void callNpc(@NotNull Player player, @NotNull NPC npc, @NotNull ClickActionType type)
    {
        Bukkit.getScheduler().runTask(NpcApi.plugin, () -> Bukkit.getPluginManager().callEvent(new NpcInteractEvent(player, npc, type)));
    }

    /**
     * Uninjects the custom {@link ChannelDuplexHandler} from the specified player's Netty pipeline. This stops the interception of packets for that player.
     *
     * @param player The {@link Player} whose pipeline is to be uninject. Must not be {@code null}.
     */
    public static void uninject(@NotNull Player player)
    {
        Channel channel = channels.remove(player.getUniqueId());

        if(channel == null || NpcApi.plugin == null)
            return;

        if(channel.pipeline().get(NpcApi.plugin.getName()) != null)
            channel.pipeline().remove(NpcApi.plugin.getName());
    }

    /**
     * Uninjects the custom packet handler from all currently online players. This is typically called during plugin shutdown or reload.
     */
    public static void uninjectAll()
    {
        for(Player player : Bukkit.getOnlinePlayers())
            uninject(player);
    }

    /**
     * Injects the custom packet handler into all currently online players. This is typically called during plugin startup or after a reload.
     */
    public static void injectAll()
    {
        for(Player player : Bukkit.getOnlinePlayers())
            inject(player);
    }
}
