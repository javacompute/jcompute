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
package jcompute.search;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

public record PathFinder<S>(StateSpace<S> stateSpace) {

    /// Holds a path (route) leading from initial state to goal state and its cost.
    public record Outcome<S>(List<S> path, long cost) {
        /// When cost per state transition (step) is exactly one.
        public Outcome(final List<S> path) {
            this(path, path.size()-1);
        }
        public S initialState() {
            return path.getFirst();
        }
        public S goalState() {
            return path.getLast();
        }
    }

    /// A* Search (Dijkstra)
    ///
    /// Returns optionally the cheapest route from the start state
    /// to any state the goal test accepts, as the states along that route,
    /// start state first.
    ///
    /// The goal test is applied to states as they are settled, not as they are
    /// generated, so the first state accepted lies on a cheapest route.
    ///
    /// @return the states on a cheapest route, or empty when no state is accepted
    public Optional<Outcome<S>> findPath(final S start, final Predicate<S> goalTest, final Heuristic<S> heuristic) {
        return new AStar<>(stateSpace, heuristic).findPath(start, goalTest);
    }

    /// Bidirectional Search
    ///
    /// Returns optionally a shortest path.
    /// @deprecated do not use - broken implementation also needs API redesign
    @Deprecated
    public Optional<Outcome<S>> findPath(final S start, final S end) {
        final var memory1 = new Memory<S>();
        final var memory2 = new Memory<S>();
        final var frontier1 = new ArrayDeque<S>();
        final var frontier2 = new ArrayDeque<S>();
        frontier1.add(start);
        frontier2.add(end);

        while (!frontier1.isEmpty() && !frontier2.isEmpty()) {
            final var s1 = frontier1.pollFirst();
            final var s2 = frontier2.pollFirst();
            if(s1.equals(s2)) {
                var front = memory1.route(s1);
                var tail = memory2.inverseRoute(s2);
                return Optional.of(stitchTogether(front, tail))
                        .map(Outcome::new);
            }
            if(memory2.contains(s1)) {
                var front = memory1.route(s1);
                var tail = memory2.inverseRoute(s1);
                return Optional.of(stitchTogether(front, tail))
                        .map(Outcome::new);
            }
            if(memory1.contains(s2)) {
                var front = memory1.route(s2);
                var tail = memory2.inverseRoute(s2);
                return Optional.of(stitchTogether(front, tail))
                        .map(Outcome::new);
            }
            stateSpace.visitSuccessors(s1, (final S next, final long cost)->{
                if(memory1.contains(next))
                    return;
                frontier1.add(next);
                memory1.cameFrom(next, s1);
             });
            stateSpace.visitSuccessors(s2, (final S next, final long cost)->{
                if(memory2.contains(next))
                    return;
                frontier2.add(next);
                memory2.cameFrom(next, s2);
             });
            memory1.add(s1);
            memory2.add(s2);
        }

        return Optional.empty();
    }

    /// BFS
    ///
    /// Returns optionally a shortest path.
    public Optional<Outcome<S>> findPathBreadthFirst(final S start, final Predicate<S> goalTest) {
        return findPathUnitCost(start, goalTest, Deque::pollFirst)
                .map(Outcome::new);
    }

    /// DFS
    ///
    /// Returns optionally a path (not necessarily the shortest).
    public Optional<Outcome<S>> findPathDepthFirst(final S start, final Predicate<S> goalTest) {
        return findPathUnitCost(start, goalTest, Deque::pollLast)
                .map(Outcome::new);
    }

    // -- HELPER

    /// handles BFS and DFS
    private Optional<List<S>> findPathUnitCost(final S start, final Predicate<S> goalTest, final Function<Deque<S>, S> strategy) {
        final var memory = new Memory<S>();
        final var frontier = new ArrayDeque<S>();
        frontier.add(start);
        memory.add(start);

        while (!frontier.isEmpty()) {
            final var s = strategy.apply(frontier);
            if(goalTest.test(s))
                return Optional.of(List.copyOf(memory.route(s)));
            stateSpace.visitSuccessors(s, (final S next, final long cost)->{
                if(memory.contains(next))
                    return;
                memory.add(next); // seen on generate, not on pop: a state already
                                  // queued must not be re-parented by a deeper state
                frontier.add(next);
                memory.cameFrom(next, s);
             });
        }
        return Optional.empty();
    }

    record Memory<S>(
            Set<S> seen,
            Map<S, S> cameFrom) {
        public Memory() {
            this(new HashSet<>(), new HashMap<>());
        }
        public void add(final S s) {
            seen.add(s);
        }
        public void cameFrom(final S next, final S from) {
            cameFrom.put(next, from);
        }
        public boolean contains(final S next) {
            return seen.contains(next);
        }
        List<S> inverseRoute(final S end) {
            S s = end;
            final var path = new ArrayList<S>();
            while(s!=null) {
                path.add(s);
                s = cameFrom.get(s);
            }
            return path;
        }
        List<S> route(final S end) {
            final var path = inverseRoute(end);
            Collections.reverse(path);
            return path;
        }
    }

    private List<S> stitchTogether(final List<S> a, final List<S> b) {
        return Stream.concat(a.stream(), b.stream().skip(1)).toList();
    }

}
