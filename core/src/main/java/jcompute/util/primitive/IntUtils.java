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
import java.util.function.IntBinaryOperator;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Gatherer;
import java.util.stream.Gatherer.Downstream;
import java.util.stream.Gatherer.Integrator;
import java.util.stream.IntStream;

import lombok.experimental.UtilityClass;

@UtilityClass
public class IntUtils {

	/**
	 * An inclusive range of {@code int} values; always ordered, so a reversed
	 * pair of bounds is swapped by the compact constructor.
	 */
	public record IntRange(
			int startInclusive,
			int endInclusive) {

		public IntRange {
			if(startInclusive > endInclusive) {
				var newEnd = startInclusive;
				startInclusive = endInclusive;
				endInclusive = newEnd;
			}
		}

		public IntStream stream() {
			return IntStream.rangeClosed(startInclusive, endInclusive);
		}

		public boolean contains(final int value) {
			if(value<startInclusive) return false;
			if(value>endInclusive) return false;
			return true;
		}

		public IntRange shift(final int amount) {
            return new IntRange(
                    Math.addExact(this.startInclusive, amount),
                    Math.addExact(this.endInclusive, amount));
        }

        /**
         * @return true if the two ranges share at least one value
         */
        public boolean intersect(final IntRange other) {
            int a = this.startInclusive;
            int b = this.endInclusive;
            int c = other.startInclusive;
            int d = other.endInclusive;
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
        public boolean isAdjacentTo(final IntRange other) {
            int a = this.startInclusive;
            int b = this.endInclusive;
            int c = other.startInclusive;
            int d = other.endInclusive;
            return a <= d + 1L
                    && c <= b + 1L;
        }

        /**
         * Merges two ranges into the range spanning both.
         * @return the union, when the ranges are {@link #isAdjacentTo adjacent};
         *         empty when a value lies between them
         */
        public Optional<IntRange> join(final IntRange other) {
            return isAdjacentTo(other)
                ? Optional.of(new IntRange(
                        Math.min(this.startInclusive, other.startInclusive),
                        Math.max(this.endInclusive, other.endInclusive)))
                : Optional.empty();
        }

	}

    // -- ARITHEMTIC

    /// non-negative remainder of x divided by modulus
    public int euclidianMod(final int x, final int modulus) {
        assertGreaterThanZero(modulus, ()->"modulus must be greater than zero");
        int result = x % modulus;
        if (result < 0) {
            result += modulus;
        }
        return result;
    }

    // -- PACKING

    public int pack(final short mostSignificant, final short leastSignificant) {
        return ((mostSignificant & 0xffff)<<16)
                | (leastSignificant & 0xffff);
    }

    // -- ARRAY

    public boolean isEmpty(final int[] array) {
        return array==null
                || array.length == 0;
    }

    public int size(final int[] array) {
        return array==null
                ? 0
                : array.length;
    }

    public int[] nullToEmpty(final int[] array) {
        return array!=null
                ? array
                : new int[0];
    }

    public boolean allEqual(final int[] array) {
        if(size(array)<2) return true;
        int firstElement = array[0];
        for (int number : array) {
            if (number != firstElement)
                return false; // found a different number
        }
        return true; // all numbers are the same
    }

    // -- STREAM

    public boolean allEqual(final IntStream stream) {
        return stream
                .allMatch(new AllEqualIntPredicate());
    }

    public IntStream mapAdjacent(final IntStream stream, final IntBinaryOperator mapper) {
        if(stream.isParallel())
            throw new IllegalArgumentException("adjacency is only well defined for a sequential stream");

        return stream
                .boxed()
                .gather(mapAdjacent(mapper))
                .mapToInt(Integer::intValue);
    }

    // -- ASSERT


    public int assertNonNegative(final int value, final Supplier<String> msgSupplier) {
        if(value<0)
            throw new IllegalArgumentException(msgSupplier.get());
        return value;
    }

    public int assertGreaterThanZero(final int value, final Supplier<String> msgSupplier) {
        if(value<1)
            throw new IllegalArgumentException(msgSupplier.get());
        return value;
    }

    // -- HELPER

    private static Gatherer<Integer, ?, Integer> mapAdjacent(final IntBinaryOperator mapper) {
        class SlidingWindow {
            int latest;
            boolean first = true;

            boolean integrate(final Integer element, final Downstream<? super Integer> downstream) {
                if(first) {
                    this.latest = element;
                    this.first = false;
                    return true;
                }
                var res = downstream.push(mapper.applyAsInt(latest, element));
                this.latest = element;
                return res;
            }
        }
        return Gatherer.<Integer, SlidingWindow, Integer>ofSequential(
                SlidingWindow::new, // Initializer
                Integrator.<SlidingWindow, Integer, Integer>ofGreedy(SlidingWindow::integrate));
    }

    private static final class AllEqualIntPredicate
    implements IntPredicate {
        boolean initialized = false;
        int first = 0;
        @Override
        public boolean test(final int value) {
            if(!initialized) {
                this.first = value;
                this.initialized = true;
                return true;
            }
            return value == first;
        }
    }

    // JUnit
    public int[] samples() {
        return new int[] {
                Integer.MIN_VALUE,
                -1_623_456_789,
                -1,
                0,
                1,
                1_623_456_789,
                Integer.MAX_VALUE,
        };
    }

    public static String toString(final int[] v) {
        return v==null || v.length == 0
                ? "{}"
                : IntStream.of(v).mapToObj(e->""+e).collect(Collectors.joining(", "));
    }

}
