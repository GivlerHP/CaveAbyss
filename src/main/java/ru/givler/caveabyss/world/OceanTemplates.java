package ru.givler.caveabyss.world;

import cpw.mods.fml.common.registry.GameRegistry;
import java.io.*;
import java.util.*;
import ru.givler.caveabyss.integration.mbo.OceanContent;
import java.util.zip.GZIPInputStream;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import ru.givler.caveabyss.block.CaveBlocks;

/** Converted NBT. Palette indices, local coordinates and data markers remain independent. */
final class OceanTemplates {
    static final Map<String,OceanTemplates> ALL=new HashMap<String,OceanTemplates>();
    static final List<String> SHIPS=new ArrayList<String>();
    final int width,height,depth;
    final State[][] palettes;
    final List<Cell> blocks=new ArrayList<Cell>(), markers=new ArrayList<Cell>();

    static void load() {
        SHIPS.clear();
        ALL.clear();
        try (BufferedReader in=new BufferedReader(new InputStreamReader(new GZIPInputStream(
                OceanTemplates.class.getResourceAsStream("/assets/caveabyss/ocean.gz")),"UTF-8"))) {
            String line;
            while ((line=in.readLine())!=null) {
                String[] header=line.split(" ");
                OceanTemplates t=new OceanTemplates(header,in);
                ALL.put(header[0],t);
                if (t.palettes.length>1) SHIPS.add(header[0]);
            }
            if (ALL.size()!=68 || SHIPS.size()!=20) throw new IOException("Incomplete ocean templates");
        } catch (IOException e) { throw new IllegalStateException("Cannot load ocean structures",e); }
    }

    private OceanTemplates(String[] h,BufferedReader in) throws IOException {
        width=Integer.parseInt(h[1]);
        height=Integer.parseInt(h[2]);
        depth=Integer.parseInt(h[3]);
        palettes=new State[Integer.parseInt(h[4])][Integer.parseInt(h[5])];
        for (State[] palette:palettes)
            for (int j=0;j<palette.length;j++) palette[j]=new State(in.readLine().split(" "));
        for (int i=Integer.parseInt(h[6]);i>0;i--) {
            Cell cell=new Cell(in.readLine().split(" "));
            (cell.marker.equals("-")?blocks:markers).add(cell);
        }
    }

    static final class State {
        final Block block;
        final int[] meta=new int[4];
        State(String[] s) {
            for (int i=0;i<4;i++) meta[i]=Integer.parseInt(s[i+1]);
            String name=s[0];
            if (name.equals("prismarine")) block=OceanContent.prismarine();
            else if (name.equals("sea_lantern")) block=OceanContent.seaLantern();
            else if (name.equals("magma_block")) block=CaveBlocks.magma;
            else if (name.equals("structure_block") || name.equals("air")) block=null;
            else {
                block=GameRegistry.findBlock("minecraft",name);
                if (block==null || block==Blocks.air) throw new IllegalArgumentException("Unknown ocean block "+name);
            }
        }
    }

    int drownedMarkers() {
        int count = 0;
        for (Cell cell : markers) if (cell.marker.equals("drowned")) count++;
        return count;
    }

    private final class Cell {
        final int x,y,z,index;
        final String marker;
        Cell(String[] s) {
            x=Integer.parseInt(s[0])-width/2;
            y=Integer.parseInt(s[1]);
            z=Integer.parseInt(s[2])-depth/2;
            index=Integer.parseInt(s[3]);
            marker=s[4];
        }
        int dx(int r) { return r==0?x:r==1?-z:r==2?-x:z; }
        int dz(int r) { return r==0?z:r==1?x:r==2?-z:-x; }
    }

    void place(World w,Random rng,int cx,int cy,int cz,int r,float integrity,boolean main,boolean warm) {
        State[] palette=palettes[rng.nextInt(palettes.length)];
        boolean ship=palettes.length>1;
        Block suspicious=ship?null:OceanContent.suspicious(warm);
        int finds=0;
        List<Cell> candidates=new ArrayList<Cell>();
        for (Cell cell:blocks) {
            State state=palette[cell.index];
            Block b=state.block;
            if (b==null || (!ship && rng.nextFloat()>integrity)) continue;
            int x=cx+cell.dx(r),y=cy+cell.y,z=cz+cell.dz(r);
            if (w.getTileEntity(x,y,z)!=null || w.getBlock(x,y,z)==Blocks.bedrock) continue;
            boolean wet= !b.isOpaqueCube()
                    && w.getBlock(x,y,z).getMaterial()==net.minecraft.block.material.Material.water;
            if (!w.setBlock(x,y,z,b,state.meta[r],2)) continue;
            if (wet) OceanContent.waterlog(w,x,y,z);
            if (main && suspicious!=null && b==(warm?Blocks.sand:Blocks.gravel)) candidates.add(cell);
        }
        if (!main) return;
        Collections.shuffle(candidates,rng);
        for (Cell cell:candidates) {
            int x=cx+cell.dx(r),y=cy+cell.y,z=cz+cell.dz(r);
            if (w.getBlock(x,y-1,z).getMaterial().isSolid() && w.getTileEntity(x,y,z)==null) {
                w.setBlock(x,y,z,suspicious,0,2);
                if (++finds==5) break;
            }
        }
    }

    void populate(World w, Random rng, int cx, int cy, int cz, int r) {
        populate(w,rng,cx,cy,cz,r,false);
    }

    void populate(World w, Random rng, int cx, int cy, int cz, int r, boolean beach) {
        boolean ship = palettes.length > 1;
        for (Cell cell:markers) {
            int x=cx+cell.dx(r),y=cy+cell.y,z=cz+cell.dz(r);
            if (cell.marker.equals("drowned")) {
                OceanContent.spawnDrowned(w,x,y,z,rng);
            } else {
                if (ship) y--;
                else if (w.getTileEntity(x,y,z)==null) w.setBlock(x,y,z,Blocks.chest,2,2);
                if (w.getTileEntity(x,y,z) instanceof TileEntityChest) {
                    TileEntityChest chest=(TileEntityChest)w.getTileEntity(x,y,z);
                    if (chest.getBlockType()==Blocks.chest) {
                        OceanLoot.fill(chest,cell.marker,new Random(rng.nextLong()),!ship && width==16,beach);
                        if (w.perWorldStorage!=null) TreasureMaps.recordLandmark(w,cx,cz);
                    }
                }
            }
        }
    }
}
