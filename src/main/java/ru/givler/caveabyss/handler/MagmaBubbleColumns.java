package ru.givler.caveabyss.handler;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.util.DamageSource;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import ru.givler.caveabyss.block.CaveBlocks;

/** Computes bubble columns from existing water, without replacing or saving water blocks. */
public final class MagmaBubbleColumns {
    public static final int HEIGHT = 6;

    public static boolean isColumnWater(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.water || block == Blocks.flowing_water)
            return world.getBlockMetadata(x, y, z) == 0;
        return block == CaveBlocks.seagrass || block == CaveBlocks.tallSeagrass || block == CaveBlocks.kelp;
    }

    public static boolean isInColumn(World world, int x, int y, int z) {
        int minY = world.provider.dimensionId == 0 ? -64 : 0;
        if (y <= minY || !world.blockExists(x, y, z)) return false;
        minY = Math.max(minY, y - HEIGHT);
        for (int current = y; current > minY; current--) {
            if (!isColumnWater(world, x, current, z)) return false;
            if (world.getBlock(x, current - 1, z) == CaveBlocks.magma) return true;
        }
        return false;
    }

    // Check the whole foot contact area, including when the centre is over a
    // neighbouring block. Walking callbacks miss stationary and swimming mobs.
    static boolean touching(World w, AxisAlignedBB box) {
        int y = MathHelper.floor_double(box.minY - .001);
        if (Math.abs(box.minY - (y + 1)) > .001) return false;
        int right = MathHelper.floor_double(box.maxX - .001);
        int back = MathHelper.floor_double(box.maxZ - .001);
        for (int x = MathHelper.floor_double(box.minX + .001); x <= right; x++)
            for (int z = MathHelper.floor_double(box.minZ + .001); z <= back; z++)
                if (w.blockExists(x, y, z) && w.getBlock(x, y, z) == CaveBlocks.magma) return true;
        return false;
    }

    static void apply(World world, Entity entity) {
        if (entity.isDead) return;
        if (entity instanceof EntityPlayer && ((EntityPlayer)entity).capabilities.isFlying) return;
        if (entity instanceof EntityLivingBase && !entity.isSneaking() && !entity.isImmuneToFire()
                && touching(world, entity.boundingBox)) {
            // Vanilla hurt resistance limits sustained contact to one hit per ten ticks.
            entity.attackEntityFrom(DamageSource.inFire, 1F);
        }
        int x = MathHelper.floor_double(entity.posX);
        int y = MathHelper.floor_double(entity.boundingBox.minY + .001);
        int z = MathHelper.floor_double(entity.posZ);
        if (!isInColumn(world, x, y, z)) return;
        // Swimmers can overcome the current. Never reverse an upward impulse.
        if (entity.motionY > -.16D) {
            entity.motionY = Math.max(-.16D, entity.motionY - .025D);
            entity.velocityChanged = true;
        }
        entity.fallDistance = 0;
        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase)entity;
            living.setAir(Math.min(300, living.getAir() + 2));
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        World world = event.world;
        // Damage may spawn drops. Do not process those in the same tick.
        for (int i = world.loadedEntityList.size() - 1; i >= 0; i--)
            apply(world, (Entity)world.loadedEntityList.get(i));
    }
}
