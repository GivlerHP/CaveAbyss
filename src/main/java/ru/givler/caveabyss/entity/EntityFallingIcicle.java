package ru.givler.caveabyss.entity;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import ru.givler.caveabyss.block.CaveBlocks;

/**
 * Falling icicle. In 26.4 icicles and pointed dripstone share SpeleothemBlock.spawnFallingStalactite,
 * so this mirrors EntityFallingDripstone: the same impact damage (6 per block fallen, max 40).
 */
public final class EntityFallingIcicle extends EntityFallingBlock implements IEntityAdditionalSpawnData {
    public EntityFallingIcicle(World world) {
        super(world, 0, 0, 0, CaveBlocks.icicle, 0);
    }

    public EntityFallingIcicle(World world, double x, double y, double z) {
        super(world, x, y, z, CaveBlocks.icicle, 0);
        field_145812_b = 1; // The source block was already removed.
    }

    @Override protected void fall(float distance) {
        if (worldObj.isRemote || distance <= 1) return;
        int damage = Math.min(40, (int) Math.ceil(distance - 1) * 6);
        for (Object value : worldObj.getEntitiesWithinAABBExcludingEntity(this, boundingBox))
            ((Entity) value).attackEntityFrom(DamageSource.fallingBlock, damage);
    }

    @Override public void writeSpawnData(ByteBuf data) { data.writeInt(field_145812_b); }
    @Override public void readSpawnData(ByteBuf data) { field_145812_b = data.readInt(); }
}
