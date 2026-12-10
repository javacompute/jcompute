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
package jcompute.disjoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisjointSetsTest {

    record Item(String name) {
    }

    @Test
    void zeroCapacityStructureGrowsFromEmpty() {
        var sets = new DisjointSetsCore(0);
        assertEquals(0, sets.elementCount());
        assertEquals(0, sets.setCount());
        for (int i = 0; i < 100; i++) {
            assertEquals(i, sets.makeSet());
        }
        assertEquals(100, sets.elementCount());
        assertEquals(100, sets.setCount());
        assertFalse(sets.inSameSet(0, 99));
        assertTrue(sets.union(0, 99));
        assertEquals(99, sets.setCount());
        assertEquals(2, sets.setSize(0));
    }

    @Test
    void startElementFormsFirstSet() {
        var sets = new DisjointSetsCore();
        assertEquals(0, sets.makeSet());
        assertEquals(1, sets.elementCount());
        assertEquals(1, sets.setCount());
        assertEquals(1, sets.setSize(0));
        assertEquals(0, sets.find(0));
    }

    @Test
    void unionsMergeSetsAndKeepSizesConsistent() {
        var sets = new DisjointSetsCore(4);
        for (int i = 0; i < 4; i++) {
            sets.makeSet();
        }
        assertEquals(4, sets.setCount());

        assertTrue(sets.union(0, 1));
        assertTrue(sets.union(1, 2));
        assertFalse(sets.union(0, 2)); // already one set
        assertEquals(2, sets.setCount());
        assertEquals(3, sets.setSize(0));
        assertEquals(3, sets.setSize(2));
        assertEquals(1, sets.setSize(3));
        assertTrue(sets.inSameSet(0, 2));
        assertFalse(sets.inSameSet(0, 3));

        sets.reset();
        assertEquals(4, sets.setCount());
        assertFalse(sets.inSameSet(0, 1));
    }

    @Test
    void outOfBoundsElementIsRejected() {
        var sets = new DisjointSetsCore(2);
        sets.makeSet();
        sets.makeSet();
        assertThrows(IndexOutOfBoundsException.class, () -> sets.find(2));
        assertThrows(IndexOutOfBoundsException.class, () -> sets.find(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> sets.union(0, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> sets.setSize(2));
    }

    @Test
    void negativeInitialCapacityIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new DisjointSetsCore(-1));
    }

    @Test
    void forEachSetPartitionsEveryElementExactlyOnce() {
        var sets = new DisjointSetsCore();
        for (int i = 0; i < 10; i++) {
            sets.makeSet();
        }
        sets.union(0, 1);
        sets.union(1, 2);
        sets.union(5, 9);

        var visited = new ArrayList<int[]>();
        sets.forEachSet(visited::add);
        assertEquals(7, visited.size()); // 10 elements, 3 successful unions

        var seen = new boolean[10];
        for (final var members : visited) {
            for (final int member : members) {
                assertFalse(seen[member], "element visited twice: " + member);
                seen[member] = true;
            }
        }
        for (final boolean wasSeen : seen) {
            assertTrue(wasSeen);
        }
        assertArrayEquals(new int[] { 0, 1, 2 }, visited.stream()
                .filter(members -> members.length == 3)
                .findFirst()
                .orElseThrow());
    }

    @Test
    void streamSetsVisitsTheSameSetsInSameOrderAsForEachSet() {
        var sets = new DisjointSetsCore();
        for (int i = 0; i < 6; i++) {
            sets.makeSet();
        }
        sets.union(4, 1);
        sets.union(0, 5);

        var viaStream = sets.streamSets().toList();
        var viaForEach = new ArrayList<int[]>();
        sets.forEachSet(viaForEach::add);
        assertEquals(viaForEach.size(), viaStream.size());
        for (int i = 0; i < viaStream.size(); i++) {
            assertArrayEquals(viaForEach.get(i), viaStream.get(i));
        }
        assertEquals(4, viaStream.size()); // 6 elements, 2 successful unions
    }

    @Test
    void streamSetsOfEmptyStructureIsEmpty() {
        assertEquals(0, new DisjointSetsCore().streamSets().count());
    }

    @Test
    void streamSetsCoversEveryElementExactlyOnce() {
        final int elementCount = 500;
        final var random = new Random(7);
        final var sets = new DisjointSetsCore();
        for (int i = 0; i < elementCount; i++) {
            sets.makeSet();
        }
        for (int i = 0; i < 1_000; i++) {
            sets.union(random.nextInt(elementCount), random.nextInt(elementCount));
        }

        final var seen = new boolean[elementCount];
        final var sizes = sets.streamSets()
                .mapToInt(members -> {
                    for (final int member : members) {
                        assertFalse(seen[member], "element visited twice: " + member);
                        seen[member] = true;
                    }
                    return members.length;
                })
                .sum();
        assertEquals(elementCount, sizes);
        for (final boolean wasSeen : seen) {
            assertTrue(wasSeen);
        }
    }

    @Test
    void membersAreInCreationOrderAndSetsInOrderOfTheirFirstMember() {
        var sets = new DisjointSetsCore();
        for (int i = 0; i < 6; i++) {
            sets.makeSet();
        }
        // union a later element into an earlier one: the representative of a merged
        // set need not be its smallest member, so it must not drive the visit order
        assertTrue(sets.union(4, 1));
        assertEquals(4, sets.find(4)); // union by size: ties keep the first argument's root

        var visited = new ArrayList<int[]>();
        sets.forEachSet(visited::add);
        assertEquals(5, visited.size());
        assertArrayEquals(new int[] { 0 }, visited.get(0));
        assertArrayEquals(new int[] { 1, 4 }, visited.get(1)); // smallest member first, members ascending
        assertArrayEquals(new int[] { 2 }, visited.get(2));
        assertArrayEquals(new int[] { 3 }, visited.get(3));
        assertArrayEquals(new int[] { 5 }, visited.get(4));
    }

    @Test
    void typedViewStreamsSetsInAddOrder() {
        assertEquals(0, new DisjointSetForest<String>().streamSets().count());

        var sets = new DisjointSetForest<String>();
        for (final String element : List.of("delta", "alpha", "charlie", "bravo")) {
            sets.add(element);
        }
        sets.union("charlie", "alpha");
        assertEquals(
                List.of(List.of("delta"), List.of("alpha", "charlie"), List.of("bravo")),
                sets.streamSets().toList());
        // streaming and visiting agree, and repeated calls see the same partition
        assertEquals(3, sets.streamSets().count());
        assertEquals(sets.size(), sets.streamSets().mapToInt(List::size).sum());
    }

    @Test
    void typedViewVisitsMembersInAddOrder() {
        var sets = new DisjointSetForest<String>();
        for (final String element : List.of("delta", "alpha", "charlie", "bravo")) {
            sets.add(element);
        }
        sets.union("charlie", "alpha");

        var visited = new ArrayList<List<String>>();
        sets.forEachSet(visited::add);
        assertEquals(3, visited.size());
        assertEquals(List.of("delta"), visited.get(0));
        assertEquals(List.of("alpha", "charlie"), visited.get(1)); // add order, not union order
        assertEquals(List.of("bravo"), visited.get(2));
    }

    @Test
    void typedViewResolvesElementsToIndexes() {
        var sets = new DisjointSetForest<Item>();
        var alpha = new Item("alpha");
        var beta = new Item("beta");
        var gamma = new Item("gamma");

        assertEquals(0, sets.add(alpha));
        assertEquals(0, sets.add(alpha)); // duplicate: not added again
        assertEquals(1, sets.add(beta));
        assertEquals(2, sets.add(gamma));
        assertEquals(3, sets.size());
        assertEquals(3, sets.setCount());

        assertTrue(sets.union(alpha, beta));
        assertEquals(2, sets.setCount());
        assertTrue(sets.inSameSet(alpha, beta));
        assertFalse(sets.inSameSet(alpha, gamma));
        assertEquals(2, sets.setSize(alpha));
        assertEquals(alpha, sets.representative(alpha));
        assertTrue(List.of(alpha, beta).contains(sets.representative(beta)));
        assertEquals(alpha, sets.element(sets.representativeIndex(alpha)));
        assertTrue(sets.contains(gamma));

        var visited = new ArrayList<List<Item>>();
        sets.forEachSet(visited::add);
        assertEquals(2, visited.size());

        sets.reset();
        assertEquals(3, sets.setCount());
        assertFalse(sets.inSameSet(alpha, beta));
    }

    @Test
    void typedViewAddsElementsOnUnion() {
        var sets = new DisjointSetForest<String>();
        assertTrue(sets.union("a", "b")); // neither known yet
        assertEquals(2, sets.size());
        assertEquals(1, sets.setCount());
        assertTrue(sets.inSameSet("a", "b"));
        assertFalse(sets.union("a", "b"));
        assertTrue(sets.union("b", "c"));
        assertEquals(1, sets.setCount());
        assertEquals(3, sets.size());
    }

    @Test
    void ofCollectsInitialElements() {
        var sets = DisjointSetForest.of(List.of("a", "b", "c"));
        assertEquals(3, sets.size());
        assertEquals(3, sets.setCount());
        assertTrue(sets.union("a", "c"));
        assertEquals(2, sets.setCount());
    }

    @Test
    void randomUnionsMatchAReferencePartition() {
        final int elementCount = 2_000;
        final var random = new Random(42);
        final var sets = new DisjointSetsCore();
        final var reference = new int[elementCount]; // naive: set id per element, relabelled on merge
        for (int i = 0; i < elementCount; i++) {
            sets.makeSet();
            reference[i] = i;
        }

        for (int i = 0; i < 20_000; i++) {
            final int a = random.nextInt(elementCount);
            final int b = random.nextInt(elementCount);
            final boolean merged = sets.union(a, b);
            final boolean wereDistinct = reference[a] != reference[b];
            assertEquals(wereDistinct, merged, "union(" + a + ", " + b + ") disagrees with reference");
            if (merged) {
                final int surviving = reference[a];
                final int replaced = reference[b];
                for (int j = 0; j < elementCount; j++) {
                    if (reference[j] == replaced) {
                        reference[j] = surviving;
                    }
                }
            }
        }

        // every element agrees with the reference partition, and set sizes match too
        final var sizesByRoot = new java.util.HashMap<Integer, Integer>();
        for (int i = 0; i < elementCount; i++) {
            assertEquals(reference[i], reference[sets.find(i)], "element " + i + " is in the wrong set");
            sizesByRoot.merge(sets.find(i), 1, Integer::sum);
        }
        assertEquals(sizesByRoot.size(), sets.setCount());
        final var visitedSets = new java.util.concurrent.atomic.AtomicInteger();
        sets.forEachSet(members -> {
            assertEquals(sizesByRoot.get(sets.find(members[0])), members.length);
            visitedSets.incrementAndGet();
        });
        assertEquals(sizesByRoot.size(), visitedSets.get());
    }

}