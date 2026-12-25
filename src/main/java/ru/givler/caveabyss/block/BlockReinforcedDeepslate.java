package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

public final class BlockReinforcedDeepslate extends BlockBase {
    @SideOnly(Side.CLIENT) private IIcon top;
    @SideOnly(Side.CLIENT) private IIcon bottom;

    public BlockReinforcedDeepslate() {
        super(Material.rock, "reinforced_deepslate", "reinforced_deepslate_side");
        setHardness(55F);
        // 1.7.10 multiplies setResistance by 3 and divides by 5 for explosions.
        setResistance(2000F);
        setStepSound(soundTypeStone);
    }

    @Override public int getMobilityFlag() { return 2; }
    @Override public int quantityDropped(Random random) { return 0; }
    @Override protected boolean canSilkHarvest() { return false; }
    @Override public boolean canHarvestBlock(EntityPlayer player, int meta) { return true; }

    @Override public boolean canEntityDestroy(IBlockAccess world, int x, int y, int z, Entity entity) {
        return !(entity instanceof EntityWither || entity instanceof EntityDragon)
                && super.canEntityDestroy(world, x, y, z, entity);
    }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister atlas) {
        super.registerBlockIcons(atlas);
        top = atlas.registerIcon("caveabyss:reinforced_deepslate_top");
        bottom = atlas.registerIcon("caveabyss:reinforced_deepslate_bottom");
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return side == 0 ? bottom : side == 1 ? top : blockIcon;
    }
}
