package ru.givler.caveabyss.world;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.*;
import ru.givler.caveabyss.integration.mbo.OceanContent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;
import ru.givler.caveabyss.block.CaveBlocks;

/** Overworld decoration only. Never alters the biome manager, spawn lists or caller's RNG. */
public final class OceanGeneration implements IWorldGenerator {
    static final long X=341873128712L,Z=132897987541L;
    private static final int[][] SATELLITES={{-11,-11},{0,-11},{11,-11},{11,0},{11,11},{0,11},{-11,11},{-11,0}};
    private final Block blueIce = OceanContent.blueIce();
    private final Block coral = OceanContent.coral();

    public static void register() {
        OceanTemplates.load();
        OceanLoot.register();
        GameRegistry.registerWorldGenerator(new OceanGeneration(),101);
    }

    static boolean candidate(long seed,int x,int z,int spacing,int gap,int salt) {
        int rx=Math.floorDiv(x,spacing),rz=Math.floorDiv(z,spacing);
        Random r=new Random(seed+rx*X+rz*Z+salt);
        return rx*spacing+r.nextInt(spacing-gap)==x && rz*spacing+r.nextInt(spacing-gap)==z;
    }

    public void generate(Random unused,int cx,int cz,World w,IChunkProvider generator,IChunkProvider provider) {
        if (w.provider.dimensionId!=0) return;
        int x=cx*16+16,z=cz*16+16;
        if (!w.checkChunksExist(x-15,40,z-15,x+15,70,z+15)) return;
        BiomeGenBase biome=w.getBiomeGenForCoords(x,z);
        boolean ocean=OceanCaves.isOceanBiome(biome);
        boolean beach=BiomeDictionary.isBiomeOfType(biome,BiomeDictionary.Type.BEACH);
        if (!ocean && !beach) return;
        long seed=w.getSeed();
        Random r=new Random(seed^cx*X^cz*Z^0x1A7395EF);
        int y=floor(w,x,z);
        if (y<1) return;
        boolean frozen=biome==BiomeGenBase.frozenOcean || biome.biomeName.equalsIgnoreCase("FrozenOcean");
        if (frozen && w.getBlock(x,y,z)==Blocks.ice) {
            if (r.nextInt(8)==0) iceberg(w,r,x,y,z);
            do { y--; } while (y>0 && !w.getBlock(x,y,z).getMaterial().isSolid());
        }
        if (candidate(seed,cx,cz,24,4,165745295) && (beach || submerged(w,x,y,z))) {
            String name;
            do {
                name=OceanTemplates.SHIPS.get(r.nextInt(OceanTemplates.SHIPS.size()));
            } while (beach && !name.startsWith("rightsideup") && !name.startsWith("with_mast"));
            int rotation=r.nextInt(4);
            OceanTemplates ship=OceanTemplates.ALL.get(name);
            if (!OpenSea.reachesSea(w,x,z)
                    || !OpenSea.fits((bx,bz) -> w.getBiomeGenForCoords(bx,bz),x,z,ship.width,ship.depth,rotation,beach)) return;
            int base=y, samples=1;
            for (int offset=-ship.depth/2+2;offset<ship.depth/2;offset+=4) {
                int level=floor(w,x+(rotation%2==0?0:offset),z+(rotation%2==0?offset:0));
                if (level>0) { base+=level; samples++; }
            }
            int keel = base/samples-(beach?2+r.nextInt(3):0);
            ship.place(w,r,x,keel,z,rotation,1,true,false);
            ship.populate(w,r,x,keel,z,rotation,beach);
            return;
        }
        if (!ocean || !submerged(w,x,y,z)) return;
        boolean warm=warm(seed,x,z,biome);
        if (candidate(seed,cx,cz,20,8,14357621)) {
            boolean big=r.nextFloat()<.3F;
            ruin(w,r,x,z,big,warm);
            if (big && r.nextFloat()<.9F) {
                List<int[]> offsets=new ArrayList<int[]>(Arrays.asList(SATELLITES));
                Collections.shuffle(offsets,r);
                for (int i=0,n=4+r.nextInt(5);i<n;i++)
                    ruin(w,r,x+offsets.get(i)[0],z+offsets.get(i)[1],false,warm);
            }
            return;
        }
        if (frozen) return;
        if (r.nextInt(36)==0 && (w.getBlock(x,y,z)==Blocks.stone || w.getBlock(x,y,z)==Blocks.gravel))
            w.setBlock(x,y,z,CaveBlocks.magma,0,2);
        double density=warm && coral!=null ? CoralReef.density(seed,x,z) : 0;
        if (density>0 && !MagmaTrenches.barren(w,seed,x,z,20) && OpenSea.reachesSea(w,x,z)
                && OpenSea.fits((bx,bz) -> w.getBiomeGenForCoords(bx,bz),x,z,29,29,0,false))
            CoralReef.grow(w,r,coral,x,z,density);
        // Leave seagrass in the channels between colonies.
        for (int i=0;i<24;i++) {
            int px=x+r.nextInt(16)-8,pz=z+r.nextInt(16)-8;
            if (MagmaTrenches.barren(w,seed,px,pz,5)) continue;
            int py=floor(w,px,pz)+1;
            if (py<2 || w.getBlock(px,py-1,pz)==coral || !water(w,px,py,pz) || !water(w,px,py+1,pz)) continue;
            if (!warm && r.nextInt(6)==0 && CaveBlocks.kelp.canPlaceBlockAt(w,px,py,pz)) {
                int h=1+r.nextInt(9);
                for (int j=0;j<h && water(w,px,py+j,pz);j++) {
                    boolean last=j==h-1 || !water(w,px,py+j+1,pz);
                    w.setBlock(px,py+j,pz,CaveBlocks.kelp,last?8+r.nextInt(2):10,2);
                    if (last) break;
                }
            } else if (CaveBlocks.seagrass.canPlaceBlockAt(w,px,py,pz)) {
                if (r.nextInt(5)==0 && CaveBlocks.tallSeagrass.canPlaceBlockAt(w,px,py,pz)) {
                    w.setBlock(px,py,pz,CaveBlocks.tallSeagrass,8,2);
                    w.setBlock(px,py+1,pz,CaveBlocks.tallSeagrass,9,2);
                } else w.setBlock(px,py,pz,CaveBlocks.seagrass,8+r.nextInt(3),2);
            }
        }
        Random beds = new Random(seed ^ cx*X ^ cz*Z ^ 0x6F7973746572L);
        if (OceanContent.oyster()!=null && beds.nextInt(9)==0 && OpenSea.reachesSea(w,x,z))
            oysters(w,OceanContent.oyster(),beds,seed,x+beds.nextInt(9)-4,z+beds.nextInt(9)-4);
    }

    static void oysters(World w,Block oyster,Random r,long seed,int x,int z) {
        int count=3+r.nextInt(6);
        for (int i=0, tries=count*3; i<tries && count>0; i++) {
            int px=x+r.nextInt(7)-3,pz=z+r.nextInt(7)-3;
            BiomeGenBase biome=w.getBiomeGenForCoords(px,pz);
            if (!OceanCaves.isOceanBiome(biome) || snowyOcean(biome)) continue;
            int py=floor(w,px,pz)+1;
            if (py<43 || py>61 || !water(w,px,py+1,pz) || !water(w,px,62,pz)) continue;
            Block bed=w.getBlock(px,py-1,pz);
            if (bed!=Blocks.sand && bed!=Blocks.gravel && bed!=Blocks.stone && bed!=Blocks.clay) continue;
            if (oyster.canPlaceBlockAt(w,px,py,pz) && !MagmaTrenches.barren(w,seed,px,pz,5)
                    && w.setBlock(px,py,pz,oyster,r.nextInt(4),2)) {
                OceanContent.waterlog(w,px,py,pz);
                count--;
            }
        }
    }

    private void iceberg(World w,Random r,int x,int y,int z) {
        int h=5+r.nextInt(10),radius=4+r.nextInt(4);
        for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
            double edge=1-(dx*dx+dz*dz*1.35)/(radius*radius);
            if (edge<=0) continue;
            int top=(int)(edge*h)+r.nextInt(3);
            for (int dy=-(int)(edge*9);dy<=top;dy++) {
                int px=x+dx,py=y+dy,pz=z+dz;
                Block prev=w.getBlock(px,py,pz);
                if (prev!=Blocks.air && prev!=Blocks.ice && prev!=Blocks.water && prev!=Blocks.snow_layer) continue;
                Block ice=dy==top?Blocks.snow:Blocks.packed_ice;
                if (dy<0 && blueIce!=null && blueIce!=Blocks.air && r.nextInt(5)==0) ice=blueIce;
                w.setBlock(px,py,pz,ice,0,2);
            }
        }
    }

    private static boolean snowyOcean(BiomeGenBase biome) {
        // Serene Seasons turns getEnableSnow() into a client precipitation check (including rain).
        // World generation must use the biome's permanent snow flag on both sides.
        return biome.func_150559_j();
    }

    static boolean warm(long seed,int x,int z,BiomeGenBase biome) {
        if (biome.biomeName.equalsIgnoreCase("Coral Reef")) return true;
        if (snowyOcean(biome) || biome.biomeName.equalsIgnoreCase("Kelp Forest")) return false;
        double phase=(seed&65535)*.001;
        return Math.sin(x/178.0+phase)+Math.cos(z/153.0-phase)+Math.sin((x+z)/93.0)>.45;
    }

    static int floor(World w,int x,int z) {
        for (int y=Math.min(90,w.getHeightValue(x,z));y>0;y--) {
            Block b=w.getBlock(x,y,z);
            if (b.getMaterial().isSolid() && !b.isLeaves(w,x,y,z)) return y;
        }
        return -1;
    }

    private static boolean water(World w,int x,int y,int z) {
        return w.getBlock(x,y,z)==Blocks.water || w.getBlock(x,y,z)==Blocks.flowing_water;
    }

    private static boolean submerged(World w,int x,int y,int z) {
        return y>3 && w.getBlock(x,y+3,z).getMaterial()==Material.water;
    }

    private static void ruin(World w,Random r,int x,int z,boolean big,boolean warm) {
        int y=floor(w,x,z);
        if (!submerged(w,x,y,z)) return;
        int id=big?(warm?4+r.nextInt(4):new int[]{1,2,3,8}[r.nextInt(4)]):1+r.nextInt(8);
        int rotation=r.nextInt(4);
        String prefix=big?"big_":"";
        OceanTemplates primary = OceanTemplates.ALL.get(prefix+(warm?"warm_":"brick_")+id);
        primary.place(w,r,x,y-1,z,rotation,big?.9F:.8F,true,warm);
        if (!warm) {
            OceanTemplates.ALL.get(prefix+"cracked_"+id).place(w,r,x,y-1,z,rotation,.7F,false,false);
            OceanTemplates.ALL.get(prefix+"mossy_"+id).place(w,r,x,y-1,z,rotation,.5F,false,false);
        }
        primary.populate(w,r,x,y-1,z,rotation);
    }
}
