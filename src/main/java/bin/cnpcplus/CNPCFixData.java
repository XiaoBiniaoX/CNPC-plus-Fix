package bin.cnpcplus;


import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.datafix.IFixableData;

public class CNPCFixData implements IFixableData {
    @Override
    public int getFixVersion() {
        return 1;
    }

    @Override
    public NBTTagCompound fixTagCompound(NBTTagCompound nbtTagCompound) {
        String id = nbtTagCompound.getString("id");
        if (id.equals("customnpcs.CustomNpc")) {
            nbtTagCompound.setString("id","customnpcs:customnpc");
        }

        return nbtTagCompound;
    }
}
