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
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

import org.apache.commons.io.output.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import lombok.experimental.ExtensionMethod;

import jcompute.util.io.IntMarshaller;

@ExtensionMethod(IntUtils.class)
class IntUtilsTest {

    @Test
    void packing() throws IOException {
        var marshaller = new IntMarshaller(1);

        for(int v : IntUtils.samples()) {

            try(var bos = new ByteArrayOutputStream(4)) {
                marshaller.write(v, bos);
                bos.flush();
                var byteArray = bos.toByteArray();

                assertEquals(v, IntUtils.pack(
                        ShortUtils.pack(byteArray[0], byteArray[1]),
                        ShortUtils.pack(byteArray[2], byteArray[3])));
            }
        }
    }

    /// instead of consuming the entire stream, should exit once allEqual holds no longer true after 11 numbers generated
    @Test
    void earlyExit() {

        final class LimitedIntSupplier implements IntSupplier {
            final int limit = 10;
            int acc = 0;
            int callCount = 0;
            @Override public int getAsInt() {
                this.callCount++;
                if(acc==limit) return 0;
                return acc++;
            }
        }

        var limitedIntSupplier = new LimitedIntSupplier();
        IntStream.generate(limitedIntSupplier)
            .limit(100)
            .mapAdjacent((a, b)->b-a)
            .allEqual();

        assertEquals(11, limitedIntSupplier.callCount);
    }

    /// https://www.youtube.com/watch?v=UjEyLb_A3SY
    record IntegerProgression(int[] numbers) {
        public boolean test() {
            return IntStream.of(numbers.nullToEmpty())
                    .sorted()
                    .mapAdjacent((a, b) -> a-b)
                    .allEqual();
        }
    }

    @Test
    void integerProgression() {
        assertTrue(new IntegerProgression(null).test());
        assertTrue(new IntegerProgression(new int[] {}).test());
        assertTrue(new IntegerProgression(new int[] {1}).test());
        assertTrue(new IntegerProgression(new int[] {1, 2}).test());
        assertTrue(new IntegerProgression(new int[] {1, 3, 2}).test());
        assertTrue(new IntegerProgression(new int[] {3, 1, 7, 9, 5}).test());
        assertFalse(new IntegerProgression(new int[] {1, 4, 2}).test());
        assertFalse(new IntegerProgression(new int[] {3, 1, 7, 9, 6}).test());
    }

    // -- RANGE

    @Test
    void rangeIsAlwaysOrdered() {
        assertEquals(new IntUtils.IntRange(3, 7), new IntUtils.IntRange(7, 3));
        assertEquals(new IntUtils.IntRange(3, 7), new IntUtils.IntRange(3, 7));
    }

    @Test
    void intersectSharesAnElement() {
        final var a = new IntUtils.IntRange(0, 10);
        assertTrue(a.intersect(new IntUtils.IntRange(5, 15)));
        assertTrue(a.intersect(new IntUtils.IntRange(0, 0)));   // point inside
        assertTrue(a.intersect(new IntUtils.IntRange(0, 10)));  // identical
        assertTrue(a.intersect(new IntUtils.IntRange(-5, 5)));   // left overlap
        assertTrue(a.intersect(new IntUtils.IntRange(5, 20)));   // right overlap
        assertFalse(a.intersect(new IntUtils.IntRange(11, 20))); // disjoint, right
        assertFalse(a.intersect(new IntUtils.IntRange(-20, -1)));// disjoint, left
    }

    @Test
    void isAdjacentToMeansContiguousNotGapOfOne() {
        // "adjacent" means the ranges are contiguous: no element lies between them.
        // A gap of one element is NOT adjacent.
        final var a = new IntUtils.IntRange(0, 10);
        assertTrue(a.isAdjacentTo(new IntUtils.IntRange(11, 20)));  // adjacent: 10 then 11
        assertTrue(a.isAdjacentTo(new IntUtils.IntRange(-1, -1)));  // adjacent: -1 then 0
        assertTrue(a.isAdjacentTo(new IntUtils.IntRange(-2, -1)));  // adjacent: -1 then 0
        assertFalse(a.isAdjacentTo(new IntUtils.IntRange(12, 20))); // element 11 lies between: not adjacent
        assertFalse(a.isAdjacentTo(new IntUtils.IntRange(-3, -2))); // element -2 lies between: not adjacent
        assertTrue(a.isAdjacentTo(a)); // a range is adjacent to itself
    }

    @Test
    void joinMergesOverlappingOrAdjacentRanges() {
        final var a = new IntUtils.IntRange(0, 10);
        assertEquals(Optional.of(new IntUtils.IntRange(0, 15)), a.join(new IntUtils.IntRange(5, 15)));
        assertEquals(Optional.of(new IntUtils.IntRange(0, 20)), a.join(new IntUtils.IntRange(11, 20))); // adjacent
        assertEquals(Optional.of(new IntUtils.IntRange(-5, 10)), a.join(new IntUtils.IntRange(-5, 5)));
        assertEquals(Optional.of(new IntUtils.IntRange(0, 10)), a.join(a));
        assertTrue(a.join(new IntUtils.IntRange(12, 20)).isEmpty()); // element 11 lies between: not joinable
        assertEquals(Optional.of(new IntUtils.IntRange(-20, 10)), a.join(new IntUtils.IntRange(-20, -1))); // -1 and 0 are adjacent
    }

    @Test
    void joinIsSymmetric() {
        final var a = new IntUtils.IntRange(0, 10);
        final var b = new IntUtils.IntRange(5, 15);
        assertEquals(a.join(b), b.join(a));
    }

    @Test
    void rangeExtremeValuesDoNotOverflow() {
        // IntRange.isAdjacentTo promotes to long (+1L), so Integer.MAX_VALUE is safe
        final var max = new IntUtils.IntRange(Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertTrue(max.isAdjacentTo(max));
        assertEquals(Optional.of(max), max.join(max));
        assertTrue(max.intersect(max));
        // a range ending at MAX_VALUE is adjacent to one starting at MAX_VALUE
        assertTrue(new IntUtils.IntRange(0, Integer.MAX_VALUE)
                .isAdjacentTo(new IntUtils.IntRange(Integer.MAX_VALUE, 10)));
    }

}
