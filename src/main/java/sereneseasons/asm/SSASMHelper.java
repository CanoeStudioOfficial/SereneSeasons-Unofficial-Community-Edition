/*******************************************************************************
 * Copyright 2016, the Biomes O' Plenty Team
 *
 * This work is licensed under a Creative Commons Attribution-NonCommercial-NoDerivatives 4.0 International Public License.
 *
 * To view a copy of this license, visit http://creativecommons.org/licenses/by-nc-nd/4.0/.
 ******************************************************************************/
package sereneseasons.asm;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import net.minecraftforge.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;

public class SSASMHelper
{
    public static boolean methodEquals(String owner, MethodNode methodNode, String[] names, String desc)
    {
        if (!describe(methodNode.desc).equals(desc) && !methodNode.desc.equals(desc))
        {
            return false;
        }

        return matchesName(methodNode.name, names) || matchesName(normalizeMethodName(owner, methodNode.name, methodNode.desc), names);
    }

    public static void clearNextInstructions(MethodNode methodNode, AbstractInsnNode insnNode)
    {
        Iterator<AbstractInsnNode> iterator = methodNode.instructions.iterator(methodNode.instructions.indexOf(insnNode));

        while (iterator.hasNext())
        {
            iterator.next();
            iterator.remove();
        }
    }

    public static MethodInsnNode getUniqueMethodInsnNode(MethodNode methodNode, int opcode, String owner, String[] names, String desc)
    {
        List<MethodInsnNode> matchedMethodNodes = matchMethodInsnNodes(methodNode, opcode, owner, names, desc);

        if (matchedMethodNodes.isEmpty()) throw new RuntimeException("No method instruction node found in " + methodNode.name + methodNode.desc + " matching " + owner + " " + names[0] + " " + desc);
        if (matchedMethodNodes.size() > 1) throw new RuntimeException("Multiple method instruction nodes found in " + methodNode.name + methodNode.desc + " matching " + owner + " " + names[0] + " " + desc);

        return matchedMethodNodes.get(0);
    }

    public static List<MethodInsnNode> matchMethodInsnNodes(MethodNode methodNode, int opcode, String owner, String[] names, String desc)
    {
        ArrayList<MethodInsnNode> matches = new ArrayList<MethodInsnNode>();

        for (AbstractInsnNode insnNode : methodNode.instructions.toArray())
        {
            if (insnNode instanceof MethodInsnNode && insnNode.getOpcode() == opcode)
            {
                MethodInsnNode methodInsnNode = (MethodInsnNode) insnNode;

                if (!normalizeClassName(methodInsnNode.owner).equals(owner))
                {
                    continue;
                }

                if (!matchesName(methodInsnNode.name, names) && !matchesName(normalizeMethodName(methodInsnNode.owner, methodInsnNode.name, methodInsnNode.desc), names))
                {
                    continue;
                }

                if (describe(methodInsnNode.desc).equals(desc) || methodInsnNode.desc.equals(desc))
                {
                    matches.add(methodInsnNode);
                }
            }
        }

        return matches;
    }

    public static boolean methodInsnMatches(MethodInsnNode methodInsnNode, String owner, String[] names, String desc)
    {
        if (!normalizeClassName(methodInsnNode.owner).equals(owner))
        {
            return false;
        }

        if (!matchesName(methodInsnNode.name, names) && !matchesName(normalizeMethodName(methodInsnNode.owner, methodInsnNode.name, methodInsnNode.desc), names))
        {
            return false;
        }

        return describe(methodInsnNode.desc).equals(desc) || methodInsnNode.desc.equals(desc);
    }

    public static boolean matchesName(String name, String[] names)
    {
        for (String candidate : names)
        {
            if (candidate.equals(name))
            {
                return true;
            }
        }

        return false;
    }

    public static String normalizeClassName(String internalName)
    {
        try
        {
            return FMLDeobfuscatingRemapper.INSTANCE.map(internalName);
        }
        catch (Throwable ignored)
        {
            return internalName;
        }
    }

    public static String normalizeMethodName(String owner, String name, String desc)
    {
        try
        {
            return FMLDeobfuscatingRemapper.INSTANCE.mapMethodName(owner, name, desc);
        }
        catch (Throwable ignored)
        {
            return name;
        }
    }

    public static String describe(String desc)
    {
        try
        {
            return FMLDeobfuscatingRemapper.INSTANCE.mapMethodDesc(desc);
        }
        catch (Throwable ignored)
        {
            return desc;
        }
    }

    public static AbstractInsnNode getPreviousRealInstruction(AbstractInsnNode insnNode)
    {
        AbstractInsnNode current = insnNode.getPrevious();

        while (current != null && isPseudoInstruction(current))
        {
            current = current.getPrevious();
        }

        return current;
    }

    public static AbstractInsnNode getNextRealInstruction(AbstractInsnNode insnNode)
    {
        AbstractInsnNode current = insnNode.getNext();

        while (current != null && isPseudoInstruction(current))
        {
            current = current.getNext();
        }

        return current;
    }

    public static boolean isPseudoInstruction(AbstractInsnNode insnNode)
    {
        return insnNode instanceof LabelNode || insnNode instanceof LineNumberNode || insnNode instanceof FrameNode;
    }
}
