package ru.givler.caveabyss.world;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import ru.givler.caveabyss.item.ItemTreasureMap;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.storage.MapData;
import net.minecraftforge.common.BiomeDictionary;

/** Pending buried treasure and confirmed marine landmarks have independent lifetimes. */
public final class TreasureMaps extends WorldSavedData {
    private static final String KEY="CaveAbyssBuried";
    private final Set<Long> pending=new LinkedHashSet<Long>();

    private final Set<Long> landmarks=new LinkedHashSet<Long>();

    static void recordLandmark(World world,int x,int z) {
        TreasureMaps maps=data(world);
        if(maps.landmarks.add(key(x,z))) maps.markDirty();
    }

    /** Optional dolphin guide API. Only confirmed marine structures, no chunk loads. */
    public static int[] nearestOceanStructure(World world,int x,int z) {
        // Older chunks predate the landmark index. Match loaded underwater chests
        // to the old ship and ruin placement grid without requesting nearby chunks.
        for(Object tile:world.loadedTileEntityList) {
            if(!(tile instanceof TileEntityChest)) continue;
            TileEntityChest chest=(TileEntityChest)tile;
            int x0=chest.xCoord,z0=chest.zCoord,y=chest.yCoord;
            if(chest.isInvalid() || y<1 || y>62 || Math.abs(x-x0)>800 || Math.abs(z-z0)>800
                    || !world.blockExists(x0,y,z0) || !OceanCaves.isOceanBiome(world.getBiomeGenForCoords(x0,z0))
                    || world.getBlock(x0,y+2,z0).getMaterial()!=net.minecraft.block.material.Material.water) continue;
            for(int cx=(x0>>4)-1;cx<=x0>>4;cx++) for(int cz=(z0>>4)-1;cz<=z0>>4;cz++) {
                if(OceanGeneration.candidate(world.getSeed(),cx,cz,24,4,165745295)
                        || OceanGeneration.candidate(world.getSeed(),cx,cz,20,8,14357621))
                    recordLandmark(world,cx*16+16,cz*16+16);
            }
        }
        return data(world).nearest(x,z);
    }

    int[] nearest(int x,int z) {
        int[] result=null;
        double best=800D*800D;
        for(long point:landmarks) {
            int px=(int)(point>>32),pz=(int)point;
            double dx=px-x,dz=pz-z,d=dx*dx+dz*dz;
            if(d<best) { best=d; result=new int[]{px,pz}; }
        }
        return result;
    }

    public TreasureMaps(String name) { super(name); }

    private static TreasureMaps data(World w) {
        TreasureMaps result=(TreasureMaps)w.perWorldStorage.loadData(TreasureMaps.class,KEY);
        if (result==null) {
            result=new TreasureMaps(KEY);
            w.perWorldStorage.setData(KEY,result);
        }
        return result;
    }

    private static long key(int x,int z) { return ((long)x<<32)|(z&0xffffffffL); }
    public void readFromNBT(NBTTagCompound n) {
        landmarks.clear();
        int[] points=n.getIntArray("MarineLandmarks");
        for(int i=1;i<points.length;i+=2) landmarks.add(key(points[i-1],points[i]));
        pending.clear();
        int[] coords=n.getIntArray("Targets");
        for (int i=1;i<coords.length;i+=2) pending.add(key(coords[i-1],coords[i]));
    }
    public void writeToNBT(NBTTagCompound n) {
        int[] coords=new int[pending.size()*2];
        int i=0;
        for (long p:pending) { coords[i++]=(int)(p>>32); coords[i++]=(int)p; }
        n.setIntArray("Targets",coords);
        int[] points=new int[landmarks.size()*2];
        i=0;
        for(long p:landmarks) { points[i++]=(int)(p>>32); points[i++]=(int)p; }
        n.setIntArray("MarineLandmarks",points);
    }

    static ItemStack create(World w,int originX,int originZ,Random r) {
        int x=originX,z=originZ;
        TreasureMaps store=data(w);
        int score=-1;
        for (int i=0;i<160;i++) {
            int px=((originX>>4)+r.nextInt(57)-28)*16+9;
            int pz=((originZ>>4)+r.nextInt(57)-28)*16+9;
            if (Math.abs(px-originX)+Math.abs(pz-originZ)<120 || store.pending.contains(key(px,pz))) continue;
            BiomeGenBase b=w.getWorldChunkManager().getBiomeGenAt(px,pz);
            int rank=BiomeDictionary.isBiomeOfType(b,BiomeDictionary.Type.BEACH)?2:OceanCaves.isOceanBiome(b)?1:0;
            if (rank>score) { score=rank; x=px; z=pz; }
            if (score==2) break;
        }
        store.pending.add(key(x,z));
        store.markDirty();
        return chart(w,x,z,false);
    }

    /** A chart of an existing destination. No search, landmark or pending chest is created. */
    public static ItemStack forTarget(World w,int x,int z) {
        if (w==null || w.isRemote || w.provider.dimensionId!=(byte)w.provider.dimensionId) return null;
        return chart(w,x,z,true);
    }

    private static ItemStack chart(World w,int x,int z,boolean keepMarkerInside) {
        int id=w.getUniqueDataId("map");
        ItemStack stack=new ItemStack(ItemTreasureMap.INSTANCE,1,id);
        MapData map=new MapData("map_"+id);
        map.dimension=(byte)w.provider.dimensionId;
        map.scale=1;
        map.xCenter=gridCenter(x);
        map.zCenter=gridCenter(z);
        // Arbitrary destinations can touch a grid seam. Keep the full 8px marker on the paper.
        if (keepMarkerInside && Math.abs(x-map.xCenter)>119) map.xCenter=x & ~1;
        if (keepMarkerInside && Math.abs(z-map.zCenter)>119) map.zCenter=z & ~1;
        preview(map,sample(w,map),-1);
        w.setItemData(map.mapName,map);
        stack.setTagCompound(new NBTTagCompound());
        setTarget(stack,map,x,z);
        map.markDirty();
        return stack;
    }

    static int gridCenter(int block) {
        return Math.floorDiv(block+64,256)*256+64;
    }

    static void setTarget(ItemStack stack,MapData map,int x,int z) {
        NBTTagCompound tag=stack.getTagCompound();
        tag.setByte("TreasureX",ItemTreasureMap.coordinate((x-map.xCenter)/2D));
        tag.setByte("TreasureZ",ItemTreasureMap.coordinate((z-map.zCenter)/2D));
    }

    // Query the biome provider only. Terrain reads here could generate distant chunks.
    private static byte[] sample(World world,MapData map) {
        BiomeGenBase[] area=world.getWorldChunkManager().getBiomeGenAt(null,
                map.xCenter-128,map.zCenter-128,256,256,false);
        byte[] water=new byte[128*128];
        for (int z=0;z<128;z++) for (int x=0;x<128;x++) {
            BiomeGenBase biome=area[2*x+512*z];
            if (OceanCaves.isOceanBiome(biome)) water[x+128*z]=2;
            else if (biome!=null && (BiomeDictionary.isBiomeOfType(biome,BiomeDictionary.Type.OCEAN)
                    || BiomeDictionary.isBiomeOfType(biome,BiomeDictionary.Type.RIVER)
                    || BiomeDictionary.isBiomeOfType(biome,BiomeDictionary.Type.SWAMP))) water[x+128*z]=1;
        }
        return water;
    }

    static void preview(MapData map,byte[] water,int oldCenter) {
        for (int x=1;x<127;x++) {
            int first=128,last=-1;
            for (int z=1;z<127;z++) {
                int i=x+128*z;
                if (oldCenter>=0 && map.colors[i]!=legacyPixel(water,x,z,oldCenter)) continue;
                byte value=outline(water,x,z);
                if (map.colors[i]==value) continue;
                map.colors[i]=value;
                first=Math.min(first,z);
                last=z;
            }
            if (oldCenter>=0 && last>=first) map.setColumnDirty(x,first,last);
        }
    }

    // Palette of the legacy baked X. Only replace pixels matching the original preview.
    private static final String LEGACY_MASK="BB...BBBBRB.BrRB.BRBdRB...BdRB...BdRdB..BdrBBrB.BrB..BrBBB....BB";

    private static byte legacyPixel(byte[] water,int x,int z,int center) {
        int dx=x-center%128+4,dz=z-center/128+4;
        if (dx>=0 && dx<8 && dz>=0 && dz<8) {
            switch (LEGACY_MASK.charAt(dx+8*dz)) {
                case 'B': return (byte)(MapColor.blackColor.colorIndex*4+2);
                case 'R': return (byte)(MapColor.redColor.colorIndex*4+1);
                case 'r': return (byte)(MapColor.redColor.colorIndex*4);
                case 'd': return (byte)(MapColor.redColor.colorIndex*4+3);
            }
        }
        int sea=0;
        for (int v=-1;v<=1;v++) for (int u=-1;u<=1;u++)
            if (water[x+u+128*(z+v)]==2) sea++;
        if (sea==0) return 0;
        return (byte)(sea==9 ? MapColor.waterColor.colorIndex*4+(z%3==0?1:0)
                : MapColor.brownColor.colorIndex*4+1);
    }

    static byte outline(byte[] water,int x,int z) {
        int neighbors=0;
        for (int dz=-1;dz<=1;dz++) for (int dx=-1;dx<=1;dx++)
            if ((dx!=0 || dz!=0) && water[x+dx+128*(z+dz)]!=0) neighbors++;
        if (water[x+128*z]==0)
            return neighbors==0 ? 0 : (byte)(MapColor.brownColor.colorIndex*4+(neighbors>3?1:3));
        int shade;
        if (neighbors==8) {
            if ((z&1)!=0) return 0;
            int wave=((x+(int)(net.minecraft.util.MathHelper.sin(z)*7))/8)%5;
            shade=wave==2 ? 2 : wave==1 || wave==3 ? 1 : 0;
        } else shade=neighbors>5 ? 1 : neighbors>1 ? 0 : 3;
        return (byte)(MapColor.adobeColor.colorIndex*4+shade);
    }

    static ItemStack upgrade(ItemStack old,MapData map,byte[] water) {
        int center=old.getTagCompound().getInteger("CaveCross");
        if (center<0 || center>=16384 || map.scale!=1) return old;
        int u=center%128,v=center/128;
        if (u<4 || v<4 || u>124 || v>124) return old;
        ItemStack stack=new ItemStack(ItemTreasureMap.INSTANCE,old.stackSize,old.getItemDamage());
        stack.setTagCompound((NBTTagCompound)old.getTagCompound().copy());
        stack.getTagCompound().removeTag("CaveCross");
        setTarget(stack,map,map.xCenter+2*(u-64),map.zCenter+2*(v-64));
        preview(map,water,center);
        map.markDirty();
        return stack;
    }

    private static boolean natural(Block b) {
        return b==Blocks.stone || b==Blocks.sand || b==Blocks.sandstone || b==Blocks.gravel
                || b==Blocks.dirt || b==Blocks.grass || b==Blocks.clay;
    }

    private static boolean bury(World w,int x,int z) {
        for (int y=Math.min(100,w.getHeightValue(x,z)-2);y>3;y--) {
            if (!natural(w.getBlock(x,y,z)) || !natural(w.getBlock(x,y+1,z)) ||
                    !natural(w.getBlock(x,y-1,z)) || w.getTileEntity(x,y,z)!=null) continue;
            if (!w.setBlock(x,y,z,Blocks.chest,2,2)) return false;
            if (!(w.getTileEntity(x,y,z) instanceof TileEntityChest)) return false;
            OceanLoot.fill((TileEntityChest)w.getTileEntity(x,y,z),"buried",new Random(w.getSeed()^key(x,z)));
            return true;
        }
        return false;
    }

    public static final class Events {
        @SubscribeEvent public void player(TickEvent.PlayerTickEvent event) {
            if (event.phase!=TickEvent.Phase.END || event.player.worldObj.isRemote) return;
            ItemStack held=event.player.getHeldItem();
            if (held!=null && held.getItem()==Items.filled_map && held.hasTagCompound() && held.getTagCompound().hasKey("CaveCross")) {
                MapData map=Items.filled_map.getMapData(held,event.player.worldObj);
                if (map!=null && map.dimension==event.player.dimension && map.scale==1) {
                    ItemStack replacement=upgrade(held,map,sample(event.player.worldObj,map));
                    event.player.inventory.setInventorySlotContents(event.player.inventory.currentItem,replacement);
                }
            }
        }

        @SubscribeEvent public void tick(TickEvent.WorldTickEvent event) {
            World w=event.world;
            if (event.phase!=TickEvent.Phase.END || w.isRemote || w.provider.dimensionId!=0 || w.getTotalWorldTime()%20!=0) return;
            TreasureMaps store=data(w);
            Iterator<Long> it=store.pending.iterator();
            while (it.hasNext()) {
                long pos=it.next();
                int x=(int)(pos>>32),z=(int)pos;
                if (w.blockExists(x,50,z) && w.getChunkFromBlockCoords(x,z).isTerrainPopulated && bury(w,x,z)) {
                    it.remove();
                    store.markDirty();
                }
            }
        }
    }
}
