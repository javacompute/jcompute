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

import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import lombok.experimental.UtilityClass;

@UtilityClass
public class LongUtils {

    /**
     * An inclusive range of {@code long} values; always ordered, so a reversed
     * pair of bounds is swapped by the compact constructor.
     */
    public record LongRange(
            long startInclusive,
            long endInclusive) {

        public LongRange {
            if(startInclusive > endInclusive) {
                var newEnd = startInclusive;
                startInclusive = endInclusive;
                endInclusive = newEnd;
            }
        }

        public LongStream stream() {
            return LongStream.rangeClosed(startInclusive, endInclusive);
        }

        public boolean contains(final long value) {
            if(value<startInclusive) return false;
            if(value>endInclusive) return false;
            return true;
        }

        public LongRange shift(final long amount) {
            return new LongRange(
                    Math.addExact(this.startInclusive, amount),
                    Math.addExact(this.endInclusive, amount));
        }

        /**
         * @return true if the two ranges share at least one value
         */
        public boolean intersect(final LongRange other) {
            long a = this.startInclusive;
            long b = this.endInclusive;
            long c = other.startInclusive;
            long d = other.endInclusive;
            return a <= d && c <= b;
        }

        /**
         * Two ranges are adjacent when they are contiguous: no value lies
         * between them, so their union is a single unbroken range.
         * <p>
         * Adjacency is stricter than a gap of one value. {@code [0,10]} and
         * {@code [11,20]} are adjacent; {@code [0,10]} and {@code [12,20]} are
         * not, because {@code 11} lies between them. Overlapping ranges are
         * also adjacent, so a range is always adjacent to itself.
         * @return true if the two ranges are contiguous or overlap
         */
        public boolean isAdjacentTo(final LongRange other) {
            long a = this.startInclusive;
            long b = this.endInclusive;
            long c = other.startInclusive;
            long d = other.endInclusive;
            // guard against d+1 / b+1 overflowing when an end is Long.MAX_VALUE:
            // the wrap would turn adjacency into a false "disjoint".
            return (d == Long.MAX_VALUE || a <= d + 1L)
                    && (b == Long.MAX_VALUE || c <= b + 1L);
        }

        /**
         * Merges two ranges into the range spanning both.
         * @return the union, when the ranges are {@link #isAdjacentTo adjacent};
         *         empty when a value lies between them
         */
        public Optional<LongRange> join(final LongRange other) {
            return isAdjacentTo(other)
                ? Optional.of(new LongRange(
                        Math.min(this.startInclusive, other.startInclusive),
                        Math.max(this.endInclusive, other.endInclusive)))
                : Optional.empty();
        }

    }

    // -- PACKING

    public long pack(final int mostSignificant, final int leastSignificant) {
        return ((mostSignificant & 0xffff_ffffL)<<32)
                | (leastSignificant & 0xffff_ffffL);
    }

    // -- PICKING

    public long[] pickByIndex(final long[] source, final int[] indices) {
        final var v = new long[indices.length];
        int i = 0;
        for(int index : indices) {
            v[i++] = source[index];
        }
        return v;
    }

    // -- BITS

    public int nextSetBit(final long word, final int fromIndex) {
        return word == 0L
            ? 64
            : Long.numberOfTrailingZeros(word & (0xffffffffffffffffL << fromIndex));
    }

    // JUnit
    public long[] samples() {
        return new long[] {
                Long.MIN_VALUE,
                -4_123_456_789_012_345_678L,
                -1L,
                0L,
                1L,
                4_123_456_789_012_345_678L,
                Long.MAX_VALUE,
        };
    }

    public static String toString(final long[] v) {
        return v==null || v.length == 0
                ? "{}"
                : LongStream.of(v).mapToObj(e->""+e).collect(Collectors.joining(", "));
    }

}
