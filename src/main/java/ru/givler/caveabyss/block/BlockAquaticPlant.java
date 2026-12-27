package ru.givler.caveabyss.block;

import java.util.Random;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.Item;
import net.minecraft.util.IIcon;

public abstract class BlockAquaticPlant extends BlockWaterlogged {
    private static int renderId = 1;
    private final String[] textures;
    private IIcon[] icons;

    protected BlockAquaticPlant(String name, String... textures) {
        super(name, null);
        this.textures = textures;
        setHardness(0F);
        setStepSound(soundTypeGrass);
    }

    public static void setRenderId(int id) { renderId = id; }

    @Override public void registerBlockIcons(IIconRegister register) {
        icons = new IIcon[textures.length];
        for (int i = 0; i < icons.length; i++) icons[i] = register.registerIcon("caveabyss:" + textures[i]);
        blockIcon = icons[0];
    }

    @Override public IIcon getIcon(int side, int metadata) {
        return icons == null ? blockIcon : icons[Math.min(metadata & 7, icons.length - 1)];
    }

    @Override public int getRenderType() { return renderId; }
    @Override public Item getItemDropped(int metadata, Random random, int fortune) {
        return Item.getItemFromBlock(this);
    }
}
