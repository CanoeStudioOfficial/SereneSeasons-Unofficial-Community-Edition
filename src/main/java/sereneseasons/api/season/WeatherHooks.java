package sereneseasons.api.season;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * Public API for controlling seasonal precipitation (rain/snow) from other mods.
 * <p>
 * Providers are queried before SereneSeasons' default seasonal rules. Returning
 * {@code null} falls through to the next provider and finally to the default logic.
 * Returning {@link Boolean#TRUE} forces precipitation and {@link Boolean#FALSE}
 * suppresses it for the given biome/position/season state.
 * <p>
 * Example: allowing rain in a desert during the wet season:
 * <pre>
 * WeatherHooks.registerWeatherProvider(new WeatherHooks.IWeatherProvider()
 * {
 *     public Boolean getPrecipitationOverride(World world, Biome biome, BlockPos pos, ISeasonState seasonState)
 *     {
 *         if (biome == Biomes.DESERT && seasonState.getTropicalSeason() == Season.TropicalSeason.MID_WET)
 *         {
 *             return Boolean.TRUE;
 *         }
 *         return null;
 *     }
 * });
 * </pre>
 */
public final class WeatherHooks
{
    public interface IWeatherProvider
    {
        /**
         * @param world current world
         * @param biome biome being queried
         * @param pos block position being queried, or {@code null} for client-side rendering checks
         * @param seasonState current season state
         * @return {@code null} for default behavior, {@link Boolean#TRUE} to force precipitation,
         *         or {@link Boolean#FALSE} to suppress precipitation
         */
        @Nullable
        Boolean getPrecipitationOverride(World world, Biome biome, @Nullable BlockPos pos, ISeasonState seasonState);

        /**
         * Providers with higher priority are queried first.
         */
        default int getPriority()
        {
            return 0;
        }
    }

    private static final List<IWeatherProvider> PROVIDERS = new ArrayList<IWeatherProvider>();

    private WeatherHooks()
    {
    }

    public static synchronized void registerWeatherProvider(IWeatherProvider provider)
    {
        if (provider == null) throw new NullPointerException("provider");

        PROVIDERS.add(provider);
        Collections.sort(PROVIDERS, new Comparator<IWeatherProvider>()
        {
            @Override
            public int compare(IWeatherProvider a, IWeatherProvider b)
            {
                return Integer.compare(b.getPriority(), a.getPriority());
            }
        });
    }

    public static synchronized void unregisterWeatherProvider(IWeatherProvider provider)
    {
        PROVIDERS.remove(provider);
    }

    @Nullable
    public static Boolean getPrecipitationOverride(World world, Biome biome, @Nullable BlockPos pos, ISeasonState seasonState)
    {
        IWeatherProvider[] providers;

        synchronized (WeatherHooks.class)
        {
            if (PROVIDERS.isEmpty())
            {
                return null;
            }

            providers = PROVIDERS.toArray(new IWeatherProvider[PROVIDERS.size()]);
        }

        for (IWeatherProvider provider : providers)
        {
            Boolean result = provider.getPrecipitationOverride(world, biome, pos, seasonState);

            if (result != null)
            {
                return result;
            }
        }

        return null;
    }
}
