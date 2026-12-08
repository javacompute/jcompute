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
package jcompute.combinatorics.tuples;

import java.util.List;
import java.util.concurrent.atomic.LongAdder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jcompute.combinatorics.CombinationSpace;
import jcompute.combinatorics.Combinations;
import jcompute.util.function.MultiIntConsumer;
import jcompute.util.function.MultiIntPredicate;

class CombinationSpaceTest {

    @Test
    void cardinality() {
        assertEquals(0L, new CombinationSpace(8, 0).cardinality().longValueExact());
        assertEquals(8L, new CombinationSpace(8, 1).cardinality().longValueExact());
        assertEquals(7L*4L, new CombinationSpace(8, 2).cardinality().longValueExact());
        assertEquals(Combinations.binomialAsLongValueExact(8, 8), new CombinationSpace(8, 8).cardinality().longValueExact());
        assertEquals(7624512L, new CombinationSpace(64, 5).cardinality().longValueExact());
    }

    enum Scenario {
        SEQ {
            @Override void forEach(final CombinationSpace space, final MultiIntConsumer intConsumer) {
                space.forEach(intConsumer);
            }
            @Override void forEach(final CombinationSpace space, final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer) {
                space.forEach(branchFilter, intConsumer);
            }
        },
        PAR {
            @Override void forEach(final CombinationSpace space, final MultiIntConsumer intConsumer) {
                space.forEachParallel(intConsumer);
            }
            @Override void forEach(final CombinationSpace space, final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer) {
                space.forEachParallel(branchFilter, intConsumer);
            }
        };
        abstract void forEach(final CombinationSpace space, final MultiIntConsumer intConsumer);
        abstract void forEach(final CombinationSpace space, final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer);
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void _8chose1(final Scenario scenario) {
        var adderRef = new LongAdder();
        for(int i=0;i<8;++i) {
            adderRef.add(hash(i));
        }
        var adder = new LongAdder();
        scenario.forEach(new CombinationSpace(8, 1), v->adder.add(hash(v)));
        assertEquals(adderRef.longValue(), adder.longValue());
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void _8chose2(final Scenario scenario) {
        var cardRef = new LongAdder();
        var adderRef = new LongAdder();
        for(int i=0;i<7;++i) {
            for(int j=i+1;j<8;++j) {
                adderRef.add(hash(i, j));
                cardRef.increment();
            }
        }
        var adder = new LongAdder();
        var space = new CombinationSpace(8, 2);
        scenario.forEach(space, v->adder.add(hash(v)));
        assertEquals(space.cardinality().longValueExact(), cardRef.longValue());
        assertEquals(adderRef.longValue(), adder.longValue());
    }
    @ParameterizedTest
    @EnumSource(Scenario.class)
    void _64chose5(final Scenario scenario) {
        var adder = new LongAdder();
        scenario.forEach(new CombinationSpace(64, 5), v->adder.add(hash(v)));
        assertEquals(1697418420768L, adder.longValue());
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void _64chose5_filtered(final Scenario scenario) {
        var adder = new LongAdder();
        scenario.forEach(new CombinationSpace(64, 5), v->v.length==3 ? (v[2]&1)==1 : true, v->adder.add(hash(v)));
        assertEquals(848739766464L, adder.longValue());
    }

    @Test
    void streamSequentialOrder() {
        var space = new CombinationSpace(8, 3);
        var firstFive = space.stream().limit(5).toList();
        var expected = List.of(
            new int[] {0, 1, 2},
            new int[] {0, 1, 3},
            new int[] {0, 1, 4},
            new int[] {0, 1, 5},
            new int[] {0, 1, 6});
        assertEquals(expected.size(), firstFive.size());
        for (int i = 0; i < expected.size(); ++i)
            assertArrayEquals(expected.get(i), firstFive.get(i), "tuple #" + i);
        assertEquals(space.cardinality().longValueExact(), space.stream().count());
    }

    @Test
    void streamElementsAreIndependent() {
        var tuples = new CombinationSpace(8, 3).stream().limit(2).toList();
        tuples.get(0)[0] = -42; // mutating one element must not affect the others
        assertArrayEquals(new int[] {0, 1, 3}, tuples.get(1));
    }

    @Test
    void streamParallelMatchesSequential() {
        var space = new CombinationSpace(32, 4);
        final var seq = new LongAdder();
        space.stream().forEach(v->seq.add(hash(v)));
        final var par = new LongAdder();
        space.streamParallel().forEach(v->par.add(hash(v)));
        assertEquals(space.cardinality().longValueExact(), space.streamParallel().count());
        assertEquals(seq.sum(), par.sum());
    }

    @Test
    void findAny() {
        var found = new CombinationSpace(8, 3).findAny(v->v.length==3 && v[1]==5);
        assertTrue(found.isPresent());
        final int[] t = found.get();
        assertEquals(5, t[1]);
        assertTrue(t[0] < t[1] && t[1] < t[2], "result must be ascending");
    }

    @Test
    void findAnyNone() {
        // maximum possible sum of an 8-choose-3 tuple is 5+6+7=18
        var found = new CombinationSpace(8, 3).findAny(v->v.length==3 && v[0]+v[1]+v[2]>18);
        assertTrue(found.isEmpty());
    }

    int hash(final int...v) {
        return switch (v.length) {
            case 1 -> 100_000 + 10_000*v[0];
            case 2 -> 100_000 + 10_000*v[0] + 1000*v[1];
            case 3 -> 100_000 + 10_000*v[0] + 1000*v[1] + 100*v[2];
            case 4 -> 100_000 + 10_000*v[0] + 1000*v[1] + 100*v[2] + 10*v[3];
            case 5 -> 100_000 + 10_000*v[0] + 1000*v[1] + 100*v[2] + 10*v[3] + v[4];
            default -> throw new IllegalArgumentException("Unexpected value: " + v.length);
        };
    }

}
