package de.eisi05.npc.api.wrapper.objects;

import com.mojang.brigadier.CommandDispatcher;
import de.eisi05.npc.api.utils.Reflections;
import de.eisi05.npc.api.utils.Versions;
import de.eisi05.npc.api.wrapper.Mapping;
import de.eisi05.npc.api.wrapper.Wrapper;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

@Mapping(range = @Mapping.Range(from = Versions.V1_20_6, to = Versions.V26_4), path = "net.minecraft.server.MinecraftServer")
public class WrappedMinecraftServer extends Wrapper
{
    public static final WrappedMinecraftServer INSTANCE = new WrappedMinecraftServer(Reflections.invokeMethod(Bukkit.getServer(), "getServer").get());

    private WrappedMinecraftServer(Object handle)
    {
        super(handle);
    }

    public static int getCurrentTick()
    {
        return Reflections.getStaticField(INSTANCE.handle.getClass(), "currentTick");
    }

    @Mapping(range = @Mapping.Range(from = Versions.V1_20_6, to = Versions.V26_4), path = "vanillaCommandDispatcher")
    public @NotNull WrappedMinecraftServer commands()
    {
        return new WrappedMinecraftServer(getWrappedFieldValue());
    }

    @Mapping(range = @Mapping.Range(from = Versions.V26_1, to = Versions.V26_4), path = "registryAccess")
    @Mapping(fixed = @Mapping.Fixed(Versions.V1_21_11), path = "bc")
    @Mapping(fixed = @Mapping.Fixed(Versions.V1_21_9), path = "bg")
    @Mapping(range = @Mapping.Range(from = Versions.V1_21_2, to = Versions.V1_21_6), path = "ba")
    @Mapping(range = @Mapping.Range(from = Versions.V1_20_6, to = Versions.V1_21), path = "bc")
    public Object registryAccess()
    {
        return invokeWrappedMethod();
    }

    @Mapping(range = @Mapping.Range(from = Versions.V26_4, to = Versions.V26_4), path = "dispatcher")
    @Mapping(range = @Mapping.Range(from = Versions.V26_1, to = Versions.V26_3), path = "getDispatcher")
    @Mapping(range = @Mapping.Range(from = Versions.V1_20_6, to = Versions.V1_21_11), path = "a")
    @SuppressWarnings("unchecked")
    public @NotNull CommandDispatcher<Object> getCommandDispatcher()
    {
        if(!Versions.isCurrentVersionSmallerThan(Versions.V26_4))
            return (CommandDispatcher<Object>) Reflections.getField(commands().getHandle(), getPath()).get();

        return (CommandDispatcher<Object>) Reflections.invokeMethod(commands().getHandle(), getPath()).get();
    }

    @Mapping(range = @Mapping.Range(from = Versions.V26_1, to = Versions.V26_4), path = "createCommandSourceStack")
    @Mapping(fixed = @Mapping.Fixed(Versions.V1_21_11), path = "aG")
    @Mapping(fixed = @Mapping.Fixed(Versions.V1_21_9), path = "aK")
    @Mapping(range = @Mapping.Range(from = Versions.V1_21_2, to = Versions.V1_21_6), path = "aH")
    @Mapping(range = @Mapping.Range(from = Versions.V1_20_6, to = Versions.V1_21), path = "aI")
    public @NotNull WrappedCommandSourceStack createCommandSourceStack()
    {
        return new WrappedCommandSourceStack(invokeWrappedMethod());
    }

    public static Object vanillaRegistry() {
        return Reflections.invokeStaticMethod("net.minecraft.data.registries.VanillaRegistries",
                Versions.isCurrentVersionSmallerThan(Versions.V26_1) ? "a" :
                        Versions.isCurrentVersionSmallerThan(Versions.V26_3) ? "createLookup" : "createWorldLookup").get();
    }
}
