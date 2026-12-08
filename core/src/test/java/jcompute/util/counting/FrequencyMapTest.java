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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrequencyMapTest {

    @Test
    void categorizesAndCounts() {
        var frequencyMap = FrequencyMap.of(
                List.of("a", "b", "a", "c", "a", "b").stream(),
                s -> s.charAt(0) - 'a');
        assertEquals(3, frequencyMap.counts().get(0));
        assertEquals(2, frequencyMap.counts().get(1));
        assertEquals(1, frequencyMap.counts().get(2));
    }

    @Test
    void sortedByCardinality() {
        var frequencyMap = FrequencyMap.of(
                List.of("a", "b", "a", "c", "a", "b").stream(),
                s -> s.charAt(0));
        var sorted = frequencyMap.sortedByCardinality();
        assertEquals(List.of(Map.entry('c', 1), Map.entry('b', 2), Map.entry('a', 3)), sorted);
    }

    @Test
    void withDecrement() {
        var frequencyMap = FrequencyMap.of(
                List.of("a", "b", "a").stream(),
                s -> s.charAt(0));
        assertEquals(1, frequencyMap.withDecrement('a').counts().get('a'));
        frequencyMap = frequencyMap.withDecrement('a').withDecrement('a');
        assertTrue(!frequencyMap.counts().containsKey('a'));
        // decrementing an absent key is a no-op
        assertEquals(1, frequencyMap.withDecrement('z').counts().size());
    }

    @Test
    void immutableCounts() {
        var frequencyMap = FrequencyMap.of(List.of(1, 2).stream(), i -> i);
        assertThrows(UnsupportedOperationException.class, () -> frequencyMap.counts().put(3, 1));
    }

}