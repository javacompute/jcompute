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
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import jcompute.util.primitive.LongUtils;

/**
 * Builder for a {@link Graph}.
 * @param <T> graph's node type
 * @implNote not thread-safe, in other words: should to be used by a single thread only
 */
public class GraphBuilder<T> {

    @SuppressWarnings("unused")
    private final Class<T> nodeType;
    private final EnumSet<GraphKernel.GraphCharacteristic> characteristics;
    private final boolean isUndirected;
    private final Map<T, Integer> indexByNode = new HashMap<>();
    private final List<T> nodeList = new ArrayList<>();
    private final IntList fromNode = new IntList(4); // best guess initial edge capacity
    private final IntList toNode = new IntList(4); // best guess initial edge capacity
    private final Map<Long, Object> edgeAttributeByPackedEdgeIndex = new HashMap<>();
    /** created only if triggered by {@link #addEdge(Object, Object)} or {@link #addEdge(Object, Object, Object)} */
    private Map<T, Integer> nodeIndexByNode = null;

    GraphBuilder(
            final @Nullable Class<T> nodeType,
            final EnumSet<GraphKernel.GraphCharacteristic> characteristics) {
        this.nodeType = nodeType;
        this.characteristics = characteristics;
        this.isUndirected = characteristics.contains(GraphKernel.GraphCharacteristic.UNDIRECTED);
    }

    public static <T> GraphBuilder<T> directed(final Class<T> nodeType) {
        return new GraphBuilder<>(nodeType, GraphKernel.GraphCharacteristic.directed());
    }

    public static <T> GraphBuilder<T> undirected(final Class<T> nodeType) {
        return new GraphBuilder<>(nodeType, GraphKernel.GraphCharacteristic.undirected());
    }

    /**
     * Adds a new node to the graph, respecting node equality, that is,
     * no duplicates are added.
     * @apiNote duplicates with respect to {@link Object#equals} are not added
     */
    public GraphBuilder<T> addNode(final T node) {
        addNodeHonoringIndexMap(node);
        return this;
    }

    /**
     * Adds a new edge to the graph. Indices are zero-based references to the node list.
     * @apiNote Indices are not bound checked until the {@link #build()} method is called
     */
    public GraphBuilder<T> addEdge(final int fromIndex, final int toIndex) {
        // no bound check here, but later when the kernel is built
        fromNode.add(fromIndex);
        toNode.add(toIndex);
        return this;
    }

    /**
     * Variant of {@link #addEdge(int, int)}, that stores an arbitrary attribute with the edge.
     * @see #addEdge(int, int)
     */
    public GraphBuilder<T> addEdge(final int fromIndex, final int toIndex, final @Nullable Object edgeAttribute) {
        addEdge(fromIndex, toIndex);
        final long packedEdgeIndex = isUndirected
                ? LongUtils.pack(Math.min(fromIndex, toIndex), Math.max(fromIndex, toIndex))
                : LongUtils.pack(fromIndex, toIndex);
        if (edgeAttribute != null) {
            edgeAttributeByPackedEdgeIndex.put(packedEdgeIndex, edgeAttribute);
        }
        return this;
    }

    /**
     * Adds a new edge to the graph.
     * Also adds any of the 2 given nodes to the node-list, if not already added before.
     */
    public GraphBuilder<T> addEdge(final T from, final T to) {
        addEdge(from, to, null);
        return this;
    }

    /**
     * Variant of {@link #addEdge(Object, Object)}, that stores an arbitrary attribute with the edge.
     * @see #addEdge(Object, Object)
     */
    public GraphBuilder<T> addEdge(final T from, final T to, final @Nullable Object edgeAttribute) {
        final int fromIndex = indexOfWithAdd(from);
        final int toIndex = indexOfWithAdd(to);
        addEdge(fromIndex, toIndex, edgeAttribute);
        return this;
    }

    /**
     * Current node count. It increments with each node added.
     */
    public int nodeCount() {
        return nodeList.size();
    }

    /**
     * Current edge count. It increments with each edge added.
     */
    public int edgeCount() {
        return fromNode.size();
    }

    public Graph<T> build() {
        var kernel = new GraphKernel(nodeList.size(), characteristics);
        final int edgeCount = edgeCount();
        for (int edgeIndex = 0; edgeIndex < edgeCount; edgeIndex++) {
            kernel.addEdge(fromNode.get(edgeIndex), toNode.get(edgeIndex));
        }
        return new Graph<>(
                kernel,
                List.copyOf(nodeList),
                Map.copyOf(edgeAttributeByPackedEdgeIndex),
                Map.copyOf(indexByNode));
    }

    // -- HELPER

    private int indexOfWithAdd(final T node) {
        if (nodeIndexByNode == null) {
            this.nodeIndexByNode = snapshotNodeIndexByNode();
        }
        var nodeIndex = nodeIndexByNode.get(node);
        if (nodeIndex != null) {
            return nodeIndex;
        }
        return addNodeHonoringIndexMap(node);
    }

    private int addNodeHonoringIndexMap(final T node) {
        final var nodeIndex = indexByNode.get(node);
        // skip adding if the node is a duplicate
        if (nodeIndex != null) {
            return nodeIndex;
        }

        final int nextIndex = nodeList.size();
        indexByNode.put(node, nextIndex);
        nodeList.add(node);
        if (nodeIndexByNode != null) {
            nodeIndexByNode.put(node, nextIndex);
        }
        return nextIndex;
    }

    private Map<T, Integer> snapshotNodeIndexByNode() {
        var nodeIndexByNode = new HashMap<T, Integer>();
        for (int i = 0; i < nodeList.size(); i++) {
            nodeIndexByNode.put(nodeList.get(i), i);
        }
        return nodeIndexByNode;
    }

}
