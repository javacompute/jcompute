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
import java.util.function.BiFunction;
import java.util.stream.Collector;
import java.util.stream.Gatherer;
import java.util.stream.Gatherer.Downstream;
import java.util.stream.Gatherer.Integrator;
import java.util.stream.Stream;

import lombok.experimental.UtilityClass;

/// Helpers for [Stream]s that the JDK does not provide.
@UtilityClass
public class StreamUtils {

    // -- GATHERERS

    /// A [Gatherer] mapping each pair of adjacent elements to a result,
    /// yielding n-1 results for n elements: the empty and single-element streams
    /// yield nothing, since neither has a pair.
    ///
    /// Pairs are always (earlier, later) in encounter order, and every element
    /// but the last is the first half of exactly one pair.
    ///
    /// Null elements are silently ignored: they are dropped rather than paired,
    /// so adjacency is computed over the non-null elements only, and a stream of
    /// n elements holding k nulls yields at most n-1-k results. Null _results_
    /// from the mapper are passed on untouched; only null input is discarded.
    /// To pair nulls, map them to a sentinel before gathering.
    ///
    /// Parallel input is safe: the gatherer is built with
    /// [java.util.stream.Gatherers#ofSequential][Gatherer#ofSequential],
    /// which gives each thread its own state, so the window stays correct and the
    /// encounter order is preserved.
    /// @param mapper combines an element with its successor
    public <T, R> Gatherer<T, ?, R> pairwise(final BiFunction<? super T, ? super T, ? extends R> mapper) {
        return Gatherer.<T, SlidingPair, R>ofSequential(
                SlidingPair::new,
                Integrator.<SlidingPair, T, R>ofGreedy((state, element, downstream) ->
                        state.integrate(element, mapper, downstream)));
    }

    // -- COLLECTORS

    public Collector<Boolean, ?, boolean[]> toBooleanArray() {
        return Collector.of(
            ArrayList<Boolean>::new,
            ArrayList::add,
            (left, right) -> {
                left.addAll(right);
                return left;
            },
            list -> {
                boolean[] result = new boolean[list.size()];
                for (int i = 0; i < result.length; i++) {
                    result[i] = list.get(i); // unboxes; null throws NPE
                }
                return result;
            }
        );
    }

    public Collector<Boolean, ?, boolean[]> toBooleanArray(final int size) {
        if (size < 0)
            throw new IllegalArgumentException("size must be non-negative");

        class State {
            final boolean[] array = new boolean[size];
            int index;
        }

        return Collector.of(
            State::new,
            (state, value) -> {
                if (state.index == size)
                    throw new IllegalStateException("More elements than expected");
                state.array[state.index++] = value; // null throws NPE
            },
            (left, right) -> {
                // This collector is intended for sequential streams.
                throw new UnsupportedOperationException("Use a sequential stream");
            },
            state -> {
                if (state.index != size)
                    throw new IllegalStateException("Fewer elements than expected");
                return state.array;
            }
        );
    }

    public Collector<Character, ?, char[]> toCharArray() {
        return Collector.of(
            ArrayList<Character>::new,
            ArrayList::add,
            (left, right) -> {
                left.addAll(right);
                return left;
            },
            list -> {
                char[] result = new char[list.size()];
                for (int i = 0; i < result.length; i++) {
                    result[i] = list.get(i); // unboxes; null throws NPE
                }
                return result;
            }
        );
    }

    public Collector<Character, ?, char[]> toCharArray(final int size) {
        if (size < 0)
            throw new IllegalArgumentException("size must be non-negative");

        class State {
            final char[] array = new char[size];
            int index;
        }

        return Collector.of(
            State::new,
            (state, value) -> {
                if (state.index == size)
                    throw new IllegalStateException("More elements than expected");
                state.array[state.index++] = value; // null throws NPE
            },
            (left, right) -> {
                // This collector is intended for sequential streams.
                throw new UnsupportedOperationException("Use a sequential stream");
            },
            state -> {
                if (state.index != size)
                    throw new IllegalStateException("Fewer elements than expected");
                return state.array;
            }
        );
    }

    // -- HELPER

    /// Holds the element awaiting its successor.
    private static final class SlidingPair {
        private Object previous;
        private boolean hasPrevious;

        private <T, R> boolean integrate(
                final T element,
                final BiFunction<? super T, ? super T, ? extends R> mapper,
                final Downstream<? super R> downstream) {
            if(element==null)
                return true; // silently ignore null elements
            if(!hasPrevious) {
                previous = element;
                hasPrevious = true;
                return true; // the first element has no predecessor to pair with
            }
            @SuppressWarnings("unchecked")
            final boolean more = downstream.push(mapper.apply((T) previous, element));
            previous = element;
            return more;
        }
    }

}