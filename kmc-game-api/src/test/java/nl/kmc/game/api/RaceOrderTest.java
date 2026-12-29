package nl.kmc.game.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RaceOrderTest {
    private final UUID a = new UUID(0, 1), b = new UUID(0, 2), c = new UUID(0, 3);

    @Test void theGridCountsAsTheFirstOrder() {
        RaceOrder o = new RaceOrder();
        o.start(List.of(a, b, c));
        assertEquals(new RaceOrder.Pass(1, 2), o.pass(c, 1));
        assertEquals(new RaceOrder.Pass(2, 0), o.pass(a, 1));
        assertEquals(new RaceOrder.Pass(3, 0), o.pass(b, 1));
        assertEquals(new RaceOrder.Pass(1, 1), o.pass(a, 2));
        assertEquals(1, o.place(a));
    }

    @Test void withoutAGridTheFirstGateWinsNothingAndAGateCountsOnce() {
        RaceOrder o = new RaceOrder();
        assertEquals(new RaceOrder.Pass(1, 0), o.pass(a, 1));
        assertNull(o.pass(a, 1));
        assertEquals(0, o.place(b));
    }
}
