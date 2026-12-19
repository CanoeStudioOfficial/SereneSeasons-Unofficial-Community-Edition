package sereneseasons.season;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Client-side bridge used by renderer compatibility patches (e.g. Actinium/Sodium weather rendering)
 * that do not invoke EntityRenderer's vanilla weather methods.
 */
public final class ClientWeatherHelper
{
    private ClientWeatherHelper()
    {
    }

    public static boolean shouldHaveRain(Biome biome)
    {
        World world = Minecraft.getMinecraft().world;
        return world == null ? biome.canRain() : SeasonASMHelper.shouldHaveRain(world, biome);
    }

    public static boolean shouldHaveSnow(Biome biome)
    {
        World world = Minecraft.getMinecraft().world;
        return world == null ? biome.getEnableSnow() : SeasonASMHelper.shouldHaveSnow(world, biome);
    }

    public static boolean shouldRenderRainSnow(Biome biome)
    {
        World world = Minecraft.getMinecraft().world;
        return world == null ? biome.canRain() || biome.getEnableSnow() : SeasonASMHelper.shouldRenderRainSnow(world, biome);
    }

    public static float getTemperature(Biome biome, BlockPos pos)
    {
        World world = Minecraft.getMinecraft().world;
        return world == null ? biome.getTemperature(pos) : SeasonASMHelper.getFloatTemperature(world, biome, pos);
    }

    public static boolean shouldAllowPrecipitation(World world, Biome biome)
    {
        if (world == null || biome == null)
        {
            return biome == null || biome.canRain() || biome.getEnableSnow();
        }

        return SeasonASMHelper.shouldHaveRain(world, biome) || SeasonASMHelper.shouldHaveSnow(world, biome);
    }
}
