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
package jcompute.core.graph;

/**
 * Filter deciding whether an edge is of interest,
 * identified by the zero-based node indexes.
 */
@FunctionalInterface
public interface EdgeFilter {

    boolean test(int nodeIndexFrom, int nodeIndexTo);

    public static EdgeFilter includeAll() {
        return (i, j) -> true;
    }

    /**
     * For example when undirected, edges are reported in one direction only,
     * that is, when the from-index is less than or equal to the to-index.
     */
    public static EdgeFilter excludeToLessThanFrom() {
        return (i, j) -> j >= i;
    }

}
