package com.example.fbradioprobe.export;

import static org.junit.Assert.assertEquals;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

/** T014. */
public class JsonMiniTest {

    @Test
    public void emptyMap() {
        assertEquals("{}", JsonMini.write(new LinkedHashMap<>()));
        assertEquals(0, JsonMini.read("{}").size());
        assertEquals(0, JsonMini.read(" { } ").size());
    }

    @Test
    public void writesInInsertionOrder() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("cqi", "DEVICE_DID_NOT_REPORT");
        m.put("reel_url", "NOT_COLLECTABLE_NON_ROOT");
        assertEquals("{\"cqi\":\"DEVICE_DID_NOT_REPORT\",\"reel_url\":\"NOT_COLLECTABLE_NON_ROOT\"}",
                JsonMini.write(m));
    }

    @Test
    public void escapingRoundTrip() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("a\"b", "line1\nline2\t\\end");
        m.put("ctl", "\u0001");
        String json = JsonMini.write(m);
        assertEquals(m, JsonMini.read(json));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMalformed() {
        JsonMini.read("{\"a\":\"b\"");
    }
}
