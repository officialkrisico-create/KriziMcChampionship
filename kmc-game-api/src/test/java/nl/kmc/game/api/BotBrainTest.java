package nl.kmc.game.api;

import nl.kmc.game.api.BotBrain.Mode;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BotBrainTest {

    @Test
    void aJumpIsAnArcThatStartsAndEndsOnTheGround() {
        assertEquals(0, BotBrain.jumpOffset(0), 1e-9);
        assertEquals(0, BotBrain.jumpOffset(BotBrain.JUMP_TICKS), 1e-9);
        assertEquals(BotBrain.JUMP_HEIGHT, BotBrain.jumpOffset(BotBrain.JUMP_TICKS / 2), 1e-9);
        double prev = 0;
        for (int t = 1; t <= BotBrain.JUMP_TICKS / 2; t++) { assertTrue(BotBrain.jumpOffset(t) > prev); prev = BotBrain.jumpOffset(t); }
    }

    @Test
    void aStepMovesByTheStepLengthInTheHeading() {
        double[] n = BotBrain.step(10, 20, 0, 0.45);
        assertEquals(10.45, n[0], 1e-9);
        assertEquals(20, n[1], 1e-9);
        double[] up = BotBrain.step(0, 0, Math.PI / 2, 1);
        assertEquals(0, up[0], 1e-9);
        assertEquals(1, up[1], 1e-9);
    }

    @Test
    void theHeadingPointsAtTheTargetAndTheYawLooksTheSameWay() {
        double h = BotBrain.headingTo(0, 0, 0, 5);          // straight +z
        assertEquals(Math.PI / 2, h, 1e-9);
        assertEquals(0f, BotBrain.yawTo(0, 5), 1e-4);       // yaw 0 faces +z in Minecraft
        assertEquals(-90f, BotBrain.yawTo(5, 0), 1e-4);     // +x is yaw -90
        assertEquals(90f, BotBrain.yawTo(-5, 0), 1e-4);
    }

    @Test
    void aWanderingBotKeepsItsHeadingMostOfTheTimeAndTurnsSometimes() {
        Random r = new Random(7);
        int turns = 0;
        for (int i = 0; i < 1000; i++) if (BotBrain.wander(1.0, r, 0.06) != 1.0) turns++;
        assertTrue(turns > 20 && turns < 120, "turns: " + turns);
    }

    @Test
    void actionsAreSpreadOverTheBotsByTheirOffset() {
        int hits = 0;
        for (int tick = 0; tick < 40; tick++) if (BotBrain.due(tick, 40, 5)) hits++;
        assertEquals(1, hits);
        assertTrue(BotBrain.due(35, 40, 5));
        assertFalse(BotBrain.due(0, 0, 0));
    }

    @Test
    void modesParseAndSayWhatTheyDo() {
        assertEquals(Mode.REAL_CHAOS, Mode.parse("real-chaos"));
        assertEquals(Mode.WANDER, Mode.parse(" Wander "));
        assertNull(Mode.parse("fly"));
        assertTrue(Mode.CHAOS.walks && Mode.CHAOS.jumps && Mode.CHAOS.hits && !Mode.CHAOS.ignoresEdges);
        assertTrue(Mode.REAL_CHAOS.ignoresEdges);
        assertFalse(Mode.IDLE.walks || Mode.IDLE.jumps || Mode.IDLE.hits);
        assertTrue(Mode.HIT.hits && !Mode.HIT.walks);
    }
}
