package ru.givler.caveabyss.item;

public final class PearlSmoke {
    public static void check() {
        net.minecraft.nbt.NBTTagCompound state=new net.minecraft.nbt.NBTTagCompound();
        if(!ItemAbyssalPearl.activate(state,0) || ItemAbyssalPearl.activate(state,239)
                || !ItemAbyssalPearl.activate(state,240)) throw new AssertionError("Pearl cooldown");
    }
}
