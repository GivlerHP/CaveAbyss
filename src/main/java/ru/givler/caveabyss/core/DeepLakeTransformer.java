package ru.givler.caveabyss.core;

import cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Lakes below Y=0.
 *
 * WorldGenLakes.generate gives up at Y<=4 ("while (y > 5 && air) y--; if (y <= 4) return false"),
 * so every lake aimed at the negative layer (vanilla deep lava lakes, BoP poison/lava lakes)
 * silently failed. Both bounds now come from DeepStructureHooks.lakeFloor (-60 in the overworld).
 * Lakes come from many generators (vanilla, RTG RealisticBiomeBase, BoP LakesForcedGenerator)
 * that all pick heights for a 0..255 world, so the entry height is passed through
 * DeepStructureHooks.lakeY, which moves part of the underground lakes into the negative layer.
 */
public final class DeepLakeTransformer implements IClassTransformer, Opcodes {
    private static final String LAKES = "net.minecraft.world.gen.feature.WorldGenLakes";
    private static final String HOOKS = "ru/givler/caveabyss/world/DeepStructureHooks";
    private static final String SPRINGS = "net.minecraft.world.gen.feature.WorldGenLiquids";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) return null;
        if (LAKES.equals(transformedName)) return patchLakes(bytes);
        if (SPRINGS.equals(transformedName)) return patchSprings(bytes);
        return bytes;
    }

    private static byte[] patchLakes(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int patched = 0;
        for (MethodNode method : node.methods) {
            if (!FMLDeobfuscatingRemapper.INSTANCE.mapMethodDesc(method.desc)
                    .equals("(Lnet/minecraft/world/World;Ljava/util/Random;III)Z")) continue;
            String liquid = null;
            for (org.objectweb.asm.tree.FieldNode field : node.fields)
                if (FMLDeobfuscatingRemapper.INSTANCE.mapDesc(field.desc).equals("Lnet/minecraft/block/Block;"))
                    liquid = field.name;
            if (liquid == null) throw new IllegalStateException("CaveAbyss: WorldGenLakes liquid field missing");
            InsnList entry = new InsnList();
            entry.add(new VarInsnNode(ALOAD, 0));
            entry.add(new org.objectweb.asm.tree.FieldInsnNode(GETFIELD, node.name, liquid, findDesc(node, liquid)));
            entry.add(new VarInsnNode(ALOAD, 1));
            entry.add(new VarInsnNode(ALOAD, 2));
            entry.add(new VarInsnNode(ILOAD, 3));
            entry.add(new VarInsnNode(ILOAD, 4));
            entry.add(new VarInsnNode(ILOAD, 5));
            entry.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "lakeY",
                    "(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;Ljava/util/Random;III)I", false));
            entry.add(new VarInsnNode(ISTORE, 4));
            method.instructions.insert(entry);
            boolean loop = false, guard = false;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                AbstractInsnNode next = insn.getNext();
                if (!loop && insn.getOpcode() == ICONST_5 && next != null && next.getOpcode() == IF_ICMPLE) {
                    InsnList floor = floor();
                    floor.add(new InsnNode(ICONST_1));
                    floor.add(new InsnNode(IADD));
                    method.instructions.insertBefore(insn, floor);
                    method.instructions.remove(insn);
                    insn = next;
                    loop = true;
                } else if (loop && !guard && insn.getOpcode() == ICONST_4 && next != null && next.getOpcode() == IF_ICMPGT) {
                    method.instructions.insertBefore(insn, floor());
                    method.instructions.remove(insn);
                    insn = next;
                    guard = true;
                    break;
                }
            }
            if (loop && guard) patched++;
        }
        if (patched != 1) throw new IllegalStateException("CaveAbyss: WorldGenLakes height guard not found");
        return write(node);
    }

    /**
     * Springs switch World.scheduledUpdatesAreImmediate on for their first flow tick, so the
     * whole stream is simulated recursively during generation. With 64 more blocks of caves
     * below (and MBO's waterlogging hook adding frames per step) a spring above a deep shaft
     * overflows the stack. The spring keeps its first tick but flows on with normal ticks.
     */
    private static byte[] patchSprings(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int patched = 0;
        for (MethodNode method : node.methods)
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() != PUTFIELD) continue;
                org.objectweb.asm.tree.FieldInsnNode field = (org.objectweb.asm.tree.FieldInsnNode) insn;
                String name = FMLDeobfuscatingRemapper.INSTANCE.mapFieldName(field.owner, field.name, field.desc);
                if (!field.desc.equals("Z") || !name.equals("scheduledUpdatesAreImmediate") && !name.equals("field_72999_e"))
                    continue;
                AbstractInsnNode value = insn.getPrevious();
                if (value != null && value.getOpcode() == ICONST_1) {
                    method.instructions.set(value, new InsnNode(ICONST_0));
                    patched++;
                }
            }
        if (patched != 1) throw new IllegalStateException("CaveAbyss: WorldGenLiquids immediate flag not found");
        return write(node);
    }

    private static String findDesc(ClassNode node, String name) {
        for (org.objectweb.asm.tree.FieldNode field : node.fields) if (field.name.equals(name)) return field.desc;
        throw new IllegalStateException(name);
    }

    private static InsnList floor() {
        InsnList list = new InsnList();
        list.add(new VarInsnNode(ALOAD, 1));
        list.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "lakeFloor", "(Lnet/minecraft/world/World;)I", false));
        return list;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
