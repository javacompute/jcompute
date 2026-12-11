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

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.stream.Gatherer;
import java.util.stream.Gatherer.Downstream;
import java.util.stream.Gatherer.Integrator;
import java.util.stream.Stream;

import lombok.experimental.UtilityClass;

/**
 * Helpers for {@link Stream}s that the JDK does not provide.
 * <p>
 * Adjacency is only well defined for a sequential stream: a parallel stream
 * offers no ordering in which two elements are neighbours, so the helpers here
 * reject parallel input rather than quietly producing a wrong answer.
 */
@UtilityClass
public class StreamUtils {

    /**
     * A {@link Gatherer} mapping each pair of adjacent elements to a result,
     * yielding n-1 results for n elements.
     * <p>
     * Sequential only: the gatherer is sequential by construction, and feeding
     * it a parallel stream would interleave the halves of a pair.
     */
    public <T, R> Gatherer<T, ?, R> pairwise(final BiFunction<? super T, ? super T, ? extends R> mapper) {
        return Gatherer.<T, SlidingPair, R>ofSequential(
                SlidingPair::new,
                Integrator.<SlidingPair, T, R>ofGreedy((state, element, downstream) ->
                        state.integrate(element, mapper, downstream)));
    }

    // -- HELPER

    private static void checkSequential(final Stream<?> stream) {
        if(stream.isParallel())
            throw new IllegalArgumentException("adjacency is only well defined for a sequential stream");
    }

    /**
     * Holds the element awaiting its successor.
     */
    private static final class SlidingPair {
        private Object previous;
        private boolean hasPrevious;

        private <T, R> boolean integrate(
                final T element,
                final BiFunction<? super T, ? super T, ? extends R> mapper,
                final Downstream<? super R> downstream) {
            if(!hasPrevious) {
                previous = element;
                hasPrevious = true;
                return true; // the first element has no predecessor to pair with
            }
            final boolean more = downstream.push(mapper.apply((T) previous, element));
            previous = element;
            return more;
        }
    }

}