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

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import jcompute.util.function.IndexedConsumer;
import jcompute.util.primitive.LongUtils;

/**
 * Represents a graph, that is, nodes and edges between nodes,
 * as reflected by the {@code Graph}'s kernel ({@link GraphKernel}).
 *
 * @param <T> graph's node type
 */
public record Graph<T>(
        GraphKernel kernel,
        List<T> nodes,
        Map<Long, Object> edgeAttributeByPackedEdgeIndex,
        Map<T, Integer> indexByNode) {

    public Graph {
        // guards the invariant: the node list holds no duplicates (per equals)
        // and indexByNode mirrors it exactly, i.e. indexByNode.get(nodes.get(i)) == i
        if (indexByNode.size() != nodes.size()) {
            throw new IllegalArgumentException(
                    "indexByNode does not mirror the node list: "
                            + indexByNode.size() + " indexes for " + nodes.size() + " nodes");
        }
        for (int i = 0; i < nodes.size(); i++) {
            final Integer index = indexByNode.get(nodes.get(i));
            if (index == null || index != i) {
                throw new IllegalArgumentException(
                        "node at index " + i + " is missing from, or misplaced in, indexByNode");
            }
        }
    }

    /**
     * Returns the node instance at the given zero-based index,
     * the inverse of the node list position that kernel edges reference.
     */
    public T node(final int nodeIndex) {
        return nodes.get(nodeIndex);
    }

    /**
     * Returns the zero-based index of the given node instance,
     * or empty when the node is not part of this graph.
     */
    public Optional<Integer> nodeIndex(final T node) {
        return Optional.ofNullable(indexByNode.get(node));
    }

    // -- TRAVERSAL

    public void visitNeighbors(final int nodeIndex,
            final @Nullable Consumer<T> nodeVisitor) {
        if (nodeVisitor == null) {
            return;
        }
        kernel()
                .streamNeighbors(nodeIndex)
                .forEach(neighborIndex ->
                    nodeVisitor.accept(nodes.get(neighborIndex)));
    }

    public void visitNeighbors(final int nodeIndex,
            final @Nullable EdgeFilter edgeFilter,
            final @Nullable Consumer<T> nodeVisitor) {
        if (nodeVisitor == null) {
            return;
        }
        var stream = kernel()
                .streamNeighbors(nodeIndex);
        stream = edgeFilter == null
                ? stream
                : stream.filter(neighborIndex ->
                    edgeFilter.test(nodeIndex, neighborIndex));
        stream.forEach(neighborIndex ->
            nodeVisitor.accept(nodes.get(neighborIndex)));
    }

    public void visitEdges(final int nodeIndex,
            final @Nullable EdgeFilter edgeFilter,
            final @Nullable EdgeConsumer<T> edgeConsumer) {
        if (edgeConsumer == null) {
            return;
        }
        var fromNode = nodes.get(nodeIndex);
        var stream = kernel()
                .streamNeighbors(nodeIndex);
        stream = edgeFilter == null
                ? stream
                : stream.filter(neighborIndex ->
                    edgeFilter.test(nodeIndex, neighborIndex));
        stream.forEach(neighborIndex ->
            edgeConsumer.accept(
                    nodeIndex, fromNode,
                    neighborIndex, nodes.get(neighborIndex)));
    }

    public void visitNeighborsIndexed(final int nodeIndex,
            final @Nullable IndexedConsumer<T> nodeVisitor) {
        if (nodeVisitor == null) {
            return;
        }
        kernel()
                .streamNeighbors(nodeIndex)
                .forEach(neighborIndex ->
                    nodeVisitor.accept(neighborIndex, nodes.get(neighborIndex)));
    }

    // -- TRANSFORMATION

    /**
     * Returns an isomorphic graph with this graph's nodes replaced by given mapping function.
     */
    public <R> Graph<R> map(final Function<T, R> nodeMapper) {
        var mappedNodes = nodes.stream()
                .map(nodeMapper)
                .toList();
        // mirrors the builder's duplicate handling: first occurrence wins
        var indexByMappedNode = new HashMap<R, Integer>(mappedNodes.size());
        for (int i = 0; i < mappedNodes.size(); i++) {
            indexByMappedNode.putIfAbsent(mappedNodes.get(i), i);
        }
        return new Graph<>(kernel, mappedNodes, edgeAttributeByPackedEdgeIndex(), Map.copyOf(indexByMappedNode));
    }

    /**
     * Returns a sub-graph with any nodes removed from this graph, that do not pass the filter.
     */
    public Graph<T> filter(final Predicate<T> filter) {
        if (nodes.isEmpty()) {
            return this;
        }

        var builder = new GraphBuilder<>((Class<T>) null, kernel.characteristics);
        var isUndirected = kernel.isUndirected();

        for (int nodeIndex = 0; nodeIndex < nodes.size(); nodeIndex++) {
            final var fromIndex = nodeIndex;
            var node = nodes.get(fromIndex);
            if (!filter.test(node)) {
                continue;
            }
            builder.addNode(node);
            var neighbors = kernel.streamNeighbors(fromIndex);
            neighbors.forEach(neighborIndex -> {
                if (isUndirected
                        && neighborIndex < fromIndex) {
                    return;
                }
                var neighbor = nodes.get(neighborIndex);
                if (filter.test(neighbor)) {
                    var edgeAttributes = edgeAttributeByPackedEdgeIndex()
                            .get(LongUtils.pack(fromIndex, neighborIndex));
                    builder.addEdge(node, neighbor, edgeAttributes);
                }
            });
        }

        return builder.build();
    }

    // -- EDGE ATTRIBUTE

    /**
     * For multi-graphs, edge attributes are shared.
     */
    public Optional<Object> getEdgeAttribute(final int fromIndex, final int toIndex) {
        final long packedEdgeIndex = kernel.isUndirected()
                ? LongUtils.pack(Math.min(fromIndex, toIndex), Math.max(fromIndex, toIndex))
                : LongUtils.pack(fromIndex, toIndex);
        return Optional.ofNullable(
                edgeAttributeByPackedEdgeIndex.get(packedEdgeIndex));
    }

    // -- SORTING

    /**
     * Returns an isomorphic graph that has its node list sorted by given comparator.
     * <p>
     * Preserves graph characteristics and edge attributes.
     */
    public Graph<T> sorted(final Comparator<T> nodeComparator) {
        var sortedNodes = nodes.stream()
                .sorted(nodeComparator)
                .toList();

        var builder = new GraphBuilder<>((Class<T>) null, kernel.characteristics);
        sortedNodes.forEach(builder::addNode);

        for (int nodeIndex = 0; nodeIndex < kernel.nodeCount(); ++nodeIndex) {
            visitEdges(nodeIndex, EdgeFilter.includeAll(), (i, a, j, b) -> {
                builder.addEdge(a, b, getEdgeAttribute(i, j).orElse(null));
            });
        }
        return builder.build();
    }

    // -- FORMAT

    @Override
    public String toString() {
        return toString(null, null);
    }

    public String toString(
            final @Nullable Function<T, String> nodeFormatter) {
        return toString(NodeFormatter.of(nodeFormatter), null);
    }

    public String toString(
            final @Nullable NodeFormatter<T> nodeFormatter,
            final @Nullable Function<Object, String> edgeAttributeFormatter) {

        var isDirected = !kernel.isUndirected();
        var hasEdgeAttributes = !edgeAttributeByPackedEdgeIndex.isEmpty();

        final NodeFormatter<T> nodeFormat = nodeFormatter != null
                ? nodeFormatter
                : NodeFormatter.of(null);
        final var edgeAttributeFormat = edgeAttributeFormatter != null
                ? edgeAttributeFormatter
                : (Function<Object, String>) edgeAttr -> "(" + edgeAttr + ")";
        final EdgeFormatter<T> edgeFormat = hasEdgeAttributes
                ? isDirected
                        ? (i, a, j, b, nf) -> String.format("%s -> %s%s", nf.format(i, a), nf.format(j, b),
                                getEdgeAttribute(i, j).map(edgeAttributeFormat).map(s -> " " + s).orElse(""))
                        : (i, a, j, b, nf) -> String.format("%s - %s%s", nf.format(i, a), nf.format(j, b),
                                getEdgeAttribute(i, j).map(edgeAttributeFormat).map(s -> " " + s).orElse(""))
                : isDirected
                        ? (i, a, j, b, nf) -> String.format("%s -> %s", nf.format(i, a), nf.format(j, b))
                        : (i, a, j, b, nf) -> String.format("%s - %s", nf.format(i, a), nf.format(j, b));

        var filter = isDirected
                ? EdgeFilter.includeAll()
                : EdgeFilter.excludeToLessThanFrom();

        var sb = new StringBuilder();
        for (int nodeIndex = 0; nodeIndex < kernel.nodeCount(); ++nodeIndex) {
            visitEdges(nodeIndex, filter, (i, a, j, b) -> {
                sb
                    .append(edgeFormat.format(i, a, j, b, nodeFormat))
                    .append("\n");
            });
            if (kernel.neighborCount(nodeIndex) == 0) {
                sb
                    .append(String.format("%s", nodeFormat.format(nodeIndex, nodes.get(nodeIndex))))
                    .append("\n");
            }
        }
        return sb.toString();
    }

}
