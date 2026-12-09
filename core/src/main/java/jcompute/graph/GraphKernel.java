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
package jcompute.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import lombok.Getter;
import lombok.experimental.Accessors;

/**
 * Graph kernel: nodes are referenced by zero-based indexes into an external node list;
 * the kernel reflects the edges by its adjacency list. No multi-edge support.
 */
public final class GraphKernel {

    public enum GraphCharacteristic {

        UNDIRECTED;

        public static EnumSet<GraphCharacteristic> directed() {
            return EnumSet.noneOf(GraphCharacteristic.class);
        }

        public static EnumSet<GraphCharacteristic> undirected() {
            return EnumSet.of(GraphCharacteristic.UNDIRECTED);
        }

    }

    // package-private: accessed by Graph and GraphBuilder
    final EnumSet<GraphCharacteristic> characteristics;

    @Getter @Accessors(fluent = true)
    private final int nodeCount;

    private final List<IntList> adjacencyList;

    public GraphKernel(
            final int nodeCount,
            final EnumSet<GraphCharacteristic> characteristics) {
        this.characteristics = EnumSet.noneOf(GraphCharacteristic.class);
        this.characteristics.addAll(characteristics);
        this.nodeCount = nodeCount;
        this.adjacencyList = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            adjacencyList.add(new IntList());
        }
    }

    /**
     * Builds a directed kernel from a node list, using the given adjacency predicate.
     * The predicate is tested in both directions for each pair of nodes.
     */
    public static <T> GraphKernel forAdjacency(final List<T> nodes, final BiPredicate<T, T> adjacency) {
        final int n = nodes.size();
        final var kernel = new GraphKernel(n, GraphCharacteristic.directed());
        for (int i = 0; i < n; i++) {
            final var a = nodes.get(i);
            for (int j = i; j < n; j++) {
                final var b = nodes.get(j);
                if (adjacency.test(a, b)) {
                    kernel.addEdge(i, j);
                }
                if (adjacency.test(b, a)) {
                    kernel.addEdge(j, i);
                }
            }
        }
        return kernel;
    }

    public boolean isUndirected() {
        return characteristics.contains(GraphCharacteristic.UNDIRECTED);
    }

    public int edgeCount() {
        return adjacencyList.stream()
                .mapToInt(IntList::size)
                .sum();
    }

    public int neighborCount(final int nodeIndex) {
        return isWithinBounds(nodeIndex)
                ? adjacencyList.get(nodeIndex).size()
                : 0;
    }

    public void addEdge(final int u, final int v) {
        assertBounds(u);
        assertBounds(v);
        adjacencyList.get(u).addUnique(v);
        if (isUndirected()) {
            adjacencyList.get(v).addUnique(u);
        }
    }

    public IntStream streamNeighbors(final int nodeIndex) {
        assertBounds(nodeIndex);
        return adjacencyList.get(nodeIndex).stream();
    }

    public GraphKernel copy() {
        var copy = new GraphKernel(nodeCount, characteristics);
        for (int u = 0; u < nodeCount; u++) {
            var neighbors = adjacencyList.get(u);
            for (int i = 0; i < neighbors.size(); i++) {
                copy.addEdge(u, neighbors.get(i));
            }
        }
        return copy;
    }

    public GraphKernel toUndirected() {
        var undirectedCharacteristics = EnumSet.noneOf(GraphCharacteristic.class);
        undirectedCharacteristics.addAll(characteristics);
        undirectedCharacteristics.add(GraphCharacteristic.UNDIRECTED);
        var copy = new GraphKernel(nodeCount, undirectedCharacteristics);
        for (int u = 0; u < nodeCount; u++) {
            var neighbors = adjacencyList.get(u);
            for (int i = 0; i < neighbors.size(); i++) {
                copy.addEdge(u, neighbors.get(i));
            }
        }
        return copy;
    }

    /**
     * Returns a sub-graph comprised only of nodes as picked per (zero-based) indexes {@code int[]}.
     * @apiNote assumes nodeIndexes are unique and valid
     */
    public GraphKernel subGraph(final @Nullable int[] nodeIndexes) {
        var pickedSubset = new IntList(nodeIndexes);
        final int subsize = pickedSubset.size();
        var sub = new GraphKernel(subsize, characteristics);
        for (int i = 0; i < subsize; i++) {
            final int nodeIndex = nodeIndexes[i];
            var neighbors = adjacencyList.get(nodeIndex);
            for (int j = 0; j < neighbors.size(); j++) {
                final int toIndex = pickedSubset.indexOf(neighbors.get(j));
                if (toIndex >= 0) {
                    sub.addEdge(i, toIndex);
                }
            }
        }
        return sub;
    }

    /**
     * Returns the zero-based node indexes along a Hamiltonian cycle, in visiting order,
     * or empty when the graph has no Hamiltonian cycle. A Hamiltonian cycle visits every
     * node exactly once and returns to its start; the returned array does not repeat the
     * start node, so its length equals the node count.
     * <p>
     * NP-complete in general; this is an exact backtracking search (see
     * {@link HamiltonianCycleFinder}). Requires an undirected graph.
     */
    public Optional<int[]> findHamiltonianCycle() {
        requireUndirected();
        return Optional.ofNullable(new HamiltonianCycleFinder(this).findCycle());
    }

    /**
     * Returns the zero-based node indexes along a Hamiltonian path, in visiting order,
     * or empty when the graph has no Hamiltonian path. A Hamiltonian path visits every
     * node exactly once; the returned array's length equals the node count.
     * <p>
     * NP-complete in general; this is an exact backtracking search (see
     * {@link HamiltonianCycleFinder}). Requires an undirected graph.
     */
    public Optional<int[]> findHamiltonianPath() {
        requireUndirected();
        return Optional.ofNullable(new HamiltonianCycleFinder(this).findPath());
    }

    private void requireUndirected() {
        if (!isUndirected()) {
            throw new IllegalStateException("Hamiltonian cycle/path search requires an undirected graph");
        }
    }

    /**
     * Returns a list of {@code int[]},
     * where each list entry contains the zero-based indexes of the nodes of a weakly connected component.
     */
    public List<int[]> findWeaklyConnectedNodes() {
        var undirectedGraph = this.isUndirected()
                ? this
                : this.toUndirected();
        return new WeaklyConnectedNodesFinder().find(undirectedGraph).stream()
                .filter(IntList::isNotEmpty)
                .map(IntList::toArray)
                .toList();
    }

    /**
     * Returns the shortest path edge count from the start node to the end node,
     * or {@code -1} when not reachable within {@code maxDepth} hops.
     * <p>
     * Delegates to {@link #bidirectionalShortestPathEdgeCount(int, int, int)},
     * which expands breadth-first from both ends simultaneously.
     */
    public int shortestPathEdgeCount(final int startIndex, final int endIndex, final int maxDepth) {
        return bidirectionalShortestPathEdgeCount(startIndex, endIndex, maxDepth);
    }

    /**
     * Returns the shortest path edge count from the start node to the end node,
     * or {@code -1} when not reachable within {@code maxDepth} hops.
     * <p>
     * Derives its result from {@link #shortestPath(int, int, int)}:
     * the path's length minus one.
     */
    public int bidirectionalShortestPathEdgeCount(final int startIndex, final int endIndex, final int maxDepth) {
        return shortestPath(startIndex, endIndex, maxDepth)
                .map(path -> path.length - 1)
                .orElse(-1);
    }

    /**
     * Returns the zero-based node indexes along a shortest path from the start node
     * to the end node, both endpoints included, so the array length is the path's
     * edge count plus one; or empty when not reachable within
     * {@code maxDepth} hops.
     * <p>
     * Speeds up the search by running breadth-first from both ends simultaneously:
     * each step expands whichever frontier is smaller, so the two searches meet
     * near the middle of the path. For directed graphs, the backward search
     * follows reversed edges.
     */
    public Optional<int[]> shortestPath(final int startIndex, final int endIndex, final int maxDepth) {
        if (startIndex == endIndex) {
            return Optional.of(new int[] { startIndex });
        }
        if (maxDepth <= 0) {
            return Optional.empty();
        }
        assertBounds(startIndex);
        assertBounds(endIndex);

        final var backwardAdjacency = isUndirected()
                ? adjacencyList
                : reverseAdjacency();

        final var distFromStart = new int[nodeCount];
        final var distFromEnd = new int[nodeCount];
        final var prevFromStart = new int[nodeCount];
        final var prevFromEnd = new int[nodeCount];
        Arrays.fill(distFromStart, -1);
        Arrays.fill(distFromEnd, -1);
        distFromStart[startIndex] = 0;
        distFromEnd[endIndex] = 0;
        prevFromStart[startIndex] = startIndex; // sentinel: parent chains terminate at their source
        prevFromEnd[endIndex] = endIndex;

        var forwardFrontier = new IntList();
        var backwardFrontier = new IntList();
        forwardFrontier.add(startIndex);
        backwardFrontier.add(endIndex);

        var forwardDepth = 0; // frontier nodes are this many hops from the start node
        var backwardDepth = 0;
        var best = -1;
        var meetingNode = -1;

        while ((forwardFrontier.isNotEmpty() || backwardFrontier.isNotEmpty())
                && forwardDepth + backwardDepth <= maxDepth) {

            final var expandForward = forwardFrontier.isNotEmpty()
                    && (backwardFrontier.isEmpty() || forwardFrontier.size() <= backwardFrontier.size());
            final var frontier = expandForward
                    ? forwardFrontier
                    : backwardFrontier;
            final var adjacency = expandForward
                    ? adjacencyList
                    : backwardAdjacency;
            final var dist = expandForward
                    ? distFromStart
                    : distFromEnd;
            final var prev = expandForward
                    ? prevFromStart
                    : prevFromEnd;
            final var distOpposite = expandForward
                    ? distFromEnd
                    : distFromStart;
            final var depth = expandForward
                    ? forwardDepth
                    : backwardDepth;

            final var next = new IntList();
            for (int i = 0; i < frontier.size(); i++) {
                final var neighbors = adjacency.get(frontier.get(i));
                for (int j = 0; j < neighbors.size(); j++) {
                    final int neighborIndex = neighbors.get(j);
                    if (distOpposite[neighborIndex] >= 0) {
                        // frontier meets the opposite search at this node
                        final int thisSideDist = dist[neighborIndex] >= 0
                                ? dist[neighborIndex]
                                : depth + 1;
                        final int candidate = thisSideDist + distOpposite[neighborIndex];
                        if (candidate <= maxDepth && (best == -1 || candidate < best)) {
                            best = candidate;
                            meetingNode = neighborIndex;
                        }
                    }
                    if (dist[neighborIndex] < 0) {
                        dist[neighborIndex] = depth + 1;
                        prev[neighborIndex] = frontier.get(i);
                        next.add(neighborIndex);
                    }
                }
            }
            if (expandForward) {
                forwardFrontier = next;
                forwardDepth++;
            } else {
                backwardFrontier = next;
                backwardDepth++;
            }
        }
        if (best == -1) {
            return Optional.empty();
        }

        // stitch the two search trees together at the meeting node:
        // start -> ... -> meetingNode -> ... -> end
        final int[] path = new int[best + 1];
        int position = distFromStart[meetingNode];
        for (int node = meetingNode; node != startIndex; node = prevFromStart[node]) {
            path[position--] = node;
        }
        path[0] = startIndex;
        for (int node = prevFromEnd[meetingNode], backwardPosition = distFromStart[meetingNode] + 1;
                node != endIndex;
                node = prevFromEnd[node]) {
            path[backwardPosition++] = node;
        }
        path[path.length - 1] = endIndex; // the backward loop stops before the end node
        return Optional.of(path);
    }

    /**
     * Returns the shortest path edge count from the start node until the end-node predicate is satisfied,
     * or {@code -1} when not reachable within {@code maxDepth} hops.
     */
    public int shortestPathEdgeCount(final int startIndex, final Predicate<Integer> endNodeReachedPredicate, final int maxDepth) {
        if (endNodeReachedPredicate.test(startIndex)) {
            return 0;
        }

        var seen = new HashSet<Integer>();
        var frontier = new TreeSet<Integer>();
        frontier.add(startIndex);
        seen.add(startIndex);

        for (int depth = 0; depth < maxDepth && !frontier.isEmpty(); depth++) {
            var next = new TreeSet<Integer>();
            for (final int nodeIndex : frontier) {
                var neighbors = adjacencyList.get(nodeIndex);
                for (int i = 0; i < neighbors.size(); i++) {
                    final int neighborIndex = neighbors.get(i);
                    if (!seen.contains(neighborIndex)) {
                        next.add(neighborIndex);
                    }
                }
            }
            if (next.isEmpty()) {
                break;
            }
            if (next.stream().anyMatch(endNodeReachedPredicate)) {
                return depth + 1;
            }
            seen.addAll(next);
            frontier = next;
        }
        return -1;
    }

    // -- HELPER

    /**
     * Returns adjacency lists of the graph with all edges reversed,
     * for walking a directed graph backwards from the end node.
     */
    private List<IntList> reverseAdjacency() {
        final var reversed = new ArrayList<IntList>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            reversed.add(new IntList());
        }
        for (int u = 0; u < nodeCount; u++) {
            final var neighbors = adjacencyList.get(u);
            for (int i = 0; i < neighbors.size(); i++) {
                reversed.get(neighbors.get(i)).add(u);
            }
        }
        return reversed;
    }

    private void assertBounds(final int nodeIndex) {
        if (!isWithinBounds(nodeIndex)) {
            throw new IndexOutOfBoundsException(nodeIndex);
        }
    }

    private boolean isWithinBounds(final int nodeIndex) {
        return nodeIndex >= 0
                && nodeIndex < nodeCount;
    }

    private static final class WeaklyConnectedNodesFinder {

        List<IntList> find(final GraphKernel undirectedGraph) {
            var connectedComponents = new ArrayList<IntList>();
            final var isVisited = new boolean[undirectedGraph.nodeCount()];
            for (int i = 0; i < undirectedGraph.nodeCount(); i++) {
                if (!isVisited[i]) {
                    var component = new IntList();
                    findConnectedComponent(i, isVisited, component, undirectedGraph);
                    connectedComponents.add(component);
                }
            }
            return connectedComponents;
        }

        // finds a connected component starting from source using DFS
        private void findConnectedComponent(
                final int src,
                final boolean[] isVisited,
                final IntList component,
                final GraphKernel undirectedGraph) {
            isVisited[src] = true;
            component.add(src);
            var neighbors = undirectedGraph.adjacencyList.get(src);
            for (int i = 0; i < neighbors.size(); i++) {
                final int v = neighbors.get(i);
                if (!isVisited[v]) {
                    findConnectedComponent(v, isVisited, component, undirectedGraph);
                }
            }
        }

    }

}
