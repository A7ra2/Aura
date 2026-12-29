package com.aura.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TargetsTest {
    @Test
    public void maleMaintainLight() {
        // BMR = 10*70 + 6.25*170 - 5*25 + 5 = 1642.5; x1.375 = 2258 -> 2260
        Targets.Result t = Targets.compute(70, 170, 25, "Male", 1, 1);
        assertEquals(2260, t.kcal);
        assertEquals(84, t.protein); // 1.2 g/kg
    }

    @Test
    public void femaleLoseModerate() {
        // BMR = 10*60 + 6.25*160 - 5*30 - 161 = 1289; x1.55 = 1998; -500 = 1498 -> 1500
        Targets.Result t = Targets.compute(60, 160, 30, "Female", 2, 0);
        assertEquals(1500, t.kcal);
        assertEquals(96, t.protein); // 1.6 g/kg
    }

    @Test
    public void gainAddsCaloriesAndProtein() {
        Targets.Result t = Targets.compute(70, 170, 25, "Male", 1, 2);
        assertEquals(2560, t.kcal);
        assertEquals(126, t.protein); // 1.8 g/kg
    }

    @Test
    public void teenNeverGetsDeficit() {
        Targets.Result t = Targets.compute(55, 165, 16, "Female", 1, 0);
        assertEquals(t.maintenance, t.kcal);
        assertTrue(t.note.contains("Under 18"));
    }

    @Test
    public void lowWeightNeverGetsDeficit() {
        Targets.Result t = Targets.compute(45, 170, 25, "Female", 1, 0);
        assertEquals(t.maintenance, t.kcal);
    }

    @Test
    public void targetNeverBelowFloor() {
        Targets.Result t = Targets.compute(50, 150, 60, "Female", 0, 0);
        assertTrue(t.kcal >= 1200);
    }
}
