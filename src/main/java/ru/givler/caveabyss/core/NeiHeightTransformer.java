package ru.givler.caveabyss.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/**
 * NEI chunk overlay (F9) draws chunk borders from {@code worldMinHeight}, which knows only the
 * CubicChunks API and otherwise returns 0. Its fallback now asks CaveAbyss, so the borders reach
 * Y=-64 in the extended Overworld. Optional: does nothing without NEI.
 */
public final class NeiHeightTransformer implements IClassTransformer, Opcodes {
    private static final String TARGET = "codechicken.nei.WorldOverlayRenderer";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        if (bytes == null || !TARGET.equals(target)) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int patched = 0;
        for (MethodNode method : node.methods) {
            if (!method.name.equals("worldMinHeight") || !method.desc.equals("(Lnet/minecraft/world/World;)I")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() != ICONST_0 || insn.getNext() == null || insn.getNext().getOpcode() != IRETURN) continue;
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new MethodInsnNode(INVOKESTATIC, "ru/givler/caveabyss/core/MinusOneHooks",
                        "minimumY", "(Lnet/minecraft/world/World;)I", false));
                method.instructions.insertBefore(insn, hook);
                method.instructions.remove(insn);
                patched++;
            }
        }
        // A different NEI build without this fallback: leave it alone rather than break the game.
        if (patched == 0) {
            System.out.println("[CaveAbyss] NEI chunk overlay height fallback not found; F9 borders stay at Y=0");
            return bytes;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
