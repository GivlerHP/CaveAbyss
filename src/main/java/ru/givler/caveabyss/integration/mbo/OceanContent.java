package ru.givler.caveabyss.integration.mbo;

import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.registry.GameRegistry;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import ru.givler.caveabyss.world.OceanLoot;

/** All optional ocean content is resolved once, after MBO registration. */
public final class OceanContent {
    private static final List<Block> PLANTS = new ArrayList<Block>();
    private static final List<Block> FANS = new ArrayList<Block>();
    private static Block coral, oyster, pickle, blueIce, prismarine, lantern, sand, gravel;
    private static Method waterlogging;

    private OceanContent() {}

    // Query the original render view before SourceWaterView wraps it. Angelica uses
    // a detached chunk snapshot, so looking up the live world here would be wrong.
    public static boolean waterAt(net.minecraft.world.IBlockAccess view,int x,int y,int z) {
        return waterlogging!=null && WaterView.contains(view,x,y,z);
    }

    private static final class WaterView {
        static boolean contains(net.minecraft.world.IBlockAccess view,int x,int y,int z) {
            return ru.givler.mbo.core.WaterloggingRenderHooks.isWaterlogged(view,x,y,z);
        }
    }

    static void postInit() {
        coral = block("CoralBlock");
        oyster = block("oyster");
        pickle = block("sea_pickle");
        blueIce = block("blue_ice");
        prismarine = block("BlockPrismarine");
        lantern = block("BlockSeaLantern");
        sand = block("suspicious_sand");
        gravel = block("suspicious_gravel");
        for (String family : new String[]{"tube","brain","bubble","fire","horn"}) {
            for (String suffix : new String[]{"_coral","_coral_fan"}) {
                Block plant = block(family + suffix);
                if (plant != null) {
                    PLANTS.add(plant);
                    if (suffix.endsWith("_fan")) FANS.add(plant);
                }
            }
        }
        OceanLoot.add(OceanLoot.MARINE, GameRegistry.findItem("mbo", "prismarine_shard"), 2, 5, 10);
        OceanLoot.add(OceanLoot.MARINE, GameRegistry.findItem("mbo", "prismarine_crystals"), 1, 3, 7);
        OceanLoot.add(OceanLoot.MARINE, GameRegistry.findItem("mbo", "turtle_scute"), 1, 2, 3);
        OceanLoot.add(OceanLoot.MARINE, GameRegistry.findItem("mbo", "nautilus_shell"), 1, 1, 2);
        OceanLoot.add(OceanLoot.RUIN_GEAR, GameRegistry.findItem("mbo", "turtle_helmet"), 1, 1, 3);
        OceanLoot.add(OceanLoot.BURIED, GameRegistry.findItem("mbo", "nautilus_shell"), 1, 2, 4);
        try {
            waterlogging = Class.forName("ru.givler.mbo.api.world.Waterlogging")
                    .getMethod("setWaterlogged", World.class, int.class, int.class, int.class, boolean.class);
        } catch (ReflectiveOperationException | LinkageError absent) {
            FMLLog.warning("[CaveAbyss] MBO waterlogging unavailable");
        }
    }

    private static Block block(String name) {
        Block b = GameRegistry.findBlock("mbo", name);
        return b == Blocks.air ? null : b;
    }

    public static Block oyster() { return waterlogging == null ? null : oyster; }
    public static Block coral() { return coral; }
    public static Block blueIce() { return blueIce; }
    public static Block prismarine() { return prismarine; }
    public static Block seaLantern() { return lantern; }
    public static Block suspicious(boolean warm) { return warm ? sand : gravel; }

    public static void decorateReef(World w, Random r, int x, int y, int z) {
        if (w.getBlock(x,y+1,z)==Blocks.water) {
            if (r.nextFloat()<.25F && !PLANTS.isEmpty()) {
                Block plant=PLANTS.get(r.nextInt(PLANTS.size()));
                if (plant.canPlaceBlockAt(w,x,y+1,z)) w.setBlock(x,y+1,z,plant,0,2);
            } else if (pickle!=null && r.nextFloat()<.05F && pickle.canPlaceBlockAt(w,x,y+1,z)) {
                w.setBlock(x,y+1,z,pickle,r.nextInt(4),2);
            }
        }
        if (FANS.isEmpty()) return;
        for (int side=2;side<=5;side++) {
            if (r.nextFloat()>=.20F) continue;
            net.minecraftforge.common.util.ForgeDirection d=net.minecraftforge.common.util.ForgeDirection.getOrientation(side);
            int px=x+d.offsetX,pz=z+d.offsetZ;
            if (w.getBlock(px,y,pz)!=Blocks.water || w.getBlockMetadata(px,y,pz)!=0) continue;
            Block fan=FANS.get(r.nextInt(FANS.size()));
            if (fan.canPlaceBlockOnSide(w,px,y,pz,side)) w.setBlock(px,y,pz,fan,side,2);
        }
    }

    public static void waterlog(World w, int x, int y, int z) {
        if (waterlogging == null) return;
        try {
            waterlogging.invoke(null,w,x,y,z,true);
        } catch (ReflectiveOperationException error) {
            FMLLog.warning("[CaveAbyss] Waterlogging failed: %s",error);
            waterlogging = null;
        }
    }

    /** Ruin markers are one-time structure spawns, separate from the natural hostile quota. */
    public static void spawnDrowned(World w, int x, int y, int z, Random r) {
        if (w.isRemote || w.difficultySetting.getDifficultyId() == 0
                || !EntityList.stringToClassMapping.containsKey("MBODrowned")) return;
        Entity entity = EntityList.createEntityByName("MBODrowned",w);
        if (!(entity instanceof EntityLiving)) return;
        EntityLiving mob = (EntityLiving) entity;
        for (int dy = 0; dy <= 3; dy++) {
            int py = y + dy;
            if (w.getBlock(x,py,z).getMaterial() != Material.water
                    || w.getBlock(x,py+1,z).getMaterial() != Material.water) continue;
            mob.setLocationAndAngles(x+.5,py,z+.5,r.nextInt(360),0);
            if (!w.getCollidingBoundingBoxes(mob,mob.boundingBox).isEmpty()
                    || !w.checkNoEntityCollision(mob.boundingBox)) continue;
            mob.onSpawnWithEgg(null);
            mob.func_110163_bv();
            w.spawnEntityInWorld(mob);
            return;
        }
    }
}
