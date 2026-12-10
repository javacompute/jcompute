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

import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Disjoint-set forest, aka union-find, over zero-based element indexes.
 * Partitions its elements into disjoint sets, where each set is identified
 * by one of its elements, its representative: two elements belong to the same
 * set if and only if they share a representative.
 * <p>
 * Elements are referenced by their zero-based index, which is assigned when the
 * element is created via {@link #makeSet()}; indexes are dense, so an element's
 * index equals its creation order. Use {@link DisjointSetForest} for an element-typed
 * view that resolves elements to indexes for you.
 * <p>
 * Operations are amortized near-constant: union by size plus path halving gives
 * O(&alpha;(n)) per operation, where &alpha; is the inverse Ackermann function,
 * which is at most 4 for any conceivable n.
 * @implNote not thread-safe, in other words: should be used by a single thread only
 */
public final class DisjointSetsCore {

    private static final int DEFAULT_CAPACITY = 16;

    private int[] parent; // parent[index] == index identifies a set representative
    private int[] setSize; // member count, meaningful at representatives only
    private int elementCount; // number of elements held, that is, parent.length at most
    private int setCount; // number of disjoint sets currently held

    public DisjointSetsCore() {
        this(DEFAULT_CAPACITY);
    }

    public DisjointSetsCore(final int initialCapacity) {
        if (initialCapacity < 0)
            throw new IllegalArgumentException("initial capacity must be non-negative: " + initialCapacity);
        this.parent = new int[initialCapacity];
        this.setSize = new int[initialCapacity];
        this.elementCount = 0;
        this.setCount = 0;
    }

    /**
     * Adds a new element to the structure, as a set of its own,
     * and returns the element's zero-based index.
     */
    public int makeSet() {
        if (elementCount == parent.length) {
            grow();
        }
        final int index = elementCount++;
        parent[index] = index;
        setSize[index] = 1;
        setCount++;
        return index;
    }

    /**
     * Returns the representative of the set that the given element belongs to,
     * compressing the path walked along the way, so subsequent look-ups of
     * elements on that path are cheaper.
     */
    public int find(final int element) {
        assertBounds(element);
        var current = element;
        while (parent[current] != current) {
            parent[current] = parent[parent[current]]; // path halving: skip every other node
            current = parent[current];
        }
        return current;
    }

    /**
     * Merges the sets containing the two given elements into one.
     * The larger set keeps its representative, so the merged set's representative
     * is either {@code find(a)} or {@code find(b)}: no guarantee which.
     * @return {@code true} when two formerly distinct sets were merged,
     * {@code false} when both elements already belonged to the same set
     */
    public boolean union(final int a, final int b) {
        final int rootA = find(a);
        final int rootB = find(b);
        if (rootA == rootB)
            return false;
        final int bigger;
        final int smaller;
        if (setSize[rootA] >= setSize[rootB]) {
            bigger = rootA;
            smaller = rootB;
        } else {
            bigger = rootB;
            smaller = rootA;
        }
        parent[smaller] = bigger;
        setSize[bigger] += setSize[smaller];
        setCount--;
        return true;
    }

    /**
     * Tests whether the two given elements belong to the same set.
     */
    public boolean inSameSet(final int a, final int b) {
        return find(a) == find(b);
    }

    /**
     * Returns the number of elements in the set that the given element belongs to.
     */
    public int setSize(final int element) {
        assertBounds(element);
        return setSize[find(element)];
    }

    /**
     * Number of disjoint sets currently held: starts at zero, grows with
     * {@link #makeSet()}, shrinks with {@link #union(int, int)}, and is never
     * below one once at least one element has been added.
     */
    public int setCount() {
        return setCount;
    }

    /**
     * Number of elements held, that is, the largest element index plus one.
     */
    public int elementCount() {
        return elementCount;
    }

    /**
     * Drops all unions: every element ends up in a set of its own.
     */
    public void reset() {
        for (int i = 0; i < elementCount; i++) {
            parent[i] = i;
            setSize[i] = 1;
        }
        setCount = elementCount;
    }

    /**
     * Visits the sets held, one {@code int[]} of member indexes per set.
     * Members within a set are in ascending index order, that is, in creation
     * order; sets are visited in ascending order of their smallest member.
     * <p>
     * Partitions the elements: every index is visited exactly once, and the
     * visited arrays hold no indexes twice.
     */
    public void forEachSet(final Consumer<int[]> setConsumer) {
        final var sets = new SetIterator();
        while (sets.hasNext()) {
            setConsumer.accept(sets.next());
        }
    }

    /**
     * Returns a sequential stream over the sets held, one {@code int[]} of member
     * indexes per set, in the order given by {@link #forEachSet(Consumer)}.
     * <p>
     * Sets are handed out one at a time, so no list of all sets is ever built;
     * the chains linking elements to their set are, however, built when this
     * method is called, which is the {@code O(n)} part.
     * @apiNote the stream reads the structure as it is consumed: consuming it
     * only once, and before any further {@link #union(int, int)} or
     * {@link #reset()}, is part of the contract
     */
    public Stream<int[]> streamSets() {
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(new SetIterator(), Spliterator.ORDERED),
                false);
    }

    // -- HELPER

    /**
     * Walks the sets in order of their smallest member: elements are scanned in
     * index order and each set is handed out on first sight of any of its members.
     * The representative cannot drive that order, since union by size may well
     * leave a non-minimal index as the representative of a merged set.
     */
    private final class SetIterator implements Iterator<int[]> {

        private final int count;
        private final int[] head; // head[root]: first member of that set, -1 when none
        private final int[] next; // next[member]: next member of the same set, -1 when none
        private final boolean[] emitted; // per root: whether that set was handed out already
        private int cursor; // index of the element yet to be tested for set membership

        private SetIterator() {
            this.count = elementCount;
            this.emitted = new boolean[count];
            this.head = new int[count];
            this.next = new int[count];
            Arrays.fill(head, -1);
            // link elements into per-set chains, indexed by element: no hashing involved
            for (int i = count - 1; i >= 0; i--) {
                final int root = find(i);
                next[i] = head[root];
                head[root] = i;
            }
        }

        @Override
        public boolean hasNext() {
            while (cursor < count) {
                if (!emitted[find(cursor)]) {
                    return true;
                }
                cursor++;
            }
            return false;
        }

        @Override
        public int[] next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            final int root = find(cursor);
            emitted[root] = true;
            cursor++;
            final int[] members = new int[setSize[root]];
            int position = 0;
            for (int member = head[root]; member >= 0; member = next[member]) {
                members[position++] = member;
            }
            return members;
        }

    }

    private void grow() {
        final int newCapacity = parent.length == 0 ? 1 : parent.length * 2;
        parent = Arrays.copyOf(parent, newCapacity);
        setSize = Arrays.copyOf(setSize, newCapacity);
    }

    private void assertBounds(final int element) {
        if (element < 0 || element >= elementCount)
            throw new IndexOutOfBoundsException(element);
    }

}