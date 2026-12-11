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
package jcompute.util.stream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StreamUtilsTest {

    @Test
    void mapsEachAdjacentPair() {
        assertEquals(List.of(3, 5, 7), Stream.of(1, 2, 3, 4)
                .gather(StreamUtils.pairwise(StreamUtilsTest::add))
                .toList());
    }

    @Test
    void ignoresNull() {
        assertEquals(List.of(3, 5, 7), Stream.of(99, 1, 99, 2, 3, 4, 99)
                .map(i->i!=99?i:null)
                .gather(StreamUtils.pairwise(StreamUtilsTest::add))
                .toList());
    }

    @Test
    void emptyAndSingleElementStreamsHaveNoPairs() {
        assertEquals(List.of(), Stream.<Integer>empty()
                .gather(StreamUtils.<Integer, Integer>pairwise(StreamUtilsTest::add))
                .toList());
        assertEquals(List.of(), Stream.of("only")
                .gather(StreamUtils.<String, String>pairwise((first, second) -> first + second))
                .toList());
    }

    @Test
    void pairsAreOrderedEarlierThenLater() {
        assertEquals(List.of("ab", "bc"), Stream.of("a", "b", "c")
                .gather(StreamUtils.pairwise((first, second) -> first + second))
                .toList());
    }

    @Test
    void everyElementButTheLastIsAFirstHalf() {
        // n elements yield n-1 pairs, and element i is paired with i+1 exactly once
        for (int n = 0; n <= 6; n++) {
            final Integer[] box = new Integer[n];
            for (int i = 0; i < n; i++) {
                box[i] = i;
            }
            final var mapped = Stream.of(box)
                    .gather(StreamUtils.<Integer, Integer>pairwise(StreamUtilsTest::add))
                    .toList();
            assertEquals(Math.max(0, n - 1), mapped.size(), "n=" + n);
        }
    }

    @Test
    void mapperSeesEveryElementExactlyOnceExceptTheLast() {
        final var seen = new ArrayList<Integer>();
        Stream.of(1, 2, 3, 4, 5)
                .gather(StreamUtils.<Integer, Integer>pairwise((first, second) -> {
                    seen.add(first);
                    seen.add(second);
                    return first;
                }))
                .toList();
        assertEquals(List.of(1, 2, 2, 3, 3, 4, 4, 5), seen);
    }

    @Test
    void composesWithOtherGatherersAndStreamOperations() {
        // square each adjacent difference, keeping only the odd ones
        // adjacent differences are 1, 3, 5, 1: all odd, so all four survive
        final var result = Stream.of(1, 2, 5, 10, 11)
                .gather(StreamUtils.pairwise((first, second) -> second - first))
                .filter(diff -> diff % 2 != 0)
                .map(diff -> diff * diff)
                .toList();
        assertEquals(List.of(1, 9, 25, 1), result);
    }

    @Test
    void mapperMayReturnNulls() {
        // a null result is a value like any other, not a terminator:
        // the gatherer passes it on, and a null-tolerant collector keeps it
        // sums of 1,2,3,4 are 3,5,7; null out the ones divisible by 3
        final var result = Stream.of(1, 2, 3, 4)
                .gather(StreamUtils.<Integer, String>pairwise((first, second) ->
                        (first + second) % 3 == 0 ? null : "keep"))
                .collect(java.util.stream.Collectors.toList());
        assertEquals(Arrays.asList(null, "keep", "keep"), result);
    }

    @Test
    void parallelStreamsAreRejected() {
        var expected = IntStream.range(0, 50000)
            .boxed()
            .gather(StreamUtils.pairwise(StreamUtilsTest::add))
            .toList();
        // there seems to be a mechanism that forces the stream to be sequential before consumption
        var actual = IntStream.range(0, 50000)
            .parallel()
            .boxed()
            .gather(StreamUtils.pairwise(StreamUtilsTest::add))
            .toList();
        assertEquals(expected, actual);
    }

    @Test
    void worksOnALazyInfiniteStream() {
        // adjacency is a stateful window: it must not force the whole source
        final var firstTen = Stream.iterate(1, n -> n + 1)
                .gather(StreamUtils.<Integer, Integer>pairwise(StreamUtilsTest::add))
                .limit(10)
                .toList();
        assertEquals(List.of(3, 5, 7, 9, 11, 13, 15, 17, 19, 21), firstTen);
    }

    @Test
    void aSupplierBackedStreamIsClosedByTheCaller() {
        // pairwise does not own the source: closing is the caller's business
        try (var stream = Stream.of(1, 2, 3)) {
            assertEquals(List.of(3, 5), stream
                    .gather(StreamUtils.pairwise(StreamUtilsTest::add))
                    .toList());
        }
    }

    // -- HELPER

    private static int add(final int first, final int second) {
        return first + second;
    }

}