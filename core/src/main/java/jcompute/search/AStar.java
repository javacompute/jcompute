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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.function.Predicate;

import jcompute.search.PathFinder.Outcome;

/**
 * A* search over an implicit {@link StateSpace}, finding the cheapest
 * route from a start state to any state the goal test accepts.
 * <p>
 * States are compared by {@link Object#equals(Object)} and hashed by
 * {@link Object#hashCode()}: whatever the search meets, it meets once.
 * Costs are {@code long}, and step costs are expected to be non-negative.
 * <p>
 * Optimality needs an admissible {@link Heuristic}; a consistent one
 * settles each state once, an admissible-but-inconsistent one may
 * re-open states it has already settled.
 * @param <S> the state type
 * @implNote stub: the search below is the straightforward textbook version,
 * with a map of best-known costs and a queue of candidates in place of the
 * primitive arrays and long-keyed binary heap the real version will use;
 * an index-level {@code AStarCore} over {@code int} state indexes is the
 * planned follow-up
 */
public record AStar<S>(StateSpace<S> stateSpace, Heuristic<S> heuristic) {

    /**
     * Creates a search with the zero heuristic, which is Dijkstra's algorithm:
     * states are settled in order of the cost paid so far.
     */
    public AStar(final StateSpace<S> stateSpace) {
        this(stateSpace, state -> 0L);
    }

    /**
     * Returns the cheapest route from the start state to any state the goal test
     * accepts, as the states along that route, start state first.
     * <p>
     * The goal test is applied to states as they are settled, not as they are
     * generated, so the first state accepted lies on a cheapest route.
     * @return the states on a cheapest route, or empty when no state is accepted
     */
    public Optional<Outcome<S>> findPath(final S start, final Predicate<S> goalTest) {
        return Optional.ofNullable(search(start, goalTest));
    }

    // -- HELPER

    /**
     * Settles states in order of {@code cost + estimate}, each state once per
     * improvement of its cost, and stops at the first state the goal test accepts.
     * @return the winning state together with its cost and route, or {@code null}
     * when no state is accepted
     */
    private Outcome<S> search(final S start, final Predicate<S> goalTest) {
        // Stub: a map of best-known costs plus a queue of candidates.
        // The real version keeps costs in primitive arrays indexed by state
        // index, and a primitive long-keyed binary heap in place of the queue.
        final Map<S, Long> bestCost = new HashMap<>();
        final Map<S, S> cameFrom = new HashMap<>();
        final PriorityQueue<Candidate<S>> queue = new PriorityQueue<>(
                (a, b) -> {
                    final int byScore = Long.compare(a.f(), b.f());
                    return byScore != 0 ? byScore : Long.compare(b.cost(), a.cost()); // equal scores: prefer the deeper state
                });

        bestCost.put(start, 0L);
        queue.add(new Candidate<>(heuristic.estimate(start), 0L, start));

        while (!queue.isEmpty()) {
            final Candidate<S> candidate = queue.poll();
            final S state = candidate.state();
            if (bestCost.get(state) < candidate.cost()) {
                continue; // a cheaper route to this state was found since
            }
            if (goalTest.test(state))
                return new Outcome<>(tracePath(cameFrom, start, state), candidate.cost());
            stateSpace.visitSuccessors(state, (successor, stepCost) -> {
                final long tentative = candidate.cost() + stepCost;
                final Long known = bestCost.get(successor);
                if (known == null || tentative < known) {
                    bestCost.put(successor, tentative);
                    cameFrom.put(successor, state);
                    queue.add(new Candidate<>(tentative + heuristic.estimate(successor), tentative, successor));
                }
            });
        }
        return null; // no state accepted the goal test: the goal is unreachable
    }

    /**
     * Walks the route backwards from the goal state to the start state.
     */
    private static <S> List<S> tracePath(final Map<S, S> cameFrom, final S start, final S goal) {
        final List<S> path = new ArrayList<>();
        for (var state = goal; !state.equals(start); state = cameFrom.get(state)) {
            path.add(state);
        }
        path.add(start);
        Collections.reverse(path);
        return path;
    }

    /**
     * One state waiting to be settled: the cost paid so far, and the estimate of
     * what is still to pay, whose sum orders the queue.
     */
    private record Candidate<S>(long f, long cost, S state) {
    }

}