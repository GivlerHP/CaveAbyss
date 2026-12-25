package ru.givler.caveabyss.world;

import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import ru.givler.caveabyss.integration.mbo.OceanContent;

/** Warm-water colonies. All placements, including fans, stay in the checked 29x29 footprint. */
final class CoralReef {
    private static final int[] DX={1,0,-1,0}, DZ={0,1,0,-1};
    private final World world;
    private final Block coral;
    private final Random rng;
    private final int cx,cz;
    private final ArrayList<int[]> placed=new ArrayList<>();
    private int colour;

    static double density(long seed,int x,int z) {
        double a=(seed&65535)*.013, b=((seed>>>16)&65535)*.009;
        double field=Math.sin(x/47.0+a)+Math.cos(z/56.0+b)
                +.62*Math.sin((x+z)/29.0+b)+.28*Math.cos((x-z)/13.0+a);
        return Math.max(0,Math.min(1,(field-.32)*.85));
    }

    private CoralReef(World world,Random rng,Block coral,int x,int z) {
        this.world=world;
        this.rng=rng;
        this.coral=coral;
        cx=x;
        cz=z;
    }

    static void grow(World w,Random r,Block coral,int x,int z,double density) {
        CoralReef reef=new CoralReef(w,r,coral,x,z);
        for(int i=0;i<Math.round(24*density);i++) {
            int px=x+r.nextInt(16)-8,pz=z+r.nextInt(16)-8;
            int floor=OceanGeneration.floor(w,px,pz);
            if(floor<2) continue;
            Block bed=w.getBlock(px,floor,pz);
            if(bed!=Blocks.sand && bed!=Blocks.gravel && bed!=Blocks.stone && bed!=Blocks.clay
                    && bed!=Blocks.dirt && bed!=Blocks.sandstone) continue;
            reef.colour=r.nextInt(5);
            int y=floor+1;
            if(!reef.add(px,y,pz)) continue;
            switch(r.nextInt(3)) {
                case 0: reef.tree(px,y,pz); break;
                case 1: reef.claw(px,y,pz); break;
                default: reef.shelf(px,y,pz);
            }
        }
        // Decorate after growing the skeleton so fragile fans never obstruct branches.
        for(int[] p:reef.placed) OceanContent.decorateReef(w,r,p[0],p[1],p[2]);
    }

    private boolean add(int x,int y,int z) {
        if(Math.abs(x-cx)>13 || Math.abs(z-cz)>13 || world.getBlock(x,y,z)!=Blocks.water
                || world.getBlockMetadata(x,y,z)!=0 || world.getBlock(x,y+1,z)!=Blocks.water) return false;
        if(!world.setBlock(x,y,z,coral,colour,2)) return false;
        placed.add(new int[]{x,y,z});
        return true;
    }

    private void tree(int x,int y,int z) {
        for(int i=rng.nextInt(3);i>0;i--) {
            if(!add(x,y+1,z)) return;
            y++;
        }
        int first=rng.nextInt(4);
        for(int i=0,n=2+rng.nextInt(3);i<n;i++) {
            int d=(first+i)&3,px=x+DX[d],pz=z+DZ[d],py=y;
            if(!add(px,py,pz)) continue;
            for(int j=0,h=2+rng.nextInt(4);j<h;j++) {
                if(!add(px,++py,pz)) break;
                if(j>0 && rng.nextInt(3)==0 && add(px+DX[d],py,pz+DZ[d])) {
                    px+=DX[d];
                    pz+=DZ[d];
                }
            }
        }
    }

    private void claw(int x,int y,int z) {
        int first=rng.nextInt(4);
        for(int i=-1;i<=1;i++) {
            int d=(first+i)&3,px=x,pz=z,py=y;
            for(int j=0,n=2+rng.nextInt(3);j<n;j++) {
                int dir=j==0 ? d : first;
                if(!add(px+DX[dir],py,pz+DZ[dir])) break;
                px+=DX[dir];
                pz+=DZ[dir];
                if(j==0 || rng.nextBoolean()) {
                    if(!add(px,py+1,pz)) break;
                    py++;
                }
            }
        }
    }

    private void shelf(int x,int y,int z) {
        int radius=1+rng.nextInt(2);
        if(!add(x,++y,z)) return;
        // Grow from the centre out so a slope or a neighbouring colony cannot leave floating edges.
        for(int ring=1;ring<=2*radius;ring++) {
            for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++) {
                if(Math.abs(dx)+Math.abs(dz)!=ring || ring==2*radius && rng.nextBoolean()) continue;
                int px=x+dx,pz=z+dz;
                if(world.getBlock(px-Integer.signum(dx),y,pz)!=coral
                        && world.getBlock(px,y,pz-Integer.signum(dz))!=coral) continue;
                if(add(px,y,pz) && ring>=radius && rng.nextBoolean()) add(px,y+1,pz);
            }
        }
    }
}
