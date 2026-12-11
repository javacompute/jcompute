/*
 *  Licensed to the Apache Software Foundation (ASF) under one
 *  or more contributor license agreements.  See the NOTICE file
 *  distributed with this work for additional information
 *  regarding copyright ownership.  The ASF licenses this file
 *  to you under the Apache License, Version 2.0 (the
 *  "License"); you may not use this file except in compliance
 *  with the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied.  See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package jcompute.util.primitive;

import java.io.IOException;

import org.apache.commons.io.output.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import jcompute.util.io.LongMarshaller;

class LongUtilsTest {

    @Test
    void packing() throws IOException {
        var marshaller = new LongMarshaller(1);

        for(long v : LongUtils.samples()) {

            try(var bos = new ByteArrayOutputStream(8)) {
                marshaller.write(v, bos);
                bos.flush();
                var byteArray = bos.toByteArray();

                assertEquals(v, LongUtils.pack(
                        IntUtils.pack(
                                ShortUtils.pack(byteArray[0], byteArray[1]),
                                ShortUtils.pack(byteArray[2], byteArray[3])),
                        IntUtils.pack(
                                ShortUtils.pack(byteArray[4], byteArray[5]),
                                ShortUtils.pack(byteArray[6], byteArray[7]))));
            }
        }
    }

    // -- RANGE

    @Test
    void rangeIsAlwaysOrdered() {
        assertEquals(new LongUtils.LongRange(3, 7), new LongUtils.LongRange(7, 3));
        assertEquals(new LongUtils.LongRange(3, 7), new LongUtils.LongRange(3, 7));
    }

    @Test
    void intersectSharesAnElement() {
        final var a = new LongUtils.LongRange(0, 10);
        assertTrue(a.intersect(new LongUtils.LongRange(5, 15)));
        assertTrue(a.intersect(new LongUtils.LongRange(0, 0)));   // point inside
        assertTrue(a.intersect(new LongUtils.LongRange(0, 10)));  // identical
        assertTrue(a.intersect(new LongUtils.LongRange(-5, 5)));   // left overlap
        assertTrue(a.intersect(new LongUtils.LongRange(5, 20)));   // right overlap
        assertFalse(a.intersect(new LongUtils.LongRange(11, 20))); // disjoint, right
        assertFalse(a.intersect(new LongUtils.LongRange(-20, -1)));// disjoint, left
    }

    @Test
    void isAdjacentToMeansContiguousNotGapOfOne() {
        // "adjacent" means the ranges are contiguous: no element lies between them.
        // A gap of one element is NOT adjacent.
        final var a = new LongUtils.LongRange(0, 10);
        assertTrue(a.isAdjacentTo(new LongUtils.LongRange(11, 20)));  // adjacent: 10 then 11
        assertTrue(a.isAdjacentTo(new LongUtils.LongRange(-1, -1)));  // adjacent: -1 then 0
        assertTrue(a.isAdjacentTo(new LongUtils.LongRange(-2, -1)));  // adjacent: -1 then 0
        assertFalse(a.isAdjacentTo(new LongUtils.LongRange(12, 20))); // element 11 lies between: not adjacent
        assertFalse(a.isAdjacentTo(new LongUtils.LongRange(-3, -2))); // element -2 lies between: not adjacent
        assertTrue(a.isAdjacentTo(a)); // a range is adjacent to itself
    }

    @Test
    void joinMergesOverlappingOrAdjacentRanges() {
        final var a = new LongUtils.LongRange(0, 10);
        assertEquals(Optional.of(new LongUtils.LongRange(0, 15)), a.join(new LongUtils.LongRange(5, 15)));
        assertEquals(Optional.of(new LongUtils.LongRange(0, 20)), a.join(new LongUtils.LongRange(11, 20))); // adjacent
        assertEquals(Optional.of(new LongUtils.LongRange(-5, 10)), a.join(new LongUtils.LongRange(-5, 5)));
        assertEquals(Optional.of(new LongUtils.LongRange(0, 10)), a.join(a));
        assertTrue(a.join(new LongUtils.LongRange(12, 20)).isEmpty()); // element 11 lies between: not joinable
        assertEquals(Optional.of(new LongUtils.LongRange(-20, 10)), a.join(new LongUtils.LongRange(-20, -1))); // -1 and 0 are adjacent
    }

    @Test
    void joinIsSymmetric() {
        final var a = new LongUtils.LongRange(0, 10);
        final var b = new LongUtils.LongRange(5, 15);
        assertEquals(a.join(b), b.join(a));
    }

    @Test
    void rangeExtremeValuesDoNotOverflow() {
        // LongRange.isAdjacentTo guards the +1L wrap at Long.MAX_VALUE
        final var max = new LongUtils.LongRange(Long.MAX_VALUE, Long.MAX_VALUE);
        assertTrue(max.isAdjacentTo(max));
        assertEquals(Optional.of(max), max.join(max));
        assertTrue(max.intersect(max));
        // a range ending at MAX_VALUE is adjacent to one starting at MAX_VALUE
        assertTrue(new LongUtils.LongRange(0, Long.MAX_VALUE)
                .isAdjacentTo(new LongUtils.LongRange(Long.MAX_VALUE, 10)));
        // and at the low end
        final var min = new LongUtils.LongRange(Long.MIN_VALUE, Long.MIN_VALUE);
        assertTrue(min.isAdjacentTo(min));
        assertEquals(Optional.of(min), min.join(min));
    }

}
