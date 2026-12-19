/*******************************************************************************
 * Copyright 2016, the Biomes O' Plenty Team
 *
 * This work is licensed under a Creative Commons Attribution-NonCommercial-NoDerivatives 4.0 International Public License.
 *
 * To view a copy of this license, visit http://creativecommons.org/licenses/by-nc-nd/4.0/.
 ******************************************************************************/
package sereneseasons.season;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.Season.SubSeason;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.api.season.WeatherHooks;
import sereneseasons.config.BiomeConfig;
import sereneseasons.config.SeasonsConfig;
import sereneseasons.init.ModConfig;

import javax.annotation.Nullable;

public class SeasonASMHelper
{





    public static boolean canSnowAtInSeason(World world, BlockPos pos, boolean checkLight)
    {
        if (!SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension()))
        {
            return world.provider.canSnowAt(pos, checkLight);
        }

        return canSnowAtInSeason(world, pos, checkLight, SeasonHelper.getSeasonState(world));
    }

    public static boolean canSnowAtInSeason(World world, BlockPos pos, boolean checkLight, @Nullable ISeasonState seasonState)
    {
        return canSnowAtInSeason(world, pos, checkLight, seasonState, false);
    }

    public static boolean canSnowAtInSeason(World world, BlockPos pos, boolean checkLight, @Nullable ISeasonState seasonState, boolean useUnmodifiedTemperature)
    {
        Biome biome = world.getBiome(pos);


        if (!BiomeConfig.enablesSeasonalEffects(biome))
        {
            return canSnowAtVanilla(world, pos, checkLight, biome);
        }


        boolean dimensionWhitelisted = SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension());

        float temperature = biome.getTemperature(pos);

        if (!useUnmodifiedTemperature && dimensionWhitelisted)
        {
            if (BiomeConfig.usesTropicalSeasons(biome))
            {
                return false;
            }

            temperature = getFloatTemperature(world, biome, pos);
        }

        if (temperature >= 0.15F)
        {
            return false;
        }
        else if (biome.getDefaultTemperature() >= 0.15F && !ModConfig.seasons.generateSnow)
        {
            return false;
        }
        else if (checkLight)
        {
            if (pos.getY() >= 0 && pos.getY() < 256 && world.getLightFor(EnumSkyBlock.BLOCK, pos) < 10)
            {
                IBlockState state = world.getBlockState(pos);

                if (state.getBlock().isAir(state, world, pos) && Blocks.SNOW_LAYER.canPlaceBlockAt(world, pos))
                {
                    return true;
                }
            }

            return false;
        }

        return true;
    }

    public static boolean canBlockFreezeInSeason(World world, BlockPos pos, boolean noWaterAdj)
    {
        if (!SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension()))
        {
            return world.provider.canBlockFreeze(pos, noWaterAdj);
        }

        return canBlockFreezeInSeason(world, pos, noWaterAdj, SeasonHelper.getSeasonState(world));
    }

    public static boolean canBlockFreezeInSeason(World world, BlockPos pos, boolean noWaterAdj, @Nullable ISeasonState seasonState)
    {
        return canBlockFreezeInSeason(world, pos, noWaterAdj, seasonState, false);
    }

    public static boolean canBlockFreezeInSeason(World world, BlockPos pos, boolean noWaterAdj, @Nullable ISeasonState seasonState, boolean useUnmodifiedTemperature)
    {
        Biome biome = world.getBiome(pos);


        if (!BiomeConfig.enablesSeasonalEffects(biome))
        {
            return canBlockFreezeVanilla(world, pos, noWaterAdj, biome);
        }

        boolean dimensionWhitelisted = SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension());
        float temperature = biome.getTemperature(pos);

        if (!useUnmodifiedTemperature && dimensionWhitelisted)
        {
            if (BiomeConfig.usesTropicalSeasons(biome))
            {
                return false;
            }

            temperature = getFloatTemperature(world, biome, pos);
        }

        if (temperature >= 0.15F)
        {
            return false;
        }
        else if (biome.getDefaultTemperature() >= 0.15F && !ModConfig.seasons.generateIce)
        {
            return false;
        }
        else
        {
            if (pos.getY() >= 0 && pos.getY() < 256 && world.getLightFor(EnumSkyBlock.BLOCK, pos) < 10)
            {
                IBlockState iblockstate = world.getBlockState(pos);
                Block block = iblockstate.getBlock();

                if ((block == Blocks.WATER || block == Blocks.FLOWING_WATER) && iblockstate.getValue(BlockLiquid.LEVEL) == 0)
                {
                    if (!noWaterAdj)
                    {
                        return true;
                    }

                    boolean flag = world.isWater(pos.west()) && world.isWater(pos.east()) && world.isWater(pos.north()) && world.isWater(pos.south());

                    if (!flag)
                    {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    public static boolean isRainingAtInSeason(World world, BlockPos pos)
    {
        return isRainingAtInSeason(world, pos, SeasonHelper.getSeasonState(world));
    }

    public static boolean isRainingAtInSeason(World world, BlockPos pos, ISeasonState seasonState)
    {
        Biome biome = world.getBiome(pos);
        Boolean override = WeatherHooks.getPrecipitationOverride(world, biome, pos, seasonState);

        if (override != null)
        {
            return override;
        }

        if (isDryBiome(biome) || isDryTropicalSeason(world, biome, seasonState))
        {
            return false;
        }

        if (biome.getEnableSnow() || world.canSnowAt(pos, false))
        {
            return false;
        }

        return biome.canRain();
    }





    public static float getFloatTemperature(World world, Biome biome, BlockPos pos)
    {
        if (!SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension()))
        {
            return biome.getTemperature(pos);
        }

        return getFloatTemperature(new SeasonTime(SeasonHelper.getSeasonState(world).getSeasonCycleTicks()).getSubSeason(), biome, pos);
    }

    public static float getFloatTemperature(SubSeason subSeason, Biome biome, BlockPos pos)
    {
        boolean tropicalBiome = BiomeConfig.usesTropicalSeasons(biome);
        float biomeTemp = biome.getTemperature(pos);

        if (!tropicalBiome && biome.getDefaultTemperature() <= 0.8F && BiomeConfig.enablesSeasonalEffects(biome))
        {
            switch (subSeason)
            {
                case LATE_SPRING:
                case EARLY_AUTUMN:
                    biomeTemp = MathHelper.clamp(biomeTemp - 0.1F, -0.5F, 2.0F);
                    break;

                case MID_SPRING:
                case MID_AUTUMN:
                    biomeTemp = MathHelper.clamp(biomeTemp - 0.2F, -0.5F, 2.0F);
                    break;

                case EARLY_SPRING:
                case LATE_AUTUMN:
                    biomeTemp = MathHelper.clamp(biomeTemp - 0.4F, -0.5F, 2.0F);
                    break;

                case EARLY_WINTER:
                case MID_WINTER:
                case LATE_WINTER:
                    biomeTemp = MathHelper.clamp(biomeTemp - 0.8F, -0.5F, 2.0F);
                    break;

                default:
                    break;
            }
        }

        return biomeTemp;
    }





    public static boolean shouldRenderRainSnow(World world, Biome biome)
    {
        ISeasonState seasonState = SeasonHelper.getSeasonState(world);
        Boolean override = WeatherHooks.getPrecipitationOverride(world, biome, null, seasonState);

        if (override != null)
        {
            return override;
        }

        if (isDryBiome(biome) || isDryTropicalSeason(world, biome, seasonState))
        {
            return false;
        }

        return biome.canRain() || biome.getEnableSnow();
    }

    public static boolean shouldHaveRain(World world, Biome biome)
    {
        ISeasonState seasonState = SeasonHelper.getSeasonState(world);
        Boolean override = WeatherHooks.getPrecipitationOverride(world, biome, null, seasonState);

        if (override != null)
        {
            return override;
        }

        if (isDryBiome(biome) || isDryTropicalSeason(world, biome, seasonState))
        {
            return false;
        }

        return biome.canRain();
    }

    public static boolean shouldHaveSnow(World world, Biome biome)
    {
        ISeasonState seasonState = SeasonHelper.getSeasonState(world);
        Boolean override = WeatherHooks.getPrecipitationOverride(world, biome, null, seasonState);

        if (override != null)
        {
            return override;
        }

        if (isDryBiome(biome) || isDryTropicalSeason(world, biome, seasonState))
        {
            return false;
        }

        return biome.getEnableSnow();
    }

    public static boolean shouldAddRainParticles(World world, Biome biome)
    {
        return shouldHaveRain(world, biome);
    }

    private static boolean isDryBiome(Biome biome)
    {
        return !biome.getEnableSnow() && (!biome.canRain() || biome.getRainfall() <= 0.05F);
    }

    private static boolean isDryTropicalSeason(World world, Biome biome, ISeasonState seasonState)
    {
        if (!BiomeConfig.usesTropicalSeasons(biome) || !BiomeConfig.enablesSeasonalEffects(biome) || !SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension()))
        {
            return false;
        }

        Season.TropicalSeason tropicalSeason = seasonState.getTropicalSeason();

        switch (tropicalSeason)
        {
            case EARLY_DRY:
            case MID_DRY:
            case LATE_DRY:
                return true;

            default:
                return false;
        }
    }


    private static boolean canSnowAtVanilla(World world, BlockPos pos, boolean checkLight, Biome biome)
    {
        float temperature = biome.getTemperature(pos);
        if (temperature >= 0.15F) return false;

        if (checkLight)
        {
            if (pos.getY() >= 0 && pos.getY() < 256 && world.getLightFor(EnumSkyBlock.BLOCK, pos) < 10)
            {
                IBlockState state = world.getBlockState(pos);
                return state.getBlock().isAir(state, world, pos) && Blocks.SNOW_LAYER.canPlaceBlockAt(world, pos);
            }
            return false;
        }
        return true;
    }

    private static boolean canBlockFreezeVanilla(World world, BlockPos pos, boolean noWaterAdj, Biome biome)
    {
        float temperature = biome.getTemperature(pos);
        if (temperature >= 0.15F) return false;

        if (pos.getY() >= 0 && pos.getY() < 256 && world.getLightFor(EnumSkyBlock.BLOCK, pos) < 10)
        {
            IBlockState iblockstate = world.getBlockState(pos);
            Block block = iblockstate.getBlock();

            if ((block == Blocks.WATER || block == Blocks.FLOWING_WATER) && iblockstate.getValue(BlockLiquid.LEVEL) == 0)
            {
                if (!noWaterAdj) return true;

                boolean flag = world.isWater(pos.west()) && world.isWater(pos.east()) && world.isWater(pos.north()) && world.isWater(pos.south());
                return !flag;
            }
        }
        return false;
    }
}