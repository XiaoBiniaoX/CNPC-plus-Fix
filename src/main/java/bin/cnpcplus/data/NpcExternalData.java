package bin.cnpcplus.data;

import bin.cnpcplus.CnpcPlus;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import noppes.npcs.CustomNpcs;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.EntityCustomNpc;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/**
 * NPC 的装备/脚本/商人/召唤师/高级/模型数据按内容哈希外置，实体 NBT 里只留引用。
 * 摘除点挂 {@code EntityNPCInterface.writeEntityToNBT} 的出口，和 1.20.1 的
 * {@code m_7380_} 一致：区块存档、克隆、灵魂石、任何读取实体 NBT 的工具都会经过这里。
 * 组件直写的快照（LinkedNpcController.readNpcData、GUI 同步包）不经过实体存档，仍拿内联数据。
 * 写盘当帧同步完成并读回校验，校验通过才摘除；旧档内联数据在读档时自动迁出。
 */
public final class NpcExternalData {
    /** parent 非空表示这组字段在子复合里（商人数据挂在 Role 里）。 */
    private static final class Group {
        static final Group SCRIPTS = new Group("scripts", "CNPCPlusScriptsRef", "", new String[]{"Scripts", "ScriptLanguage", "ScriptEnabled"});
        static final Group SPAWNER = new Group("spawner", "CNPCPlusSpawnerRef", "", new String[]{"CNPCPlusSpawnerEntries", "SpawnerNBT1", "SpawnerNBT2", "SpawnerNBT3", "SpawnerNBT4", "SpawnerNBT5", "SpawnerNBT6"});
        static final Group INVENTORY = new Group("inventory", "CNPCPlusInventoryRef", "", new String[]{"NpcInv", "DropChance", "Armor", "Weapons", "LootMode", "MinExp", "MaxExp", "TransformInv"});
        // RoleTrader.writeToNBT 直接写在**顶层**实体标签上（javap 证据：
        // EntityNPCInterface.func_70014_b 里 roleInterface.writeToNBT(aload_1)，
        // 只有 role==6 的 Companion 才另开 "Companion" 子复合）。
        // 顶层的 "Role" 是个 int（DataAdvanced.role 角色编号），不是复合标签，
        // 所以以前 parent="Role" 让 host() 恒为 null —— 商人 NBT 从来没被分离过。
        static final Group TRADER = new Group("trader", "CNPCPlusTraderRef", "", new String[]{"TraderMarket", "TraderCurrency", "TraderSold", "TraderIgnoreDamage", "TraderIgnoreNBT", "TraderPages", "TraderPage", "PageTitles", "FullPages"});
        static final Group ADVANCED = new Group("advanced", "CNPCPlusAdvancedRef", "", new String[]{"NpcLines", "NpcKilledLines", "NpcInteractLines", "NpcAttackLines",
                "NpcKillLines", "NpcInteractNPCLines", "CNPCPlusMeleeLines", "OrderedLines", "NpcIdleSound", "NpcAngrySound",
                "NpcHurtSound", "NpcDeathSound", "NpcStepSound", "DisablePitch", "CNPCPlusSoundArrays", "NPCDialogOptions",
                "BossBar", "BossColor", "CNPCPlusBossbar", "TransformAdvanced", "TransformRole"}, "Mercenary", "CNPCPlusFollower");
        static final Group MODEL = new Group("model", "CNPCPlusModelRef", "", new String[]{"NpcModelData", "TransformDisplay", "TransformJob"}, "Puppet", "CNPCPlusPuppet");
        static final Group RESISTANCES = new Group("resistances", "CNPCPlusResistancesRef", "", new String[]{"Resistances"});
        static final List<Group> BUILTINS = Collections.unmodifiableList(Arrays.asList(SCRIPTS, SPAWNER, INVENTORY, TRADER, ADVANCED, MODEL, RESISTANCES));
        static final List<Group> ALL = new ArrayList<>(BUILTINS);

        final String folder, reference, parent;
        final Set<String> keys;
        final String[] prefixes;
        Group(String folder, String reference, String parent, String[] keys, String... prefixes) {
            this.folder = folder; this.reference = reference; this.parent = parent;
            this.keys = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(keys)));
            this.prefixes = prefixes;
        }
        NBTTagCompound host(NBTTagCompound tag) {
            if (parent.isEmpty()) return tag;
            NBTBase base = tag.getTag(parent);
            return base instanceof NBTTagCompound ? (NBTTagCompound) base : null;
        }
        boolean includes(String key) {
            if (keys.contains(key)) return true;
            for (String prefix : prefixes) if (key.startsWith(prefix)) return true;
            return false;
        }
    }
    public static final class Store {
        private final Group group;
        private Store(Group group) { this.group = group; }
    }
    private static final class State {
        NBTTagCompound data;
        String hash, failedReference;
        CompletableFuture<Void> persisted;
    }
    private static final Map<Entity, Map<Group, State>> STATES = new WeakHashMap<>();
    private static final Map<ResourceLocation, Group> ADDONS = new LinkedHashMap<>();
    private static final Map<Path, CompletableFuture<Void>> WRITES = new HashMap<>();
    private static final String HASH = "[0-9a-f]{64}";
    private static final Map<Path, NBTTagCompound> READS = new LinkedHashMap<Path, NBTTagCompound>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Path, NBTTagCompound> entry) { return size() > 64; }
    };

    private NpcExternalData() { }

    private static Path path(Group group, String hash) {
        java.io.File root = CustomNpcs.getWorldSaveDirectory();
        if (root == null) throw new IllegalStateException("world save directory unavailable");
        return root.toPath().resolve("data/cnpcplus/" + group.folder).resolve(hash + ".dat");
    }

    private static Map<Group, State> states(Entity npc) { return STATES.computeIfAbsent(npc, ignored -> new HashMap<>()); }

    public static synchronized Store registerAddon(ResourceLocation id, String... keys) {
        if (id == null) throw new IllegalArgumentException("NBT store id is required");
        String domain = id.getNamespace();
        String name = id.getPath();
        if (domain.equals(".") || domain.equals("..") || domain.indexOf('/') >= 0 || domain.indexOf('\\') >= 0
                || name.indexOf('\\') >= 0)
            throw new IllegalArgumentException("Unsafe NBT store id: " + id);
        for (String part : name.split("/", -1)) if (part.isEmpty() || part.equals(".") || part.equals(".."))
            throw new IllegalArgumentException("Unsafe NBT store path: " + id);
        if (ADDONS.containsKey(id)) throw new IllegalStateException("NBT store already registered: " + id);
        if (keys == null || keys.length == 0) throw new IllegalArgumentException("At least one addon-owned NBT key is required");
        Set<String> selected = new HashSet<>();
        for (String key : keys) {
            if (key == null || key.trim().isEmpty() || key.startsWith("CNPCPlus") || isReservedKey(key))
                throw new IllegalArgumentException("Reserved or empty NBT key: " + key);
            for (Group builtin : Group.BUILTINS) if (builtin.includes(key))
                throw new IllegalArgumentException("NBT key belongs to CNPCplus: " + key);
            if (!selected.add(key)) throw new IllegalArgumentException("Duplicate NBT key: " + key);
            for (Group addon : ADDONS.values()) if (addon.includes(key))
                throw new IllegalArgumentException("NBT key already registered: " + key);
        }
        String prefix = "CNPCPlusAddon:" + id;
        Group group = new Group("addons/" + domain + "/" + name, prefix + ":Id", "", keys.clone());
        ADDONS.put(id, group);
        Group.ALL.add(group);
        return new Store(group);
    }

    private static boolean isReservedKey(String key) {
        return Arrays.asList("UUID", "id", "Pos", "Motion", "Rotation", "Passengers", "Riding", "ForgeData", "ForgeCaps",
                "TraderCurrency", "TraderSold", "TraderPages", "PageTitles", "FullPages").contains(key);
    }

    /**
     * 读档。两种情况：
     * <ul>
     *   <li>已有引用且没有内联 → 从世界目录还原（正常路径）；</li>
     *   <li>旧档内联数据 → 立刻迁出到世界目录并贴回引用，但**保留内联**直到下一次存档。
     *       这样迁移不依赖文件是否写得成功，读档永远不丢数据。</li>
     * </ul>
     */
    public static synchronized void load(EntityNPCInterface npc, NBTTagCompound tag) {
        if (npc.world == null || npc.world.isRemote) return;
        for (Group group : Group.BUILTINS) {
            if (group != Group.MODEL || !(npc instanceof EntityCustomNpc)) load(npc, tag, group);
        }
    }

    /** EntityCustomNpc reads its model before its parent reads the other components. */
    public static synchronized void loadModel(EntityNPCInterface npc, NBTTagCompound tag) {
        if (npc.world != null && !npc.world.isRemote) load(npc, tag, Group.MODEL);
    }

    private static boolean load(EntityNPCInterface npc, NBTTagCompound tag, Group group) {
        states(npc).remove(group);
        NBTTagCompound host = group.host(tag);
        if (host == null) return false;
        String hash = host.getString(group.reference);
        boolean inline = hasInline(host, group);
        if (inline) { migrateLegacy(npc, host, group, hash); return false; }
        if (!hash.matches(HASH)) {
            if (host.hasKey(group.reference)) {
                State state = new State();
                state.failedReference = hash;
                state.data = extract(host, group);
                states(npc).put(group, state);
            }
            return false;
        }
        State state = new State();
        try {
            Path file = path(group, hash);
            if (!Files.isRegularFile(file)) throw new IOException("Missing external NPC data: " + file);
            state.data = READS.get(file);
            if (state.data == null) { state.data = NbtFiles.read(file); READS.put(file, state.data); }
            state.hash = hash;
            state.persisted = CompletableFuture.completedFuture(null);
            WRITES.putIfAbsent(file, state.persisted);
            for (String key : state.data.getKeySet()) if (group.includes(key)) host.setTag(key, state.data.getTag(key).copy());
        } catch (Exception error) {
            state.failedReference = hash;
            state.data = extract(host, group);
            CnpcPlus.LOGGER.error("Cannot restore NPC {} {} data; retaining reference", npc.getUniqueID(), group.folder, error);
        }
        states(npc).put(group, state);
        return state.failedReference == null;
    }

    public static synchronized boolean prepareLoad(Store store, EntityNPCInterface npc, NBTTagCompound tag) {
        if (store == null || npc == null || tag == null || npc.world == null || npc.world.isRemote) return false;
        return load(npc, tag, store.group);
    }

    public static synchronized void saveNpc(Store store, EntityNPCInterface npc, NBTTagCompound tag) {
        if (store == null || npc == null || tag == null || npc.world == null || npc.world.isRemote) return;
        save(npc, tag, store.group);
    }

    /** 旧档迁移：内联数据先落到世界目录，引用写回 NBT；内联等下一次保存再摘。 */
    private static void migrateLegacy(Entity npc, NBTTagCompound host, Group group, String reference) {
        NBTTagCompound original = extract(host, group);
        try {
            if (host.hasKey(group.reference) && !reference.matches(HASH)) throw new IOException("Invalid NPC snapshot reference: " + reference);
            // 旧版本可能只摘了部分键（例如只摘 NpcInv/DropChance，Armor/Weapons 仍内联）。
            // 迁移前先把引用文件里、当前 NBT 缺失的键补回来，否则生成的新快照会丢掉
            // 引用文件中的内容 —— 表现为 NPC 掉落物/装备凭空消失。
            if (reference.matches(HASH)) {
                Path previous = path(group, reference);
                if (!Files.isRegularFile(previous)) throw new IOException("Missing external NPC data: " + previous);
                NBTTagCompound referenced = READS.get(previous);
                if (referenced == null) { referenced = NbtFiles.read(previous); READS.put(previous, referenced); }
                for (String key : referenced.getKeySet()) {
                    if (group.includes(key) && !host.hasKey(key)) host.setTag(key, referenced.getTag(key).copy());
                }
            }
            NBTTagCompound payload = extract(host, group);
            if (!nonempty(payload)) return;
            String hash = hash(payload);
            Path file = path(group, hash);
            if (!Files.isRegularFile(file)) {
                NbtFiles.writeNow(file, payload);
                if (!payload.equals(NbtFiles.read(file))) throw new IOException("migrated snapshot verification failed: " + file);
            }
            State state = new State();
            state.data = payload.copy();
            state.hash = hash;
            state.persisted = CompletableFuture.completedFuture(null);
            states(npc).put(group, state);
            WRITES.putIfAbsent(file, state.persisted);
            host.setString(group.reference, hash);
        } catch (Exception error) {
            if (host.hasKey(group.reference)) {
                State state = new State();
                state.failedReference = reference;
                state.data = original;
                states(npc).put(group, state);
            }
            CnpcPlus.LOGGER.error("Cannot migrate NPC {} {} data; inline NBT retained", npc.getUniqueID(), group.folder, error);
        }
    }

    private static NBTTagCompound extract(NBTTagCompound host, Group group) {
        NBTTagCompound payload = new NBTTagCompound();
        for (String key : host.getKeySet()) {
            if (!group.includes(key)) continue;
            NBTBase value = host.getTag(key);
            if (value != null) payload.setTag(key, value.copy());
        }
        return payload;
    }

    private static boolean nonempty(NBTTagCompound payload) {
        for (String key : payload.getKeySet()) {
            NBTBase value = payload.getTag(key);
            if (value instanceof NBTTagList) {
                if (((NBTTagList) value).tagCount() > 0) return true;
            } else if (value instanceof NBTTagCompound) {
                if (!((NBTTagCompound) value).isEmpty()) return true;
            } else {
                return true; // 标量（LootMode/MinExp/MaxExp/ScriptLanguage/ScriptEnabled）
            }
        }
        return false;
    }

    private static boolean hasInline(NBTTagCompound tag, Group group) {
        for (String key : tag.getKeySet()) if (group.includes(key)) return true;
        return false;
    }

    /**
     * 实体存档（EntityNPCInterface.writeEntityToNBT 的出口）摘除内联数据。
     * 挂在实体自身而不是区块存档：区块存档会走这里，克隆/灵魂石/外部 NBT 读取器
     * 也都会走这里，所以任何视角看 NPC 都只剩几字节引用。
     */
    public static synchronized void saveTree(Entity entity, NBTTagCompound tag) {
        if (entity.world == null || entity.world.isRemote) return;
        if (!(entity instanceof EntityNPCInterface)) return;
        for (Group group : Group.BUILTINS) if (group != Group.MODEL || !(entity instanceof EntityCustomNpc)) save(entity, tag, group);
    }

    public static synchronized void saveModel(EntityNPCInterface npc, NBTTagCompound tag) {
        if (npc.world != null && !npc.world.isRemote) save(npc, tag, Group.MODEL);
    }

    private static void save(Entity npc, NBTTagCompound tag, Group group) {
        try {
            NBTTagCompound host = group.host(tag);
            if (host == null) return;
            State state = states(npc).get(group);
            if (state != null && state.failedReference != null) {
                // Native defaults cannot replace an unreadable original snapshot.
                strip(host, group);
                host.merge(state.data.copy());
                host.setString(group.reference, state.failedReference);
                return;
            }
            // 没有内联 = 已经被摘除（自己或别的挂钩先跑过）。只补引用，绝不用空数据覆盖文件，
            // 否则重复挂钩会把内容文件洗成空文件。
            if (!hasInline(host, group)) {
                if (state != null && state.hash != null) host.setString(group.reference, state.hash);
                return;
            }
            NBTTagCompound payload = extract(host, group);
            boolean nonempty = nonempty(payload);
            if (state == null && !nonempty) return;
            if (state == null || state.data == null || !state.data.equals(payload)) {
                String hash = hash(payload);
                if (state == null || !hash.equals(state.hash)) {
                    Path file = path(group, hash);
                    // 同步写 + 读回校验：同一趟存档里就能确认文件可用，随即摘除内联。
                    NbtFiles.writeNow(file, payload);
                    NBTTagCompound readBack = NbtFiles.read(file);
                    if (!payload.equals(readBack)) throw new IOException("External NPC snapshot verification failed: " + file);
                    READS.put(file, readBack);
                    WRITES.putIfAbsent(file, CompletableFuture.completedFuture(null));
                }
                if (state == null) state = new State();
                state.data = payload.copy();
                state.hash = hash;
                state.failedReference = null;
                state.persisted = CompletableFuture.completedFuture(null);
                states(npc).put(group, state);
            }
            host.setString(group.reference, state.hash);
            strip(host, group);
        } catch (Exception error) {
            CnpcPlus.LOGGER.error("Cannot externalize NPC {} {}; inline NBT retained", npc.getUniqueID(), group.folder, error);
        }
    }

    private static void strip(NBTTagCompound host, Group group) {
        for (String key : new java.util.ArrayList<>(host.getKeySet())) if (group.includes(key)) host.removeTag(key);
    }

    /** Detached snapshot before CNPC cleanTags removes UUID; immutable blobs never become clone identity. */
    public static synchronized boolean makePortable(NBTTagCompound tag) {
        return makePortable(null, tag);
    }

    public static synchronized boolean makePortable(Store store, NBTTagCompound tag) {
        if (tag == null) return false;
        boolean complete = true;
        for (Group group : store == null ? Group.ALL : Collections.singletonList(store.group)) {
            NBTTagCompound host = group.host(tag);
            if (host == null || !host.hasKey(group.reference)) continue;
            String reference = host.getString(group.reference);
            try {
                if (!reference.matches(HASH)) throw new IOException("Invalid NPC snapshot reference: " + reference);
                Path file = path(group, reference);
                if (!Files.isRegularFile(file)) throw new IOException("Missing external NPC data: " + file);
                NBTTagCompound data = NbtFiles.read(file);
                for (String key : data.getKeySet()) {
                    if (group.includes(key) && !host.hasKey(key)) host.setTag(key, data.getTag(key).copy());
                }
                host.removeTag(group.reference);
            } catch (IOException | IllegalStateException error) {
                complete = false;
                CnpcPlus.LOGGER.error("Cannot export NPC {} snapshot; retaining inline NBT/reference {}", group.folder, reference, error);
            }
        }
        if (store == null) {
            NBTTagList passengers = tag.getTagList("Passengers", 10);
            for (int i = 0; i < passengers.tagCount(); i++) complete &= makePortable(passengers.getCompoundTagAt(i));
        }
        return complete;
    }

    private static String hash(NBTTagCompound tag) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        CompressedStreamTools.write(tag, new DataOutputStream(bytes));
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray());
        StringBuilder result = new StringBuilder(64);
        for (byte value : digest) result.append(Character.forDigit((value >>> 4) & 15, 16)).append(Character.forDigit(value & 15, 16));
        return result.toString();
    }

    public static synchronized void clear() { NbtFiles.flush(); STATES.clear(); WRITES.clear(); READS.clear(); }
}
