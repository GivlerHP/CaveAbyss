package ru.givler.caveabyss.block;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSlab;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

public final class BlockBasicSlab extends BlockSlab {
    @SideOnly(Side.CLIENT) private IIcon sideIcon;
    private final BlockBase source;
    private final BlockBasicSlab single;

    private BlockBasicSlab(BlockBase source, BlockBasicSlab half) {
        super(half != null, source.getMaterial());
        this.source = source;
        this.single = half == null ? this : half;
        source.applyProperties(this);
        setBlockName(source.name + "_slab");
        setCreativeTab(half == null ? CaveCreativeTab.INSTANCE : null);
        useNeighborBrightness = half == null;
        setLightOpacity(half == null ? 0 : source.getLightOpacity());
    }

    static BlockBasicSlab registerPair(BlockBase source) {
        BlockBasicSlab half = new BlockBasicSlab(source, null);
        BlockBasicSlab full = new BlockBasicSlab(source, half);
        String name = source.name + "_slab";
        GameRegistry.registerBlock(half, SlabItem.class, name, half, full, Boolean.FALSE);
        GameRegistry.registerBlock(full, SlabItem.class, name + "_double", half, full, Boolean.TRUE);
        GameRegistry.addShapedRecipe(new ItemStack(half, 6), "###", '#', source);
        return half;
    }

    public static final class SlabItem extends ItemSlab {
        public SlabItem(Block block, BlockBasicSlab half, BlockBasicSlab full, Boolean isDouble) {
            super(block, half, full, isDouble);
        }
    }

    @Override protected boolean canSilkHarvest() { return false; }
    @Override public String func_150002_b(int meta) { return getUnlocalizedName(); }
    @Override public Item getItemDropped(int meta, Random random, int fortune) { return Item.getItemFromBlock(single); }
    @Override public Item getItem(World world, int x, int y, int z) { return Item.getItemFromBlock(single); }

    @Override @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister atlas) {
        if (this == single && source == CaveBlocks.polishedCalcite)
            sideIcon = atlas.registerIcon("caveabyss:polished_calcite_slab_side");
    }

    @Override @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return side >= 2 && sideIcon != null ? sideIcon : source.getIcon(side, 0);
    }
}
