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

import java.util.concurrent.atomic.LongAdder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jcompute.combinatorics.base.Combinations;
import jcompute.combinatorics.product.IndexSpace.Concurrency;
import jcompute.combinatorics.product.IndexSpace.IndexOrder;
import jcompute.combinatorics.product.IndexSpace.Visiting;
import jcompute.combinatorics.product.IndexSpaceN;
import jcompute.core.util.function.MultiIntConsumer;
import jcompute.core.util.function.MultiIntPredicate;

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

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void legacy(final Scenario scenario) {
        var adder = new LongAdder();
        var space = new IndexSpaceN(64, 64, 64, 64, 64);
        space.forEach(new Visiting(IndexOrder.ASCENDING,
                scenario == Scenario.PAR ? Concurrency.PARALLEL : Concurrency.SEQUENTIAL),
                v->adder.add(hash(v)));
        assertEquals(1697418420768L, adder.longValue());
    }

    @ParameterizedTest
    @EnumSource(Scenario.class)
    void legacy_filtered(final Scenario scenario) {
        var adder = new LongAdder();
        var space = new IndexSpaceN(64, 64, 64, 64, 64);
        space.forEach(new Visiting(IndexOrder.ASCENDING,
                scenario == Scenario.PAR ?  Concurrency.PARALLEL : Concurrency.SEQUENTIAL),
                v->switch (v.length) {
                    case 3 -> (v[2]&1)==1;
                    default -> true;
                },
                v->adder.add(hash(v)));
        assertEquals(848739766464L, adder.longValue());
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
