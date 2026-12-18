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
import sereneseasons.asm.SSASMHelper;

public class SSEntityRendererTransformer implements IClassTransformer
{
    private static final String[] RENDER_RAIN_SNOW_NAMES = { "renderRainSnow", "func_78474_d" };
    private static final String[] ADD_RAIN_PARTICLES_NAMES = { "addRainParticles", "func_78484_h" };

    private static final String[] GET_BIOME_NAMES = { "getBiome", "func_180494_b" };
    private static final String[] GET_FLOAT_TEMPERATURE_NAMES = { "getTemperature", "func_180626_a" };
    private static final String[] CAN_RAIN_NAMES = { "canRain", "func_76738_d" };
    private static final String[] GET_ENABLE_SNOW_NAMES = { "getEnableSnow", "func_76746_c" };

    private static final String WORLD = "net/minecraft/world/World";
    private static final String BIOME = "net/minecraft/world/biome/Biome";
    private static final String SEASON_HELPER = "sereneseasons/season/SeasonASMHelper";

    private static final String GET_BIOME_DESC = "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;";
    private static final String CAN_RAIN_DESC = "()Z";
    private static final String ENABLE_SNOW_DESC = "()Z";
    private static final String TEMPERATURE_DESC = "(Lnet/minecraft/util/math/BlockPos;)F";
    private static final String SHOULD_RAIN_DESC = "(Lnet/minecraft/world/World;Lnet/minecraft/world/biome/Biome;)Z";
    private static final String FLOAT_TEMPERATURE_DESC = "(Lnet/minecraft/world/World;Lnet/minecraft/world/biome/Biome;Lnet/minecraft/util/math/BlockPos;)F";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null) return null;

        if (transformedName.equals("net.minecraft.client.renderer.EntityRenderer"))
        {
            return transformEntityRenderer(basicClass);
        }

        return basicClass;
    }

    private byte[] transformEntityRenderer(byte[] bytes)
    {
        ClassNode classNode = new ClassNode();
        ClassReader classReader = new ClassReader(bytes);
        classReader.accept(classNode, 0);

        List<String> successfulTransformations = new ArrayList<String>();

        for (MethodNode methodNode : classNode.methods)
        {
            if (SSASMHelper.methodEquals(classNode.name, methodNode, RENDER_RAIN_SNOW_NAMES, "(F)V"))
            {
                int worldVarNum = findWorldVarNum(methodNode);

                MethodInsnNode canRainInsn = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, BIOME, CAN_RAIN_NAMES, CAN_RAIN_DESC);
                insertWorldArgumentAndRedirect(methodNode, canRainInsn, worldVarNum, "shouldRenderRainSnow", SHOULD_RAIN_DESC);

                AbstractInsnNode snowJump = SSASMHelper.getNextRealInstruction(canRainInsn);
                AbstractInsnNode biomeLoad = snowJump == null ? null : SSASMHelper.getNextRealInstruction(snowJump);
                AbstractInsnNode enableSnowInsn = biomeLoad == null ? null : SSASMHelper.getNextRealInstruction(biomeLoad);

                if (!(snowJump instanceof JumpInsnNode) || snowJump.getOpcode() != Opcodes.IFNE ||
                        !(biomeLoad instanceof VarInsnNode) || biomeLoad.getOpcode() != Opcodes.ALOAD ||
                        !(enableSnowInsn instanceof MethodInsnNode) ||
                        !SSASMHelper.methodInsnMatches((MethodInsnNode) enableSnowInsn, BIOME, GET_ENABLE_SNOW_NAMES, ENABLE_SNOW_DESC))
                {
                    throw new RuntimeException("Failed to locate biome.getEnableSnow check in EntityRenderer.renderRainSnow");
                }

                methodNode.instructions.remove(snowJump);
                methodNode.instructions.remove(biomeLoad);
                methodNode.instructions.remove(enableSnowInsn);

                MethodInsnNode temperatureInsn = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, BIOME, GET_FLOAT_TEMPERATURE_NAMES, TEMPERATURE_DESC);
                insertWorldArgumentAndRedirect(methodNode, temperatureInsn, worldVarNum, "getFloatTemperature", FLOAT_TEMPERATURE_DESC, true);

                successfulTransformations.add(methodNode.name + " " + methodNode.desc);
            }
            else if (SSASMHelper.methodEquals(classNode.name, methodNode, ADD_RAIN_PARTICLES_NAMES, "()V"))
            {
                int worldVarNum = findWorldVarNum(methodNode);

                MethodInsnNode canRainInsn = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, BIOME, CAN_RAIN_NAMES, CAN_RAIN_DESC);
                insertWorldArgumentAndRedirect(methodNode, canRainInsn, worldVarNum, "shouldAddRainParticles", SHOULD_RAIN_DESC);

                MethodInsnNode temperatureInsn = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, BIOME, GET_FLOAT_TEMPERATURE_NAMES, TEMPERATURE_DESC);
                insertWorldArgumentAndRedirect(methodNode, temperatureInsn, worldVarNum, "getFloatTemperature", FLOAT_TEMPERATURE_DESC, true);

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

    private static int findWorldVarNum(MethodNode methodNode)
    {
        MethodInsnNode getBiomeInsn = SSASMHelper.getUniqueMethodInsnNode(methodNode, Opcodes.INVOKEVIRTUAL, WORLD, GET_BIOME_NAMES, GET_BIOME_DESC);

        AbstractInsnNode argLoad = SSASMHelper.getPreviousRealInstruction(getBiomeInsn);
        AbstractInsnNode worldLoad = argLoad == null ? null : SSASMHelper.getPreviousRealInstruction(argLoad);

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
        AbstractInsnNode argLoad = SSASMHelper.getPreviousRealInstruction(invocation);
        AbstractInsnNode receiverLoad = argLoad;

        if (hasArgument)
        {
            receiverLoad = argLoad == null ? null : SSASMHelper.getPreviousRealInstruction(argLoad);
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
