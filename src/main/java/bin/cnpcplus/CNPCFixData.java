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
            // 修改实体ID
            nbtTagCompound.setString("id","customnpcs:customnpc");

            if (nbtTagCompound.getInteger("ModRev") > 15) {
                //重置数据版本号以激活脚本数据迁移
                nbtTagCompound.setInteger("ModRev",15);
            }
        }

        return nbtTagCompound;
    }
}
