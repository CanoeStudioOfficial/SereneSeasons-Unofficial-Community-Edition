/*******************************************************************************
 * Copyright 2016, the Biomes O' Plenty Team
 *
 * This work is licensed under a Creative Commons Attribution-NonCommercial-NoDerivatives 4.0 International Public License.
 *
 * To view a copy of this license, visit http://creativecommons.org/licenses/by-nc-nd/4.0/.
 ******************************************************************************/
package sereneseasons.asm.transformer;

import java.util.ArrayList;
import java.util.List;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import net.minecraft.launchwrapper.IClassTransformer;
import sereneseasons.asm.ASMHelper;
import sereneseasons.asm.ObfHelper;

public class EntityRendererTransformer implements IClassTransformer
{
    private static final String[] RENDER_RAIN_SNOW_NAMES = { "renderRainSnow", "func_78474_d", "d" };
    private static final String[] ADD_RAIN_PARTICLES_NAMES = { "addRainParticles", "func_78484_h", "o" };

    private static final String[] GET_BIOME_NAMES = { "getBiome", "func_180494_b", "b" };
    private static final String[] GET_FLOAT_TEMPERATURE_NAMES = { "getTemperature", "func_180626_a", "a" };
    private static final String[] CAN_RAIN_NAMES = { "canRain", "func_76738_d", "e" };
    private static final String[] GET_ENABLE_SNOW_NAMES = { "getEnableSnow", "func_76746_c", "d" };

    private static final String WORLD = "net/minecraft/world/World";
    private static final String BLOCK_POS = "net/minecraft/util/math/BlockPos";
    private static final String BIOME = "net/minecraft/world/biome/Biome";
    private static final String SEASON_HELPER = "sereneseasons/season/SeasonASMHelper";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null) return null;

        if (transformedName.equals("net.minecraft.client.renderer.EntityRenderer"))
        {
            return transformEntityRenderer(basicClass, !transformedName.equals(name));
        }

        return basicClass;
    }

    private byte[] transformEntityRenderer(byte[] bytes, boolean obfuscatedClass)
    {
        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(bytes);
        classReader.accept(classNode, 0);

        List<String> successfulTransformations = new ArrayList<String>();
        String biomeOwner = ObfHelper.unmapType(obfuscatedClass, BIOME);
        String biomeCanRainDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "Z");
        String biomeEnableSnowDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "Z");
        String biomeTemperatureDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "F", BLOCK_POS);
        String getBiomeDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, BIOME, BLOCK_POS);

        String shouldRenderRainSnowDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "Z", WORLD, BIOME);
        String shouldAddRainParticlesDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "Z", WORLD, BIOME);
        String getFloatTemperatureDesc = ObfHelper.createMethodDescriptor(obfuscatedClass, "F", WORLD, BIOME, BLOCK_POS);

        for (MethodNode methodNode : classNode.methods)
        {
            if (ASMHelper.methodEquals(methodNode, RENDER_RAIN_SNOW_NAMES, "(F)V"))
            {
                int worldVarNum = findWorldVarNum(methodNode, obfuscatedClass, biomeOwner, getBiomeDesc);

                MethodInsnNode canRainInsn = ASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, biomeOwner, CAN_RAIN_NAMES, biomeCanRainDesc);
                insertWorldArgumentAndRedirect(methodNode, canRainInsn, worldVarNum, "shouldRenderRainSnow", shouldRenderRainSnowDesc);

                AbstractInsnNode snowJump = ASMHelper.getNextRealInstruction(canRainInsn);
                AbstractInsnNode biomeLoad = snowJump == null ? null : ASMHelper.getNextRealInstruction(snowJump);
                AbstractInsnNode enableSnowInsn = biomeLoad == null ? null : ASMHelper.getNextRealInstruction(biomeLoad);

                if (!(snowJump instanceof JumpInsnNode) || snowJump.getOpcode() != Opcodes.IFNE ||
                        !(biomeLoad instanceof VarInsnNode) || biomeLoad.getOpcode() != Opcodes.ALOAD ||
                        !(enableSnowInsn instanceof MethodInsnNode) ||
                        !ASMHelper.matchesName(((MethodInsnNode) enableSnowInsn).name, GET_ENABLE_SNOW_NAMES) ||
                        !((MethodInsnNode) enableSnowInsn).desc.equals(biomeEnableSnowDesc))
                {
                    throw new RuntimeException("Failed to locate biome.getEnableSnow check in EntityRenderer.renderRainSnow");
                }

                methodNode.instructions.remove(snowJump);
                methodNode.instructions.remove(biomeLoad);
                methodNode.instructions.remove(enableSnowInsn);

                MethodInsnNode temperatureInsn = ASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, biomeOwner, GET_FLOAT_TEMPERATURE_NAMES, biomeTemperatureDesc);
                insertWorldArgumentAndRedirect(methodNode, temperatureInsn, worldVarNum, "getFloatTemperature", getFloatTemperatureDesc, true);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (ASMHelper.methodEquals(methodNode, ADD_RAIN_PARTICLES_NAMES, "()V"))
            {
                int worldVarNum = findWorldVarNum(methodNode, obfuscatedClass, biomeOwner, getBiomeDesc);

                MethodInsnNode canRainInsn = ASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, biomeOwner, CAN_RAIN_NAMES, biomeCanRainDesc);
                insertWorldArgumentAndRedirect(methodNode, canRainInsn, worldVarNum, "shouldAddRainParticles", shouldAddRainParticlesDesc);

                MethodInsnNode temperatureInsn = ASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, biomeOwner, GET_FLOAT_TEMPERATURE_NAMES, biomeTemperatureDesc);
                insertWorldArgumentAndRedirect(methodNode, temperatureInsn, worldVarNum, "getFloatTemperature", getFloatTemperatureDesc, true);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
        }

        if (successfulTransformations.size() != 2)
        {
            throw new RuntimeException("An error occurred transforming EntityRenderer. Applied transformations: " + successfulTransformations);
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        classNode.accept(writer);
        return writer.toByteArray();
    }

    private static int findWorldVarNum(MethodNode methodNode, boolean obfuscatedClass, String biomeOwner, String getBiomeDesc)
    {
        String worldOwner = ObfHelper.unmapType(obfuscatedClass, WORLD);
        MethodInsnNode getBiomeInsn = ASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, worldOwner, GET_BIOME_NAMES, getBiomeDesc);

        AbstractInsnNode argLoad = ASMHelper.getPreviousRealInstruction(getBiomeInsn);
        AbstractInsnNode worldLoad = argLoad == null ? null : ASMHelper.getPreviousRealInstruction(argLoad);

        if (!(worldLoad instanceof VarInsnNode) || worldLoad.getOpcode() != Opcodes.ALOAD)
        {
            throw new RuntimeException("Failed to locate world local variable in EntityRenderer." + methodNode.name);
        }

        return ((VarInsnNode) worldLoad).var;
    }

    private static void insertWorldArgumentAndRedirect(MethodNode methodNode, MethodInsnNode invocation, int worldVarNum, String newName, String newDesc)
    {
        insertWorldArgumentAndRedirect(methodNode, invocation, worldVarNum, newName, newDesc, false);
    }

    private static void insertWorldArgumentAndRedirect(MethodNode methodNode, MethodInsnNode invocation, int worldVarNum, String newName, String newDesc, boolean hasArgument)
    {
        AbstractInsnNode argLoad = ASMHelper.getPreviousRealInstruction(invocation);
        AbstractInsnNode receiverLoad = argLoad;

        if (hasArgument)
        {
            receiverLoad = argLoad == null ? null : ASMHelper.getPreviousRealInstruction(argLoad);
        }

        if (!(receiverLoad instanceof VarInsnNode) || receiverLoad.getOpcode() != Opcodes.ALOAD)
        {
            throw new RuntimeException("Failed to locate biome receiver in EntityRenderer." + methodNode.name);
        }

        methodNode.instructions.insertBefore(receiverLoad, new VarInsnNode(Opcodes.ALOAD, worldVarNum));

        invocation.setOpcode(Opcodes.INVOKESTATIC);
        invocation.owner = SEASON_HELPER;
        invocation.name = newName;
        invocation.desc = newDesc;
    }
}
