package com.aftermove.game;

import org.junit.Test;
import static org.junit.Assert.*;

/** Coin and gem pill text: short and readable for any value (simulation only, plain JVM). */
public class CounterTextTest {
    @Test public void formats() {
        assertEquals("0", Wz.count(0)); assertEquals("1000", Wz.count(1000)); assertEquals("99999", Wz.count(99999));
        assertEquals("100K", Wz.count(100000)); assertEquals("123K", Wz.count(123456)); assertEquals("999K", Wz.count(999999));
        assertEquals("1M", Wz.count(1000000)); assertEquals("1.2M", Wz.count(1234567)); assertEquals("12.3M", Wz.count(12345678)); assertEquals("123M", Wz.count(123456789));
        assertEquals("1B", Wz.count(1000000000L)); assertEquals("2.1B", Wz.count(2147000000L));
        for (long v : new long[]{5, 99999, 100000, 987654, 5555555, 2147483647L}) assertTrue(Wz.count(v).length() <= 5);
    }
}
