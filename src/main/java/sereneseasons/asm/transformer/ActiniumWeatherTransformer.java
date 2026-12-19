package sereneseasons.asm.transformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import net.minecraft.launchwrapper.IClassTransformer;
import sereneseasons.asm.SSASMHelper;

public class ActiniumWeatherTransformer implements IClassTransformer
{
    private static final String ACTINIUM_WEATHER_COLUMNS = "com.dhj.actinium.render.WeatherColumns";

    private static final String[] GET_FLOAT_TEMPERATURE_NAMES = { "getTemperature", "func_180626_a" };
    private static final String[] CAN_RAIN_NAMES = { "canRain", "func_76738_d" };
    private static final String[] GET_ENABLE_SNOW_NAMES = { "getEnableSnow", "func_76746_c" };

    private static final String BIOME = "net/minecraft/world/biome/Biome";
    private static final String CLIENT_WEATHER_HELPER = "sereneseasons/season/ClientWeatherHelper";

    private static final String CAN_RAIN_DESC = "()Z";
    private static final String TEMPERATURE_DESC = "(Lnet/minecraft/util/math/BlockPos;)F";
    private static final String CLIENT_RAIN_DESC = "(Lnet/minecraft/world/biome/Biome;)Z";
    private static final String CLIENT_TEMPERATURE_DESC = "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/util/math/BlockPos;)F";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null || !ACTINIUM_WEATHER_COLUMNS.equals(transformedName))
        {
            return basicClass;
        }

        return transformWeatherColumns(basicClass);
    }

    private byte[] transformWeatherColumns(byte[] bytes)
    {
        ClassNode classNode = new ClassNode();
        new ClassReader(bytes).accept(classNode, 0);
        int transformed = 0;

        for (MethodNode methodNode : classNode.methods)
        {
            for (AbstractInsnNode insnNode : methodNode.instructions.toArray())
            {
                if (!(insnNode instanceof MethodInsnNode))
                {
                    continue;
                }

                MethodInsnNode invocation = (MethodInsnNode) insnNode;

                if (invocation.getOpcode() != Opcodes.INVOKEVIRTUAL || !BIOME.equals(SSASMHelper.normalizeClassName(invocation.owner)))
                {
                    continue;
                }

                String normalizedName = SSASMHelper.normalizeMethodName(invocation.owner, invocation.name, invocation.desc);
                boolean canRain = SSASMHelper.matchesName(invocation.name, CAN_RAIN_NAMES) || SSASMHelper.matchesName(normalizedName, CAN_RAIN_NAMES);
                boolean enableSnow = SSASMHelper.matchesName(invocation.name, GET_ENABLE_SNOW_NAMES) || SSASMHelper.matchesName(normalizedName, GET_ENABLE_SNOW_NAMES);
                boolean temperature = SSASMHelper.matchesName(invocation.name, GET_FLOAT_TEMPERATURE_NAMES) || SSASMHelper.matchesName(normalizedName, GET_FLOAT_TEMPERATURE_NAMES);

                if ((canRain || enableSnow) && CAN_RAIN_DESC.equals(invocation.desc))
                {
                    invocation.setOpcode(Opcodes.INVOKESTATIC);
                    invocation.owner = CLIENT_WEATHER_HELPER;
                    invocation.name = canRain ? "shouldHaveRain" : "shouldHaveSnow";
                    invocation.desc = CLIENT_RAIN_DESC;
                    invocation.itf = false;
                    transformed++;
                }
                else if (temperature && TEMPERATURE_DESC.equals(invocation.desc))
                {
                    invocation.setOpcode(Opcodes.INVOKESTATIC);
                    invocation.owner = CLIENT_WEATHER_HELPER;
                    invocation.name = "getTemperature";
                    invocation.desc = CLIENT_TEMPERATURE_DESC;
                    invocation.itf = false;
                    transformed++;
                }
            }
        }

        if (transformed == 0)
        {
            return bytes;
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        classNode.accept(writer);
        return writer.toByteArray();
    }
}
