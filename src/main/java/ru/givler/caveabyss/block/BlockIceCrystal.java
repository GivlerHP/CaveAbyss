package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.world.World;

/** Ice crystal (26.4 IceCrystalBlock): a crystal cluster on ice; drops itself, no shards. */
public final class BlockIceCrystal extends BlockAmethystBud {
    public BlockIceCrystal() {
        super("ice_crystal", 3);
        setLightLevel(0);
        setHardness(0.5F);
    }

    @Override protected boolean isSupport(Block block) {
        return block == Blocks.packed_ice || block == Blocks.ice || block == Blocks.snow
                || block == CaveBlocks.packedIceBricks || block.getMaterial() == Material.packedIce;
    }

    @Override public Item getItemDropped(int metadata, Random random, int fortune) { return Item.getItemFromBlock(this); }
    @Override public int quantityDropped(int metadata, int fortune, Random random) { return 1; }

    @Override public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int metadata) {
        player.addExhaustion(0.025F);
        dropBlockAsItem(world, x, y, z, metadata, 0);
    }
}
