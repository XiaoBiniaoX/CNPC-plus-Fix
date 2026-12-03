package bin.cnpcplus.api.preview;

import bin.cnpcplus.CnpcPlus;
import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

/** Common-side visual exporters, shared by local and server clone previews. */
public final class ClonePreviewApi {
    public static final String EXTENSIONS = "CNPCPlusPreviewExtensions";
    private static final ConcurrentSkipListMap<ResourceLocation, SnapshotProvider> PROVIDERS = new ConcurrentSkipListMap<>();
    private ClonePreviewApi() { }

    @FunctionalInterface
    public interface SnapshotProvider {
        /** Read-only display data only; worldDirectory can be null for a local client clone. */
        NBTTagCompound snapshot(NBTTagCompound savedNpc, File worldDirectory) throws IOException;
    }

    public static void register(ResourceLocation id, SnapshotProvider provider) {
        if (PROVIDERS.putIfAbsent(Objects.requireNonNull(id, "id"), Objects.requireNonNull(provider, "provider")) != null)
            throw new IllegalStateException("Duplicate clone preview provider: " + id);
    }

    public static boolean hasProviders() { return !PROVIDERS.isEmpty(); }

    /** Detached, ID-keyed visual data. One failing exporter does not hide other models. */
    public static NBTTagCompound snapshot(NBTTagCompound savedNpc, File worldDirectory) {
        NBTTagCompound out = new NBTTagCompound();
        PROVIDERS.forEach((id, provider) -> {
            try {
                NBTTagCompound visual = provider.snapshot(savedNpc.copy(), worldDirectory);
                if (visual != null && !visual.isEmpty()) out.setTag(id.toString(), visual.copy());
            } catch (IOException | RuntimeException | LinkageError error) {
                CnpcPlus.LOGGER.warn("[preview] {} snapshot failed", id, error);
            }
        });
        return out;
    }
}
