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

import java.util.Arrays;

/**
 * Finds Hamiltonian cycle and path in an undirected {@link GraphCore}
 * via depth-first backtracking with pruning.
 * <p>
 * The Hamiltonian cycle/path problem is NP-complete in general (see
 * <a href="https://en.wikipedia.org/wiki/Hamiltonian_path_problem">the Hamiltonian path problem</a>);
 * this is an exact exponential-time search, practical for the structured graphs that arise
 * from grid puzzles. The search prunes on three necessary conditions:
 * <ol>
 * <li><b>Degree</b>: a cycle needs every node to have degree at least 2, and a path needs
 * every node to have degree at least 1 (checked up front).</li>
 * <li><b>Bipartite balance</b>: in a bipartite graph a Hamiltonian cycle requires the two
 * sides to be equally sized, and a Hamiltonian path requires them to differ by at most one.</li>
 * <li><b>Connectivity</b>: extending the path, the next node must keep the set of not-yet-used
 * nodes reachable in one piece; otherwise the remainder can never be visited in a single sweep.
 * Combined with a minimum-degree (Warnsdorff-style) ordering of the candidates, this keeps the
 * branching factor low on grid-like graphs.</li>
 * </ol>
 */
final class HamiltonianCycleFinder {

    private final int nodeCount;
    private final int[][] adjacency;

    // search state, sized to nodeCount and reused across the whole search
    private final boolean[] used;
    private final int[] path;
    private final int[] listHead; // next unvisited node after this one, -1 when none
    private final int[] listPrev; // previous unvisited node before this one, -1 when none
    private final int[] remainingDegree; // count of still-unvisited neighbors, per node
    private final int[] scratch; // reusable buffer for candidate collection
    private final boolean[] seen; // reusable buffer for the connectivity scan
    private final int[] stack; // reusable buffer for the connectivity scan
    private int unvisitedHead;
    private int unvisitedTail;
    private int unvisitedCount;
    private int pathDepth; // number of nodes currently committed in path[0..pathDepth)
    static final boolean SKIP_CONN = Boolean.getBoolean("ham.skipconn");
    static final boolean TRACE = Boolean.getBoolean("ham.trace");
    static long nodes = 0;

    HamiltonianCycleFinder(final GraphCore kernel) {
        this.nodeCount = kernel.nodeCount();
        this.adjacency = new int[nodeCount][];
        for (int i = 0; i < nodeCount; i++) {
            this.adjacency[i] = kernel.streamNeighbors(i).toArray();
        }
        this.used = new boolean[nodeCount];
        this.path = new int[nodeCount];
        this.listHead = new int[nodeCount];
        this.listPrev = new int[nodeCount];
        this.remainingDegree = new int[nodeCount];
        this.scratch = new int[nodeCount];
        this.seen = new boolean[nodeCount];
        this.stack = new int[nodeCount];
    }

    /**
     * Returns the zero-based node indexes along a Hamiltonian cycle, in visiting order,
     * or {@code null} when the graph has no Hamiltonian cycle. A cycle visits every node
     * exactly once and returns to its start; the returned array does not repeat the start node.
     */
    int[] findCycle() {
        if (nodeCount == 0) {
            return new int[0];
        }
        if (nodeCount == 1) {
            return null; // a single node has no edge to form a cycle
        }
        for (int i = 0; i < nodeCount; i++) {
            if (adjacency[i].length < 2) {
                return null; // a cycle needs every node to have degree >= 2
            }
        }
        if (!isBipartiteBalanced(0)) {
            return null;
        }
        return search(true);
    }

    /**
     * Returns the zero-based node indexes along a Hamiltonian path, in visiting order,
     * or {@code null} when the graph has no Hamiltonian path. A path visits every node exactly once.
     */
    int[] findPath() {
        if (nodeCount == 0) {
            return new int[0];
        }
        if (nodeCount == 1) {
            return new int[] { 0 };
        }
        for (int i = 0; i < nodeCount; i++) {
            if (adjacency[i].length < 1) {
                return null; // a path needs every node to have degree >= 1
            }
        }
        if (!isBipartiteBalanced(1)) {
            return null;
        }
        // a Hamiltonian path has no fixed anchor: try each node as the start
        for (int start = 0; start < nodeCount; start++) {
            resetSearch();
            commit(start);
            if (extendPath(start, false)) {
                return Arrays.copyOf(path, nodeCount);
            }
        }
        return null;
    }

    private int[] search(final boolean closing) {
        // a cycle is rotation- and reflection-symmetric; fix node 0 as the start to halve the work
        resetSearch();
        commit(0);
        return extendPath(0, closing)
                ? Arrays.copyOf(path, nodeCount)
                : null;
    }

    private void resetSearch() {
        Arrays.fill(used, false);
        for (int i = 0; i < nodeCount; i++) {
            remainingDegree[i] = adjacency[i].length;
        }
        buildUnvisitedList();
        unvisitedCount = nodeCount;
        pathDepth = 0;
    }

    /** commits a node as the next path entry */
    private void commit(final int node) {
        path[pathDepth++] = node;
        takeUnvisited(node); // marks the node used and removes it from the unvisited list
    }

    /**
     * Depth-first search extending the current {@link #path}. {@code current} is the node
     * just appended; on success the full node ordering is left in {@link #path} and
     * {@code true} is returned.
     *
     * @param closing {@code true} when the final node must also connect back to the start (cycle)
     */
    private boolean extendPath(final int current, final boolean closing) {
        if (TRACE) nodes++;
        if (unvisitedCount == 0) {
            return !closing || connectsBackToStart(current);
        }

        // collect unvisited neighbors of current into the reusable scratch buffer
        var candidateCount = 0;
        final var neighbors = adjacency[current];
        for (int i = 0; i < neighbors.length; i++) {
            final int neighbor = neighbors[i];
            if (!used[neighbor]) {
                scratch[candidateCount++] = neighbor;
            }
        }
        if (candidateCount == 0) {
            return false;
        }
        // Warnsdorff: try the candidate with the fewest onward moves first (ties broken by index)
        insertionSortByRemainingDegree(scratch, candidateCount);

        for (int c = 0; c < candidateCount; c++) {
            final int next = scratch[c];
            // prune: after moving to next, the remaining unvisited nodes must stay reachable in one piece
            commit(next);
            if (unvisitedCount == 0 || SKIP_CONN || isRemainingConnected(next)) {
                if (extendPath(next, closing)) {
                    return true;
                }
            }
            giveBackUnvisited(next);
            pathDepth--;
        }
        return false;
    }

    /** sorts the first {@code count} entries of {@code buffer} by remaining degree, ties by node index */
    private void insertionSortByRemainingDegree(final int[] buffer, final int count) {
        for (int i = 1; i < count; i++) {
            final int value = buffer[i];
            final int degree = remainingDegree[value];
            int j = i - 1;
            while (j >= 0 && (remainingDegree[buffer[j]] > degree
                    || (remainingDegree[buffer[j]] == degree && buffer[j] > value))) {
                buffer[j + 1] = buffer[j];
                j--;
            }
            buffer[j + 1] = value;
        }
    }

    private boolean connectsBackToStart(final int current) {
        final int start = path[0];
        if (current == start) {
            return false; // single-node graph handled earlier
        }
        final var neighbors = adjacency[current];
        for (int i = 0; i < neighbors.length; i++) {
            if (neighbors[i] == start) {
                return true;
            }
        }
        return false;
    }

    // -- UNVISITED-LIST (doubly linked, for O(1) removal and linear connectivity scans)

    private void buildUnvisitedList() {
        for (int i = 0; i < nodeCount; i++) {
            listPrev[i] = i - 1;
            listHead[i] = i + 1 < nodeCount ? i + 1 : -1;
        }
        unvisitedHead = nodeCount > 0 ? 0 : -1;
        unvisitedTail = nodeCount > 0 ? nodeCount - 1 : -1;
    }

    private void takeUnvisited(final int node) {
        used[node] = true;
        unvisitedCount--;
        // a neighbor's onward-move count drops when this node becomes used
        final var neighbors = adjacency[node];
        for (int i = 0; i < neighbors.length; i++) {
            remainingDegree[neighbors[i]]--;
        }
        final int prev = listPrev[node];
        final int next = listHead[node];
        if (prev >= 0) {
            listHead[prev] = next;
        } else {
            unvisitedHead = next;
        }
        if (next >= 0) {
            listPrev[next] = prev;
        } else {
            unvisitedTail = prev;
        }
        listHead[node] = -1;
        listPrev[node] = -1;
    }

    private void giveBackUnvisited(final int node) {
        used[node] = false;
        unvisitedCount++;
        final var neighbors = adjacency[node];
        for (int i = 0; i < neighbors.length; i++) {
            remainingDegree[neighbors[i]]++;
        }
        listPrev[node] = unvisitedTail;
        listHead[node] = -1;
        if (unvisitedTail >= 0) {
            listHead[unvisitedTail] = node;
        } else {
            unvisitedHead = node;
        }
        unvisitedTail = node;
    }

    /**
     * Returns whether the still-unvisited nodes form a single connected piece.
     * {@code start} is a used node adjacent to the unvisited remainder; the search
     * seeds from it to reach the unvisited nodes. Returns {@code true} when every
     * unvisited node is reachable from {@code start} through unvisited nodes.
     */
    private boolean isRemainingConnected(final int start) {
        if (unvisitedCount <= 1) {
            return true;
        }
        Arrays.fill(seen, false);
        var top = 0;
        var visited = 0;
        // seed from the unvisited neighbors of start; start itself is used and not counted
        final var startNeighbors = adjacency[start];
        for (int i = 0; i < startNeighbors.length; i++) {
            final int neighbor = startNeighbors[i];
            if (!used[neighbor] && !seen[neighbor]) {
                seen[neighbor] = true;
                visited++;
                stack[top++] = neighbor;
            }
        }
        while (top > 0) {
            final int node = stack[--top];
            final var neighbors = adjacency[node];
            for (int i = 0; i < neighbors.length; i++) {
                final int neighbor = neighbors[i];
                if (!used[neighbor] && !seen[neighbor]) {
                    seen[neighbor] = true;
                    visited++;
                    stack[top++] = neighbor;
                }
            }
        }
        return visited == unvisitedCount;
    }

    /**
     * Returns whether a bipartite graph would pass the Hamiltonian balance check.
     *
     * @param allowedSideDifference for a cycle {@code 0} (sides must be equal),
     *                             for a path {@code 1} (sides may differ by one)
     */
    private boolean isBipartiteBalanced(final int allowedSideDifference) {
        final var side = new int[] { 0, 0 };
        final var color = new int[nodeCount];
        Arrays.fill(color, -1);
        for (int i = 0; i < nodeCount; i++) {
            if (color[i] < 0) {
                color[i] = 0;
                side[0]++;
                final var stack = new int[nodeCount];
                stack[0] = i;
                var top = 1;
                while (top > 0) {
                    final int node = stack[--top];
                    final var neighbors = adjacency[node];
                    for (int j = 0; j < neighbors.length; j++) {
                        final int neighbor = neighbors[j];
                        if (color[neighbor] < 0) {
                            color[neighbor] = 1 - color[node];
                            side[color[neighbor]]++;
                            stack[top++] = neighbor;
                        } else if (color[neighbor] == color[node]) {
                            return true; // not bipartite: the balance check does not apply
                        }
                    }
                }
            }
        }
        return Math.abs(side[0] - side[1]) <= allowedSideDifference;
    }

}