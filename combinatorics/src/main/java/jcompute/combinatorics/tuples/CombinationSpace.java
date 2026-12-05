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

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Gatherer;
import java.util.stream.Gatherer.Downstream;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import jcompute.combinatorics.Combinations;
import jcompute.core.util.function.MultiIntConsumer;
import jcompute.core.util.function.MultiIntPredicate;

/// Represents the space of all strictly ascending index tuples of a fixed length drawn from a pool. A tuple is an array `(i0, i1, ..., ik-1)` of length `subsetSize()` with `0 <= i0 < i1 < ... < ik-1 < poolSize`, where `k` is the subset size and `poolSize()` is the number of available elements. The total number of tuples is the binomial coefficient "poolSize choose subsetSize", exposed via `cardinality()`.
///
/// Unlike a Cartesian product (see `jcompute.combinatorics.product.IndexSpace`), every tuple in this space automatically satisfies the ascending constraint, so there is no separate notion of "index order": ascending order is simply how this space works. Sequential operations visit tuples in lexicographic (dictionary) order.
///
/// ## Array safety
/// - `forEach(MultiIntConsumer)` and `forEach(MultiIntPredicate, MultiIntConsumer)` pass a **fresh array per tuple**; consumers may retain it.
/// - The `forEachParallel(...)` methods pass an array that is **reused between invocations within one thread**; consumers must not retain it.
/// - `stream()` and `streamParallel()` emit **fresh arrays**, safe to retain, mutate, or share across threads.
///
/// By convention, a space with `poolSize == 0` or `subsetSize == 0` contains no tuples and reports a cardinality of zero. The class is a value object: two instances with equal components behave identically, and the cardinality computation is memoized per instance via `LazyConstant`.
public value record CombinationSpace(
        int poolSize,
        int subsetSize,
        LazyConstant<BigInteger> cardinalityLazy) {

    /// Creates a new combination space.
    /// - **Parameters**
    ///   - `poolSize`: the number of elements in the pool; must be `>= 0`
    ///   - `subsetSize`: the length of each tuple; must satisfy `0 <= subsetSize <= poolSize`
    /// - **Throws**: `IllegalArgumentException` if any constraint is violated
    public CombinationSpace(
            final int poolSize,
            final int subsetSize) {
        if(poolSize<0)
            throw new IllegalArgumentException("poolSize must not be negative");
        if(subsetSize<0)
            throw new IllegalArgumentException("subsetSize must not be negative");
        if(subsetSize>poolSize)
            throw new IllegalArgumentException("subsetSize must not overflow poolSize");
        this(poolSize, subsetSize, LazyConstant.of(()->
            (poolSize==0 || subsetSize == 0)
                ? BigInteger.ZERO
                : Combinations.binomial(poolSize, subsetSize)));
    }

    /// Returns the number of tuples in this space, i.e. the binomial coefficient "poolSize choose subsetSize" (zero if `poolSize` or `subsetSize` is zero).
    public BigInteger cardinality() {
        return cardinalityLazy.get();
    }

    /// Visits all tuples sequentially in lexicographic order. Each invocation of the consumer receives a fresh array that may be retained.
    public void forEach(final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        switch (subsetSize) {
            case 1 -> {
                for (int i = 0; i < poolSize; i++) {
                    intConsumer.accept(i);
                }
            }
            case 2 -> {
                for (int i = 0; i < poolSize-1; i++) {
                    for (int j = i+1; j < poolSize; j++) {
                        intConsumer.accept(i, j);
                    }
                }
            }
            case 3 -> {
                for (int i = 0; i < poolSize-2; i++) {
                    for (int j = i+1; j < poolSize-1; j++) {
                        for (int k = j+1; k < poolSize; k++) {
                            intConsumer.accept(i, j, k);
                        }
                    }
                }
            }
            case 4 -> {
                for (int i = 0; i < poolSize-3; i++) {
                    for (int j = i+1; j < poolSize-2; j++) {
                        for (int k = j+1; k < poolSize-1; k++) {
                            for (int l = k+1; l < poolSize; l++) {
                                intConsumer.accept(i, j, k, l);
                            }
                        }
                    }
                }
            }
            default -> new Visitor(intConsumer)
                .descend(0, new int[subsetSize], 0, poolSize-subsetSize+1);
        }
    }

    /// Visits all tuples sequentially in lexicographic order with early branch pruning. The filter is tested against every prefix of a candidate tuple (including the complete tuple itself) as it is built; branches whose prefix fails are never expanded. Each invocation of the consumer receives a fresh array that may be retained.
    public void forEach(final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        switch (subsetSize) {
            case 1 -> {
                for (int i = 0; i < poolSize; i++) {
                    if(branchFilter.test(i)) {
                        intConsumer.accept(i);
                    }
                }
            }
            case 2 -> {
                for (int i = 0; i < poolSize-1; i++) {
                    if(branchFilter.test(i)) {
                        for (int j = i+1; j < poolSize; j++) {
                            if(branchFilter.test(i, j)) {
                                intConsumer.accept(i, j);
                            }
                        }
                    }
                }
            }
            case 3 -> {
                for (int i = 0; i < poolSize-2; i++) {
                    if(branchFilter.test(i)) {
                        for (int j = i+1; j < poolSize-1; j++) {
                            if(branchFilter.test(i, j)) {
                                for (int k = j+1; k < poolSize; k++) {
                                    if(branchFilter.test(i, j, k)) {
                                        intConsumer.accept(i, j, k);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            case 4 -> {
                for (int i = 0; i < poolSize-3; i++) {
                    if(branchFilter.test(i)) {
                        for (int j = i+1; j < poolSize-2; j++) {
                            if(branchFilter.test(i, j)) {
                                for (int k = j+1; k < poolSize-1; k++) {
                                    if(branchFilter.test(i, j, k)) {
                                        for (int l = k+1; l < poolSize; l++) {
                                            if(branchFilter.test(i, j, k, l)) {
                                                intConsumer.accept(i, j, k, l);
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            default -> new VisitorFiltered(branchFilter, intConsumer)
                .descend(0, new int[subsetSize], 0, poolSize-subsetSize+1);
        }
    }

    /// Visits all tuples in parallel. The order in which tuples are visited is unspecified. The array passed to the consumer is reused between invocations within one thread and must not be retained.
    public void forEachParallel(final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        switch (subsetSize) {
            case 1 -> IntStream.range(0, poolSize).parallel().forEach(intConsumer::accept);
            default -> new VisitorParallel(intConsumer)
                .descendP(subsetSize, 0, poolSize-subsetSize+1);
        }
    }

    /// Visits all tuples in parallel with early branch pruning. The order in which tuples are visited is unspecified. The array passed to the consumer is reused between invocations within one thread and must not be retained.
    public void forEachParallel(final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        new VisitorParallelFiltered(branchFilter, intConsumer)
            .descendP(subsetSize, 0, poolSize-subsetSize+1);
    }

    /// Returns a sequential `Stream` of all tuples in lexicographic order. Each emitted array is a fresh instance that is safe to retain or mutate. The stream supports short-circuiting terminal operations such as `limit`, `findFirst` and `filter(...)`.
    public Stream<int[]> stream() {
        if(poolSize==0 || subsetSize == 0) return Stream.empty();
        final int endEx = poolSize - subsetSize + 1;
        return IntStream.range(0, endEx)
            .boxed()
            .gather(Gatherer.of(new TupleIntegrator(subsetSize, endEx+1)));
    }

    /// Returns a parallel `Stream` of all tuples. The order in which tuples are emitted is unspecified. Each emitted array is a fresh instance that is safe to retain or mutate; short-circuiting terminal operations stop the production of further tuples.
    public Stream<int[]> streamParallel() {
        if(poolSize==0 || subsetSize == 0) return Stream.empty();
        final int depth1EndEx = poolSize - subsetSize + 2;
        return IntStream.range(0, poolSize - subsetSize + 1)
            .parallel()
            .mapToObj(i -> IntStream.of(i).boxed().gather(Gatherer.of(new TupleIntegrator(subsetSize, depth1EndEx))))
            .flatMap(Function.identity());
    }

    /// Finds any tuple in this space whose complete index array satisfies the given predicate, searching in parallel. If multiple tuples match, which one is returned is unspecified. The predicate receives an array that must not be retained; a matching result is defensively copied before being returned. Returns `Optional.empty()` if no tuple matches or if this space contains no tuples at all.
    public Optional<int[]> findAny(final MultiIntPredicate intPredicate) {
        Objects.requireNonNull(intPredicate);
        if(poolSize==0 || subsetSize == 0) return Optional.empty();
        final var result = new AtomicReference<int[]>();
        IntStream.range(0, poolSize - subsetSize + 1).parallel().forEach(i->{
            if(result.get()!=null) return;
            var acc = new int[subsetSize];
            acc[0]=i;
            new Finder(intPredicate, result).descend(1, acc, i+1, poolSize-subsetSize+2);
        });
        return Optional.ofNullable(result.get());
    }

    // -- HELPER

    /// Sequential visitor for the default (generic) path. Uses a single accumulator and clones at leaf nodes so consumers may retain results.
    private value record Visitor(MultiIntConsumer intConsumer) {
        void descend(final int depth, final int[] acc, final int start, final int endEx) {
            if (depth == acc.length) { // complete tuple
                intConsumer.accept(acc.clone());
                return;
            }
            for(int i=start; i<endEx; i++) {
                acc[depth]=i;
                descend(depth+1, acc, i+1, endEx+1);
            }
        }
    }

    /// Sequential visitor with branch filtering. The accumulator is reused and cloned at leaf nodes for safety.
    private value record VisitorFiltered(MultiIntPredicate branchFilter, MultiIntConsumer intConsumer) {
        void descend(final int depth, final int[] acc, final int start, final int endEx) {
            if (depth == acc.length) { // complete tuple
                intConsumer.accept(acc.clone());
                return;
            }
            for(int i=start; i<endEx; i++) {
                acc[depth]=i;
                if(branchFilter.test(Arrays.copyOf(acc, depth+1))) {
                    descend(depth+1, acc, i+1, endEx+1);
                }
            }
        }
    }

    /// Parallel visitor for the default (generic) path. Each thread owns its own accumulator.
    private value record VisitorParallel(MultiIntConsumer intConsumer) {
        void descendP(final int subsetSize, final int start, final int endEx) {
            IntStream.range(start, endEx).parallel()
                .forEach(i->{
                    var acc = new int[subsetSize];
                    acc[0]=i;
                    descend(1, acc, i+1, endEx+1);
                });
        }
        void descend(final int depth, final int[] acc, final int start, final int endEx) {
            if (depth == acc.length) { // complete tuple
                intConsumer.accept(acc);
                return;
            }
            for(int i=start; i<endEx; i++) {
                acc[depth]=i;
                descend(depth+1, acc, i+1, endEx+1);
            }
        }
    }

    /// Parallel visitor with branch filtering. Each thread owns its own accumulator; results are not cloned.
    private value record VisitorParallelFiltered(MultiIntPredicate branchFilter, MultiIntConsumer intConsumer) {
        void descendP(final int subsetSize, final int start, final int endEx) {
            IntStream.range(start, endEx).parallel()
                .forEach(i->{
                    if(!branchFilter.test(i))
                        return;
                    var acc = new int[subsetSize];
                    acc[0]=i;
                    descend(1, acc, i+1, endEx+1);
                });
        }
        void descend(final int depth, final int[] acc, final int start, final int endEx) {
            if (depth == acc.length) { // complete tuple
                if(!branchFilter.test(acc))
                    return;
                intConsumer.accept(acc);
                return;
            }
            for(int i=start; i<endEx; i++) {
                acc[depth]=i;
                if(!branchFilter.test(Arrays.copyOf(acc, depth+1))) {
                    continue;
                }
                descend(depth+1, acc, i+1, endEx+1);
            }
        }
    }

    /// Stream integrator that expands one fixed first index into all tuples starting with it. Emits fresh arrays and honors downstream termination.
    private record TupleIntegrator(int subsetSize, int depth1EndEx) implements Gatherer.Integrator<Void, Integer, int[]> {
        @Override
        public boolean integrate(final Void state, final Integer i, final Downstream<? super int[]> downstream) {
            final MultiIntPredicate pushCondition = downstream::push;
            final var stop = new AtomicBoolean();
            final var acc = new int[subsetSize];
            acc[0]=i;
            descend(1, acc, i+1, depth1EndEx, pushCondition, stop);
            return !stop.get();
        }

        private void descend(final int depth, final int[] acc, final int start, final int endEx, final MultiIntPredicate pushCondition, final AtomicBoolean stop) {
            if (depth == acc.length) { // complete tuple - emit a fresh copy so stream elements may be retained
                if(!pushCondition.test(acc.clone())) {
                    stop.set(true);
                }
                return;
            }
            for(int i=start; i<endEx && !stop.get(); i++) {
                acc[depth]=i;
                descend(depth+1, acc, i+1, endEx+1, pushCondition, stop);
                if(stop.get()) return;
            }
        }
    }

    /// Parallel short-circuiting finder. Each thread owns its own accumulator; the first matching tuple is cloned and stored atomically.
    private record Finder(MultiIntPredicate intPredicate, AtomicReference<int[]> result) {
        void descend(final int depth, final int[] acc, final int start, final int endEx) {
            if (depth == acc.length) { // complete tuple
                if(intPredicate.test(acc)) {
                    result.set(acc.clone());
                }
                return;
            }
            for(int i=start; i<endEx && result.get()==null; i++) {
                acc[depth]=i;
                descend(depth+1, acc, i+1, endEx+1);
            }
        }
    }

}
