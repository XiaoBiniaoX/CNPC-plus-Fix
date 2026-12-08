package bin.cnpcplus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.datafix.IFixableData;
import noppes.npcs.NBTTags;
import noppes.npcs.constants.EnumScriptType;

/** Legacy entity ID migration based on PR #16, without changing the NPC's data revision. */
public final class CNPCFixData implements IFixableData {
    @Override
    public int getFixVersion() {
        return 1;
    }

    @Override
    public NBTTagCompound fixTagCompound(NBTTagCompound compound) {
        String id = compound.getString("id");
        if (id.equals("customnpcs.CustomNpc")) {
            compound.setString("id", "customnpcs:customnpc");
        } else if (!id.equals("customnpcs:customnpc")) {
            return compound;
        }

        // A current (even deliberately empty) script list or external reference is authoritative.
        if (compound.hasKey("Scripts") || compound.hasKey("CNPCPlusScriptsRef")) return compound;
        NBTTagList legacy = compound.getTagList("ScriptsContainers", 10);
        if (legacy.isEmpty()) return compound;

        EnumScriptType[] types = EnumScriptType.values();
        StringBuilder code = new StringBuilder();
        Set<String> includes = new LinkedHashSet<>(NBTTags.getStringList(compound.getTagList("ScriptList", 10)));
        for (int i = 0; i < legacy.tagCount(); i++) {
            NBTTagCompound entry = legacy.getCompoundTagAt(i);
            int type = entry.getInteger("Type");
            if (!entry.hasKey("Type", 99) || type < 0 || type >= types.length) return compound;
            code.append("\nfunction ").append(types[type].function).append("(event) {\n")
                    .append(entry.getString("Script")).append("\n}\n");
            includes.addAll(NBTTags.getStringList(entry.getTagList("ScriptList", 10)));
        }

        NBTTagCompound page = new NBTTagCompound();
        page.setString("Script", code.toString());
        page.setTag("ScriptList", NBTTags.nbtStringList(new ArrayList<>(includes)));
        NBTTagList scripts = new NBTTagList();
        scripts.appendTag(page);
        compound.setTag("Scripts", scripts);
        return compound;
    }
}
