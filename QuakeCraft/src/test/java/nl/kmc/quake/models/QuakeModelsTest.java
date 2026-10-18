package nl.kmc.quake.models;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class QuakeModelsTest {

    @Test
    void jumpPadHeightIsTheRealPeak() {
        for (double h : new double[]{3, 6, 10, 16}) {
            double v = JumpPad.heightToVelocity(h);
            assertEquals(h, JumpPad.peakHeight(v), 0.05, "height " + h);
        }
    }

    @Test
    void higherPadsLaunchHarder() {
        assertTrue(JumpPad.heightToVelocity(10) > JumpPad.heightToVelocity(3));
        assertTrue(JumpPad.heightToVelocity(16) > JumpPad.heightToVelocity(10));
    }

    @Test
    void absurdHeightsAreClamped() {
        assertTrue(JumpPad.heightToVelocity(-5) > 0);
        assertEquals(JumpPad.heightToVelocity(60), JumpPad.heightToVelocity(5000), 1e-9);
    }

    @Test
    void shieldBlocksOnceThenBreaks() {
        PlayerState s = new PlayerState(UUID.randomUUID(), "a");
        assertFalse(s.hasShield());
        s.giveShield(60_000);
        assertTrue(s.hasShield());
        s.breakShield();
        assertFalse(s.hasShield());
    }

    @Test
    void buffsEndOnDeath() {
        PlayerState s = new PlayerState(UUID.randomUUID(), "a");
        s.giveShield(60_000);
        s.giveDoublePoints(60_000);
        s.giveRapidFire(60_000);
        s.clearBuffs();
        assertFalse(s.hasShield());
        assertFalse(s.hasDoublePoints());
        assertFalse(s.hasRapidFire());
    }

    @Test
    void rapidFireHalvesTheCooldown() {
        PlayerState s = new PlayerState(UUID.randomUUID(), "a");
        s.markShot();
        assertFalse(s.canShoot(60_000));
        assertTrue(s.msUntilNextShot(60_000) > 30_000);
        s.giveRapidFire(60_000);
        assertTrue(s.msUntilNextShot(60_000) <= 30_000);
    }

    @Test
    void noMimicDeviceAnymore() {
        assertNull(PowerupType.fromConfigKey("mimic_device"));
        assertNotNull(PowerupType.fromConfigKey("shield"));
        assertTrue(PowerupType.SHIELD.isBuff());
        assertTrue(PowerupType.BLINK.isWeapon());
    }
}
