package com.gtnewhorizon.gtnhlib.test.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;
import net.minecraft.nbt.NBTTagString;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gtnewhorizon.gtnhlib.util.NBTJson;

class NBTJsonTest {

    private static NBTTagCompound parse(String json) {
        return (NBTTagCompound) NBTJson.toNbt((JsonObject) new JsonParser().parse(json));
    }

    private static NBTBase roundTrip(NBTBase value) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("value", value);
        return parse(NBTJson.toJson(tag)).getTag("value");
    }

    @ParameterizedTest
    @ValueSource(
            strings = { "0", "5", "-5", "2147483647", "2147483648", "3000000000", "-3000000000", "999999999999",
                    "1000000000000", "123456789012345678901234567890", "1.5", "300B", "99999S", "Bob's Team", "" })
    void stringsStayStrings(String value) {
        assertEquals(new NBTTagString(value), roundTrip(new NBTTagString(value)));
    }

    @Test
    void numbersKeepTheirType() {
        assertEquals(new NBTTagInt(5), roundTrip(new NBTTagInt(5)));
        assertEquals(new NBTTagInt(Integer.MIN_VALUE), roundTrip(new NBTTagInt(Integer.MIN_VALUE)));
        assertEquals(new NBTTagByte((byte) -5), roundTrip(new NBTTagByte((byte) -5)));
        assertEquals(new NBTTagShort((short) 300), roundTrip(new NBTTagShort((short) 300)));
        assertEquals(new NBTTagLong(Long.MAX_VALUE), roundTrip(new NBTTagLong(Long.MAX_VALUE)));
        assertEquals(new NBTTagFloat(1.5F), roundTrip(new NBTTagFloat(1.5F)));
        assertEquals(new NBTTagDouble(1.5E10), roundTrip(new NBTTagDouble(1.5E10)));
    }

    @Test
    void listsOfNumericStringsStayStringLists() {
        NBTTagList list = new NBTTagList();
        list.appendTag(new NBTTagString("1"));
        list.appendTag(new NBTTagString("3000000000"));
        assertEquals(list, roundTrip(list));
    }

    @Test
    void suffixedNumericStringsAndSpecialFloatsRoundTrip() {
        for (String value : new String[] { "5B", "1S", "1L", "1F", "1D", "NaNF", "InfinityD", "-InfinityF" }) {
            assertEquals(new NBTTagString(value), roundTrip(new NBTTagString(value)));
        }
        NBTTagFloat nan = (NBTTagFloat) roundTrip(new NBTTagFloat(Float.NaN));
        assertTrue(Float.isNaN(nan.func_150288_h()));
        assertEquals(new NBTTagDouble(Double.POSITIVE_INFINITY), roundTrip(new NBTTagDouble(Double.POSITIVE_INFINITY)));
        assertEquals(new NBTTagFloat(Float.NEGATIVE_INFINITY), roundTrip(new NBTTagFloat(Float.NEGATIVE_INFINITY)));
        assertEquals(new NBTTagDouble(1000D), parse("{\"value\": 1e3}").getTag("value"));
        assertEquals(new NBTTagString("1e3"), parse("{\"value\": \"1e3\"}").getTag("value"));
    }

    @Test
    void reservedObjectsAreEscapedAndUnknownTypesAreNotLoaded() {
        NBTTagCompound reserved = new NBTTagCompound();
        reserved.setString("__custom_type", NBTTagString.class.getName());
        reserved.setString("value", "5B");
        assertEquals(reserved, roundTrip(reserved));
        NBTTagCompound emptyMarker = new NBTTagCompound();
        emptyMarker.setString("__custom_type", NBTTagList.class.getName());
        assertEquals(emptyMarker, roundTrip(emptyMarker));
        assertEquals(new NBTTagList(), roundTrip(new NBTTagList()));
        assertEquals(new NBTTagByteArray(new byte[0]), roundTrip(new NBTTagByteArray(new byte[0])));
        assertEquals(new NBTTagIntArray(new int[0]), roundTrip(new NBTTagIntArray(new int[0])));

        JsonObject unknown = new JsonObject();
        unknown.addProperty("__custom_type", ConstructorProbe.class.getName());
        JsonObject root = new JsonObject();
        root.add("value", unknown);
        NBTTagCompound parsed = (NBTTagCompound) NBTJson.toNbt(root);
        assertInstanceOf(NBTTagCompound.class, parsed.getTag("value"));
        assertFalse(ConstructorProbe.constructed.get());
        assertTrue(((NBTTagCompound) parsed.getTag("value")).hasKey("__custom_type"));
    }

    public static final class ConstructorProbe {

        static final AtomicBoolean constructed = new AtomicBoolean();

        public ConstructorProbe() {
            constructed.set(true);
        }
    }

    @Test
    void bareNumbersTooBigForAnIntBecomeStrings() {
        assertEquals(new NBTTagInt(5), parse("{\"value\": 5}").getTag("value"));
        assertEquals(new NBTTagDouble(1.5), parse("{\"value\": 1.5}").getTag("value"));
        assertEquals(new NBTTagString("3000000000"), parse("{\"value\": 3000000000}").getTag("value"));
    }
}
