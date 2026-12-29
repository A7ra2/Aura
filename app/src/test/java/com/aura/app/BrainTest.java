package com.aura.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class BrainTest {
    @Test public void categories() {
        assertEquals("Food rules", Brain.category("Allergic to peanuts"));
        assertEquals("Goal", Brain.category("Goal: lose weight"));
    }
    @Test public void repairAndUncertainty() {
        assertEquals("FOOD|Egg|100|157|12", Brain.repair("- FOOD|Egg|100|157|12"));
        assertEquals("Chicken or pork?",
                Brain.question("FOOD|Soup|300|50|3\nQUESTION|Chicken or pork?"));
    }
    @Test public void routing() {
        assertFalse(Brain.thinkFor("photo", "what is this", true));
        assertTrue(Brain.thinkFor("coach",
                "Why am I not losing weight and how can I plan meals?", true));
    }
    @Test public void evalPasses() {
        assertTrue(Brain.eval().contains("9/9"));
    }
}
