package ru.givler.caveabyss.item;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;

/** Keep the vanilla map id, exploration and packet protocol. Type 7 is the distant dot. */
public final class ItemTreasureMap extends ItemMap {
    public static final ItemTreasureMap INSTANCE = new ItemTreasureMap();

    private ItemTreasureMap() {
        setUnlocalizedName("caveabyss.buried_treasure_map");
        setTextureName("caveabyss:buried_treasure_map");
    }

    public static byte coordinate(double pixels) {
        if (pixels <= -63) return -128;
        if (pixels >= 63) return 127;
        return (byte)(pixels * 2 + .5);
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        super.onUpdate(stack, world, entity, slot, selected);
        if (world.isRemote || !(entity instanceof EntityPlayer)) return;
        MapData map = getMapData(stack, world);
        if (map == null || map.dimension != entity.dimension) return;
        double x = (entity.posX - map.xCenter) / (1 << map.scale);
        double z = (entity.posZ - map.zCenter) / (1 << map.scale);
        if (Math.abs(x) >= 320 || Math.abs(z) >= 320) {
            map.playersVisibleOnMap.put(entity.getCommandSenderName(),
                    map.new MapCoord((byte)7, coordinate(x), coordinate(z), (byte)0));
        }
    }
}
