package gregtech.common.metatileentities.multi.electric.generator;

import gregtech.api.GTValues;

import org.junit.jupiter.api.Test;

import static gregtech.common.metatileentities.multi.electric.generator.WindTurbineMath.production;
import static gregtech.common.metatileentities.multi.electric.generator.WindTurbineMath.strength;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WindTurbineMathTest {

    @Test
    void windDependsOnHeightTimeAndWeather() {
        assertEquals(0, strength(64, 0, true, true));
        double clear = strength(192, 0, false, false);
        assertTrue(strength(128, 0, false, false) < clear);
        assertEquals(clear, strength(230, 0, false, false));
        assertTrue(strength(192, 100, false, false) > clear);
        double rain = strength(192, 0, true, false);
        assertTrue(rain > clear);
        assertTrue(strength(192, 0, true, true) > rain);
        assertEquals(1, strength(192, 100, true, true));
    }

    @Test
    void neutroniumPeaksAtHalfAnAmpAndHalfSpeedGivesQuarterPower() {
        for (int tier = GTValues.EV; tier <= GTValues.UV; tier++) {
            long peak = GTValues.V[tier] / 2;
            assertEquals(peak, production(tier, 400, 100, 100));
            assertEquals(peak, production(tier, 500, 120, 100));
            assertEquals(peak / 4, production(tier, 400, 50, 100));
            assertEquals(0, production(tier, 400, 0, 100));
        }
    }

    @Test
    void weakerMaterialsScaleMoreSlowlyWithTier() {
        assertEquals(332, production(GTValues.EV, 130, 100, 100));
        assertEquals(40677, production(GTValues.UV, 130, 100, 100));
        assertEquals(89449, production(GTValues.UV, 220, 100, 100));
    }
}
