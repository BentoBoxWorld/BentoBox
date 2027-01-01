package world.bentobox.bentobox.api.metadata;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * @author tastybento
 *
 */
class MetaDataValueTest {

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asInt()}.
     */
    @Test
    void testAsInt() {
        MetaDataValue mdv = new MetaDataValue(123);
        assertEquals(123, mdv.asInt());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asFloat()}.
     */
    @Test
    void testAsFloat() {
        MetaDataValue mdv = new MetaDataValue(123.34F);
        assertEquals(123.34F, mdv.asFloat(), 0F);
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asDouble()}.
     */
    @Test
    void testAsDouble() {
        MetaDataValue mdv = new MetaDataValue(123.3444D);
        assertEquals(123.3444D, mdv.asDouble(), 0D);
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asLong()}.
     */
    @Test
    void testAsLong() {
        MetaDataValue mdv = new MetaDataValue(123456L);
        assertEquals(123456L, mdv.asLong());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asShort()}.
     */
    @Test
    void testAsShort() {
        MetaDataValue mdv = new MetaDataValue((short)12);
        assertEquals((short)12, mdv.asShort());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asByte()}.
     */
    @Test
    void testAsByte() {
        MetaDataValue mdv = new MetaDataValue((byte)12);
        assertEquals((byte)12, mdv.asByte());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asBoolean()}.
     */
    @Test
    void testAsBoolean() {
        MetaDataValue mdv = new MetaDataValue(false);
        assertFalse(mdv.asBoolean());
        mdv = new MetaDataValue(true);
        assertTrue(mdv.asBoolean());
    }

    /**
     * Test method for {@link world.bentobox.bentobox.api.metadata.MetaDataValue#asString()}.
     */
    @Test
    void testAsString() {
        MetaDataValue mdv = new MetaDataValue("a string");
        assertEquals("a string", mdv.asString());
    }

    /**
     * Values are equal only if both the type and the value match.
     */
    @Test
    void testEqualsAndHashCode() {
        assertEquals(new MetaDataValue("a"), new MetaDataValue("a"));
        assertEquals(new MetaDataValue("a").hashCode(), new MetaDataValue("a").hashCode());
        assertNotEquals(new MetaDataValue("a"), new MetaDataValue("b"));
        assertNotEquals(new MetaDataValue(1), new MetaDataValue(1L));
        assertNotEquals(new MetaDataValue(true), new MetaDataValue(false));
    }
}
