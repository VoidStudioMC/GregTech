package gregtech.common.metatileentities.multi.electric.generator;

import gregtech.api.GTValues;

import net.minecraft.world.World;

import static gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityWindRotorHolder.FULL_WIND_HEIGHT;
import static gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityWindRotorHolder.MIN_WIND_HEIGHT;

public final class WindTurbineMath {

    private static final int NEUTRONIUM_POWER = 400;
    private static final double MAX_AMPS = 0.5;

    private WindTurbineMath() {}

    public static double strength(World world, int y) {
        return strength(y, world.getTotalWorldTime(), world.isRaining(), world.isThundering());
    }

    static double strength(int y, long ticks, boolean rain, boolean thunder) {
        double height = Math.max(0, Math.min(1, (y - MIN_WIND_HEIGHT) / (double) (FULL_WIND_HEIGHT - MIN_WIND_HEIGHT)));
        // Two overlapping gust cycles keep nearby rotors in sync without storing wind in the world.
        double gust = 0.72 + 0.15 * Math.sin(ticks / 193.0) + 0.08 * Math.sin(ticks / 53.0);
        double weather = thunder ? 0.18 : rain ? 0.09 : 0;
        return height * (2 - height) * Math.min(1, gust + weather);
    }

    static long production(int tier, int power, int speed, int maxSpeed) {
        double material = Math.max(0, Math.min(NEUTRONIUM_POWER, power)) / (double) NEUTRONIUM_POWER;
        double fraction = Math.max(0, Math.min(speed, maxSpeed)) / (double) maxSpeed;
        // Each holder upgrade multiplies output by 3 to 4 depending on blade material.
        double peak = GTValues.V[GTValues.EV] * MAX_AMPS * material * Math.pow(3 + material, tier - GTValues.EV);
        return (long) (peak * fraction * fraction);
    }
}
