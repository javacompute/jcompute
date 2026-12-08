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
package jcompute.util.counting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Maps each category of type {@code K} to the number of times it occurred
 * in some sample, where categories are derived by a classifier function.
 *
 * @param <K> category (key) type
 */
public record FrequencyMap<K>(Map<K, Integer> counts) {

    public FrequencyMap {
        counts = Map.copyOf(counts);
    }

    /**
     * Categorizes each sample element by the given classifier function,
     * counting occurrences per category.
     */
    public static <T, K> FrequencyMap<K> of(
            final Stream<T> sample,
            final Function<? super T, ? extends K> classifier) {
        return new FrequencyMap<>(sample.collect(
                Collectors.groupingBy(classifier, Collectors.summingInt(ignored -> 1))));
    }

    /**
     * Returns entries sorted by cardinality, ascending.
     */
    public List<Map.Entry<K, Integer>> sortedByCardinality() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .toList();
    }

    /**
     * Returns a map with the count of the given key decremented by one,
     * dropping the entry when the count reaches zero.
     * Keys that are absent are ignored.
     */
    public FrequencyMap<K> withDecrement(final K key) {
        final var remaining = counts.get(key);
        if (remaining == null || remaining <= 1) {
            final var reduced = new HashMap<>(counts);
            reduced.remove(key);
            return new FrequencyMap<>(reduced);
        }
        final var reduced = new HashMap<>(counts);
        reduced.put(key, remaining - 1);
        return new FrequencyMap<>(reduced);
    }

}