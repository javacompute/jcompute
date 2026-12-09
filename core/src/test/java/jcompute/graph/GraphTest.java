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
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jcompute.graph.GraphBuilder;
import jcompute.graph.GraphKernel;

class GraphTest {

    @Test
    void undirectedBuilder() {
        var builder = GraphBuilder.undirected(Integer.class);
        for (int i = 0; i < 4; i++) {
            builder.addNode(i);
        }
        builder.addEdge(0, 1);
        builder.addEdge(1, 2);
        builder.addEdge(2, 3);
        builder.addEdge(3, 0);
        assertEquals(4, builder.nodeCount());
        assertEquals(4, builder.edgeCount());
        builder.addEdge(0, 1); // duplicate edge: builder counts it, kernel de-duplicates
        assertEquals(5, builder.edgeCount());

        var kernel = builder.build().kernel();
        assertEquals(4, kernel.nodeCount());
        // undirected: each edge reflected in both adjacency lists
        assertEquals(8, kernel.edgeCount());
        assertEquals(List.of(1, 3), kernel.streamNeighbors(0).boxed().toList());
    }

    @Test
    void directedKernel() {
        var kernel = new GraphKernel(3, GraphKernel.GraphCharacteristic.directed());
        kernel.addEdge(0, 1);
        assertEquals(1, kernel.edgeCount());
        assertEquals(0, kernel.neighborCount(1));

        var undirected = kernel.toUndirected();
        assertEquals(2, undirected.edgeCount());
        assertEquals(1, undirected.neighborCount(1));
        // original kernel not affected
        assertEquals(1, kernel.edgeCount());
    }

    @Test
    void forAdjacency() {
        var kernel = GraphKernel.forAdjacency(
                List.of(1, 2, 3, 4),
                (a, b) -> Math.abs(a - b) == 1);
        // chain 1-2-3-4, each edge in both directions; includes out-edges of the last node
        assertEquals(6, kernel.edgeCount());
        assertEquals(1, kernel.neighborCount(0));
        assertEquals(1, kernel.neighborCount(3));
    }

    @Test
    void shortestPath() {
        var kernel = new GraphKernel(4, GraphKernel.GraphCharacteristic.directed());
        kernel.addEdge(0, 1);
        kernel.addEdge(1, 2);
        kernel.addEdge(2, 3);

        assertEquals(0, kernel.shortestPathEdgeCount(0, 0, 10));
        assertEquals(3, kernel.shortestPathEdgeCount(0, 3, 10));
        assertEquals(-1, kernel.shortestPathEdgeCount(3, 0, 10)); // directed chain

        var undirected = kernel.toUndirected();
        assertEquals(3, undirected.shortestPathEdgeCount(3, ind -> ind == 0, 10));
        assertEquals(-1, undirected.shortestPathEdgeCount(0, 3, 2)); // maxDepth exhausted
    }

    @Test
    void bidirectionalShortestPath() {
        // 4x4 grid, nodes indexed row-major
        final int side = 4;
        final int nodeCount = side * side;
        var kernel = new GraphKernel(nodeCount, GraphKernel.GraphCharacteristic.undirected());
        for (int r = 0; r < side; r++) {
            for (int c = 0; c < side; c++) {
                final int node = r * side + c;
                if (c + 1 < side) {
                    kernel.addEdge(node, node + 1);
                }
                if (r + 1 < side) {
                    kernel.addEdge(node, node + side);
                }
            }
        }
        // bidirectional search agrees with the single-source search for all node pairs
        for (int start = 0; start < nodeCount; start++) {
            for (int endValue = 0; endValue < nodeCount; endValue++) {
                final int end = endValue;
                assertEquals(
                        kernel.shortestPathEdgeCount(start, ind -> ind == end, nodeCount),
                        kernel.bidirectionalShortestPathEdgeCount(start, end, nodeCount));
            }
        }
        assertEquals(0, kernel.bidirectionalShortestPathEdgeCount(2, 2, 10));
        assertEquals(6, kernel.bidirectionalShortestPathEdgeCount(0, 15, 6)); // cap equals path length
        assertEquals(-1, kernel.bidirectionalShortestPathEdgeCount(0, 15, 5)); // cap below path length

        var directed = new GraphKernel(4, GraphKernel.GraphCharacteristic.directed());
        directed.addEdge(0, 1);
        directed.addEdge(1, 2);
        directed.addEdge(2, 3);
        assertEquals(3, directed.bidirectionalShortestPathEdgeCount(0, 3, 10));
        assertEquals(-1, directed.bidirectionalShortestPathEdgeCount(3, 0, 10)); // backward search finds no path
    }

    @Test
    void shortestPathNodeIndexes() {
        var kernel = new GraphKernel(4, GraphKernel.GraphCharacteristic.directed());
        kernel.addEdge(0, 1);
        kernel.addEdge(1, 2);
        kernel.addEdge(2, 3);

        assertArrayEquals(new int[] { 0, 1, 2, 3 }, kernel.shortestPath(0, 3, 10).orElseThrow());
        assertArrayEquals(new int[] { 3 }, kernel.shortestPath(3, 3, 10).orElseThrow());
        assertTrue(kernel.shortestPath(3, 0, 10).isEmpty()); // directed chain
        assertTrue(kernel.shortestPath(0, 3, 2).isEmpty()); // maxDepth exhausted

        // undirected: every reported path step is an actual edge, and its length matches the edge-count search
        var undirected = kernel.toUndirected();
        for (int start = 0; start < 4; start++) {
            for (int endValue = 0; endValue < 4; endValue++) {
                final int end = endValue;
                final int[] path = undirected.shortestPath(start, end, 10).orElseThrow();
                assertEquals(undirected.shortestPathEdgeCount(start, end, 10) + 1, path.length);
                for (int i = 0; i + 1 < path.length; i++) {
                    final int from = path[i];
                    final int to = path[i + 1];
                    assertTrue(undirected.streamNeighbors(from).anyMatch(j -> j == to));
                }
            }
        }
    }

    @Test
    void weaklyConnectedComponents() {
        var kernel = new GraphKernel(5, GraphKernel.GraphCharacteristic.directed());
        kernel.addEdge(0, 1);
        kernel.addEdge(1, 2);
        kernel.addEdge(3, 4);

        var components = kernel.findWeaklyConnectedNodes();
        assertEquals(2, components.size());
        assertEquals(3, components.get(0).length);
        assertEquals(2, components.get(1).length);
    }

    @Test
    void subGraph() {
        var kernel = new GraphKernel(4, GraphKernel.GraphCharacteristic.undirected());
        kernel.addEdge(0, 1);
        kernel.addEdge(1, 2);
        kernel.addEdge(2, 3);

        assertEquals(0, kernel.subGraph(new int[] { 0, 2 }).edgeCount());
        // undirected edgeCount sums both adjacency lists, i.e. each edge counts twice
        assertEquals(4, kernel.subGraph(new int[] { 0, 1, 2 }).edgeCount());
    }

    @Test
    void hamiltonianCycle() {
        // 4-cycle: 0-1-2-3-0
        var cycle = new GraphKernel(4, GraphKernel.GraphCharacteristic.undirected());
        cycle.addEdge(0, 1);
        cycle.addEdge(1, 2);
        cycle.addEdge(2, 3);
        cycle.addEdge(3, 0);
        var found = cycle.findHamiltonianCycle().orElseThrow();
        assertEquals(4, found.length);
        assertIsHamiltonianCycle(cycle, found);

        // 3x3 grid has no Hamiltonian cycle (odd cell count, bipartite imbalance)
        var grid = gridKernel(3, 3);
        assertTrue(grid.findHamiltonianCycle().isEmpty());

        // 2x3 grid (6 nodes, balanced) has a Hamiltonian cycle
        var grid2x3 = gridKernel(2, 3);
        assertIsHamiltonianCycle(grid2x3, grid2x3.findHamiltonianCycle().orElseThrow());

        // a graph with a degree-1 node has no cycle
        var withLeaf = new GraphKernel(3, GraphKernel.GraphCharacteristic.undirected());
        withLeaf.addEdge(0, 1);
        withLeaf.addEdge(1, 2);
        assertTrue(withLeaf.findHamiltonianCycle().isEmpty());

        // directed graphs are rejected
        var directed = new GraphKernel(4, GraphKernel.GraphCharacteristic.directed());
        directed.addEdge(0, 1);
        directed.addEdge(1, 2);
        directed.addEdge(2, 3);
        directed.addEdge(3, 0);
        assertThrows(IllegalStateException.class, directed::findHamiltonianCycle);
    }

    @Test
    void hamiltonianPath() {
        // path graph 0-1-2-3
        var path = new GraphKernel(4, GraphKernel.GraphCharacteristic.undirected());
        path.addEdge(0, 1);
        path.addEdge(1, 2);
        path.addEdge(2, 3);
        assertArrayEquals(new int[] { 0, 1, 2, 3 }, path.findHamiltonianPath().orElseThrow());

        // 3x3 grid has a Hamiltonian path even though it has no cycle
        var grid = gridKernel(3, 3);
        assertTrue(grid.findHamiltonianCycle().isEmpty());
        assertTrue(isHamiltonianPath(grid, grid.findHamiltonianPath().orElseThrow()));

        // two disjoint triangles: no Hamiltonian path spans both
        var disconnected = new GraphKernel(6, GraphKernel.GraphCharacteristic.undirected());
        disconnected.addEdge(0, 1);
        disconnected.addEdge(1, 2);
        disconnected.addEdge(2, 0);
        disconnected.addEdge(3, 4);
        disconnected.addEdge(4, 5);
        disconnected.addEdge(5, 3);
        assertTrue(disconnected.findHamiltonianPath().isEmpty());
    }

    private static GraphKernel gridKernel(final int rows, final int columns) {
        var kernel = new GraphKernel(rows * columns, GraphKernel.GraphCharacteristic.undirected());
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                final int node = r * columns + c;
                if (c + 1 < columns) {
                    kernel.addEdge(node, node + 1);
                }
                if (r + 1 < rows) {
                    kernel.addEdge(node, node + columns);
                }
            }
        }
        return kernel;
    }

    private static void assertIsHamiltonianCycle(final GraphKernel kernel, final int[] order) {
        assertEquals(kernel.nodeCount(), order.length);
        var seen = new boolean[kernel.nodeCount()];
        for (int i = 0; i < order.length; i++) {
            assertFalse(seen[order[i]]);
            seen[order[i]] = true;
            final int from = order[i];
            final int to = order[(i + 1) % order.length];
            assertTrue(kernel.streamNeighbors(from).anyMatch(j -> j == to),
                    "missing edge " + from + " - " + to);
        }
    }

    private static boolean isHamiltonianPath(final GraphKernel kernel, final int[] order) {
        assertEquals(kernel.nodeCount(), order.length);
        var seen = new boolean[kernel.nodeCount()];
        for (int i = 0; i < order.length; i++) {
            assertFalse(seen[order[i]]);
            seen[order[i]] = true;
            if (i + 1 < order.length) {
                final int from = order[i];
                final int to = order[i + 1];
                if (!kernel.streamNeighbors(from).anyMatch(j -> j == to)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Test
    void graphTransformations() {
        var builder = GraphBuilder.undirected(Integer.class);
        for (int i = 0; i < 4; i++) {
            builder.addNode(i);
        }
        builder.addEdge(0, 1);
        builder.addEdge(1, 2);
        builder.addEdge(2, 3);
        builder.addEdge(3, 0);
        builder.addEdge(0, 2, "diag");
        var graph = builder.build();

        assertEquals(Optional.of("diag"), graph.getEdgeAttribute(0, 2));
        assertEquals(Optional.of("diag"), graph.getEdgeAttribute(2, 0)); // undirected packing
        assertEquals(2, graph.node(2));
        assertEquals(Optional.of(2), graph.nodeIndex(2));
        assertEquals(Optional.empty(), graph.nodeIndex(99));

        // duplicate nodes are rejected: the record guards its index-mirror invariant
        assertThrows(IllegalArgumentException.class, () -> new Graph<>(
                new GraphKernel(2, GraphKernel.GraphCharacteristic.directed()),
                List.of(1, 1),
                Map.of(),
                Map.of(1, 0)));
        // a non-injective mapper would produce duplicate nodes
        assertThrows(IllegalArgumentException.class, () -> graph.map(i -> 0));

        var filtered = graph.filter(i -> i % 2 == 0);
        assertEquals(2, filtered.kernel().nodeCount());
        assertEquals(2, filtered.kernel().edgeCount());
        assertEquals(Optional.of("diag"), filtered.getEdgeAttribute(0, 1)); // edge preserved, repacked

        var mapped = graph.map(i -> "n" + i);
        assertEquals(List.of("n0", "n1", "n2", "n3"), mapped.nodes());
        assertEquals(Optional.of(2), mapped.nodeIndex("n2"));

        var sorted = graph.sorted(Comparator.reverseOrder());
        assertEquals(List.of(3, 2, 1, 0), sorted.nodes());
        assertEquals(Optional.of(2), sorted.nodeIndex(1)); // index follows the sorted position
        assertEquals(graph.kernel().edgeCount(), sorted.kernel().edgeCount());

        var visited = new ArrayList<Integer>();
        graph.visitNeighbors(0, visited::add);
        assertEquals(3, visited.size()); // 0 is connected to 1, 3 and 2 (diagonal)

        assertTrue(graph.toString().contains(" - "));
    }

}
