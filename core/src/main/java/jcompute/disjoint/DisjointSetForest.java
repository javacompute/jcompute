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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Element-typed view on a disjoint-set forest ({@link DisjointSetsCore}):
 * elements of type {@code T} are resolved to zero-based indexes once, on first
 * use, and all partitioning work happens on those indexes. Mirrors the
 * {@code Graph}/{@code GraphCore} split, where the core holds the
 * index-based structure and the typed view holds the element list.
 * <p>
 * Adds elements on demand: {@link #add(Object)} creates a set of its own, and
 * {@link #union(Object, Object)} states that two elements belong to the same
 * set, adding either element when it is not known yet. Elements are compared
 * with {@link Object#equals}, so their {@code equals} and {@code hashCode}
 * must not change while an element is part of the structure.
 * @implNote not thread-safe, in other words: should be used by a single thread only
 * @param <T> element type
 */
public final class DisjointSetForest<T> {

    private final DisjointSetsCore core;
    private final Map<T, Integer> indexByElement;
    private final List<T> elements; // position in this list == element index

    public DisjointSetForest() {
        this(16);
    }

    public DisjointSetForest(final int initialCapacity) {
        this.core = new DisjointSetsCore(initialCapacity);
        this.indexByElement = new HashMap<>(Math.max(1, initialCapacity));
        this.elements = new ArrayList<>(Math.max(1, initialCapacity));
    }

    /**
     * Creates a structure holding the given elements, none of them unioned yet.
     */
    public static <T> DisjointSetForest<T> of(final Collection<? extends T> elements) {
        final var disjointSets = new DisjointSetForest<T>(elements.size());
        elements.forEach(disjointSets::add);
        return disjointSets;
    }

    /**
     * The index-based structure doing the actual partitioning,
     * for callers holding indexes rather than elements.
     */
    public DisjointSetsCore core() {
        return core;
    }

    /**
     * Adds an element, in a set of its own, when not part of the structure yet.
     * @return the element's zero-based index
     * @apiNote duplicates with respect to {@link Object#equals} are not added again
     */
    public int add(final T element) {
        final Integer knownIndex = indexByElement.get(element);
        if (knownIndex != null)
            return knownIndex;
        final int index = core.makeSet();
        indexByElement.put(element, index);
        elements.add(element);
        return index;
    }

    /**
     * Tests whether the given element is part of the structure.
     */
    public boolean contains(final T element) {
        return indexByElement.containsKey(element);
    }

    /**
     * Returns the element at the given zero-based index,
     * the inverse of the index mapping the core works with.
     */
    public T element(final int index) {
        return elements.get(index);
    }

    /**
     * Returns the representative of the set that the given element belongs to,
     * adding the element when it is not part of the structure yet.
     */
    public T representative(final T element) {
        return elements.get(representativeIndex(element));
    }

    /**
     * Returns the zero-based index of the representative of the set that the
     * given element belongs to, adding the element when it is not part of the
     * structure yet.
     */
    public int representativeIndex(final T element) {
        return core.find(add(element));
    }

    /**
     * States that the two given elements belong to the same set, merging their
     * sets and adding either element when it is not part of the structure yet.
     * @return {@code true} when two formerly distinct sets were merged,
     * {@code false} when both elements already belonged to the same set
     */
    public boolean union(final T a, final T b) {
        return core.union(add(a), add(b));
    }

    /**
     * Tests whether the two given elements belong to the same set,
     * adding either element when it is not part of the structure yet.
     */
    public boolean inSameSet(final T a, final T b) {
        return core.inSameSet(add(a), add(b));
    }

    /**
     * Returns the number of elements in the set that the given element belongs to.
     */
    public int setSize(final T element) {
        return core.setSize(add(element));
    }

    /**
     * Number of disjoint sets currently held.
     */
    public int setCount() {
        return core.setCount();
    }

    /**
     * Number of elements held.
     */
    public int size() {
        return core.elementCount();
    }

    public boolean isEmpty() {
        return size()==0;
    }

    /**
     * Drops all unions: every element ends up in a set of its own.
     */
    public void reset() {
        core.reset();
    }

    /**
     * Visits the sets held, one {@code List} of members per set.
     * Members are in the order they were first added; sets are visited in
     * ascending order of their first-added member.
     */
    public void forEachSet(final Consumer<List<T>> setConsumer) {
        core.forEachSet(members -> setConsumer.accept(toMemberList(members)));
    }

    /**
     * Returns a stream over the sets held, one {@code List} of members per set,
     * in the order given by {@link #forEachSet(Consumer)}: members are in the
     * order they were first added, sets in ascending order of their first-added
     * member.
     * @apiNote the stream reads the structure as it is consumed: consuming it
     * only once, and before any further {@link #union(Object, Object)} or
     * {@link #reset()}, is part of the contract
     */
    public Stream<List<T>> streamSets() {
        return core.streamSets().map(this::toMemberList);
    }

    // -- HELPER

    private List<T> toMemberList(final int[] members) {
        final var set = new ArrayList<T>(members.length);
        for (final int member : members) {
            set.add(elements.get(member));
        }
        return set;
    }

    @Override
    public String toString() {
        final var stats = new LongSummaryStatistics();
        forEachSet(list->stats.accept(list.size()));
        return "DisjointSetForest[setCount = %d, minSize=%d, maxSize=%d, elementCount=%d]"
                .formatted(stats.getCount(), stats.getMin(), stats.getMax(), stats.getSum());
    }

}