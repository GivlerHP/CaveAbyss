package ru.givler.caveabyss.handler;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.util.DamageSource;
import ru.givler.caveabyss.block.CaveBlocks;

public final class MagmaSmoke {
    static class Sea extends WorldServer {
        Sea() { super(null,null,"sea",0,null,null); }
        int bed, obstruction, flow;
        public Block getBlock(int x,int y,int z) {
            if (y==bed && x==0 && z==0) return CaveBlocks.magma;
            if (y==obstruction) return Blocks.stone;
            return y<=62 ? Blocks.water : Blocks.air;
        }
        public int getBlockMetadata(int x,int y,int z) { return y==flow?1:0; }
        public boolean blockExists(int x,int y,int z) { return true; }
    }
    static class Mob extends net.minecraft.entity.monster.EntityZombie {
        int hits;
        Mob(Sea world) { super(world); }
        public boolean attackEntityFrom(DamageSource source,float damage) {
            if(!source.isFireDamage() || damage!=1F) throw new AssertionError("Magma damage");
            hits++;
            return true;
        }
    }

    public static void check(sun.misc.Unsafe unsafe) throws Exception {
        CaveBlocks.seagrass=Blocks.tallgrass;
        CaveBlocks.tallSeagrass=Blocks.double_plant;
        CaveBlocks.kelp=Blocks.vine;
        Sea sea=(Sea)unsafe.allocateInstance(Sea.class);
        java.lang.reflect.Field provider=net.minecraft.world.World.class.getDeclaredField("provider");
        provider.setAccessible(true);
        provider.set(sea,new net.minecraft.world.WorldProviderSurface());
        Mob mob=new Mob(sea);
        for(int y:new int[]{-64,-46,-2,0,42}) {
            sea.bed=y;
            sea.flow=sea.obstruction=-100;
            for(int h=1;h<=12;h++)
                if(MagmaBubbleColumns.isInColumn(sea,0,y+h,0)!=(h<=6)) throw new AssertionError("Height "+h);
            if(MagmaBubbleColumns.isInColumn(sea,1,y+1,0)) throw new AssertionError("Adjacent column");
            sea.flow=y+2;
            if(MagmaBubbleColumns.isInColumn(sea,0,y+3,0)) throw new AssertionError("Flowing water");
            sea.flow=-100;
            sea.obstruction=y+3;
            if(MagmaBubbleColumns.isInColumn(sea,0,y+4,0)) throw new AssertionError("Stone");
            mob.setPosition(.5,y+1,.5);
            mob.hits=0;
            mob.motionY=0;
            MagmaBubbleColumns.apply(sea,mob);
            if(mob.hits!=1 || mob.motionY>=0) throw new AssertionError("Stationary contact");
            mob.setPosition(.5,y+1.1,.5);
            mob.motionY=.3;
            MagmaBubbleColumns.apply(sea,mob);
            if(mob.hits!=1 || mob.motionY<=0) throw new AssertionError("Ascending swimmer");
            mob.setPosition(.5,y+7,.5);
            mob.motionY=0;
            sea.obstruction=-100;
            MagmaBubbleColumns.apply(sea,mob);
            if(mob.motionY!=0) throw new AssertionError("Distant swimmer");
        }
        System.out.println("Magma range, contact, obstruction and ascent OK");
    }
}
