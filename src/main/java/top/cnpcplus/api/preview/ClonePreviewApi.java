package top.cnpcplus.api.preview;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Common-side model display data exporters. Register during mod setup on both physical sides. */
public final class ClonePreviewApi {
    private static final ConcurrentSkipListMap<ResourceLocation, SnapshotProvider> PROVIDERS = new ConcurrentSkipListMap<>();
    private ClonePreviewApi() {}

    @FunctionalInterface
    public interface SnapshotProvider {
        /** May run on the preview IO worker. Read only; export visual data, never scripts or live entities. */
        CompoundTag snapshot(CompoundTag savedNpc, File worldDirectory) throws IOException;
    }

    public static void register(ResourceLocation id, SnapshotProvider provider) {
        if (PROVIDERS.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(provider)) != null)
            throw new IllegalStateException("Duplicate clone preview provider: " + id);
    }

    public static boolean hasProviders() { return !PROVIDERS.isEmpty(); }

    /** Returns detached extension data keyed by addon ID. A failing addon does not hide native visuals. */
    public static CompoundTag snapshot(CompoundTag savedNpc, File worldDirectory) {
        CompoundTag out = new CompoundTag();
        PROVIDERS.forEach((id, provider) -> {
            try {
                CompoundTag data = provider.snapshot(savedNpc, worldDirectory);
                if (data != null && !data.isEmpty()) out.put(id.toString(), data.copy());
            } catch (IOException | RuntimeException | LinkageError error) {
                org.slf4j.LoggerFactory.getLogger("cnpcplus").warn("[preview] {} snapshot failed", id, error);
            }
        });
        return out;
    }
}
