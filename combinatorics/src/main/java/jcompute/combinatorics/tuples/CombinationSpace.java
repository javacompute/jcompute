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
import java.util.stream.IntStream;

import jcompute.combinatorics.base.Combinations;
import jcompute.core.util.function.MultiIntConsumer;
import jcompute.core.util.function.MultiIntPredicate;

/// Choose a subset of size subsetSize from a pool of poolSize items,
/// where the selection is a tuple of indices, with indices in ascending order.
public value record CombinationSpace(
        int poolSize,
        int subsetSize,
        LazyConstant<BigInteger> cardinalityLazy) {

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

    public BigInteger cardinality() {
        return cardinalityLazy.get();
    }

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

    public void forEachParallel(final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        switch (subsetSize) {
        default -> new VisitorParallel(intConsumer)
            .descendP(subsetSize, 0, poolSize-subsetSize+1);
        }
    }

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

    public void forEachParallel(final MultiIntPredicate branchFilter, final MultiIntConsumer intConsumer) {
        if(poolSize==0 || subsetSize == 0)
            return;
        switch (subsetSize) {
        default -> new VisitorParallelFiltered(branchFilter, intConsumer)
            .descendP(subsetSize, 0, poolSize-subsetSize+1);
        }
    }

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

}
