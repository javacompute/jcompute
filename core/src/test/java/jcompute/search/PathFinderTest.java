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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathFinderTest {

    @Test
    void breadthFirstReturnsAShortestRoute() {
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(1, 2),
                1, List.of(3),
                2, List.of(3),
                3, List.of(4))));

        final var outcome = pathFinder.findPathBreadthFirst(0, state -> state == 4).orElseThrow();
        assertEquals(4, outcome.path().size()); // 0 - 1 - 3 - 4, three steps
        assertEquals(3L, outcome.cost());
        assertEquals(0, outcome.initialState());
        assertEquals(4, outcome.goalState());
    }

    @Test
    void breadthFirstPrefersTheShortRouteOverTheCheapOne() {
        // unweighted search: cost per step is one, so the fewest steps win
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(1),
                1, List.of(2),
                2, List.of(3),
                3, List.of(4))));

        final var outcome = pathFinder.findPathBreadthFirst(0, state -> state == 4).orElseThrow();
        assertEquals(List.of(0, 1, 2, 3, 4), outcome.path());
        assertEquals(4L, outcome.cost());
    }

    @Test
    void breadthFirstCountsStepsWhereAStarSumsCosts() {
        // 0 -100-> 3 is one step; 0 -1-> 1 -1-> 3 is two steps costing two.
        // Breadth-first minimises steps, A* minimises cost: they disagree here.
        final var weighted = new HashMap<Integer, Map<Integer, Long>>();
        weighted.put(0, Map.of(1, 1L, 3, 100L));
        weighted.put(1, Map.of(3, 1L));

        final StateSpace<Integer> space = (state, visitor) ->
                weighted.getOrDefault(state, Map.of()).forEach(visitor::visit);
        final var pathFinder = new PathFinder<Integer>(space);

        final var bySteps = pathFinder.findPathBreadthFirst(0, state -> state == 3).orElseThrow();
        assertEquals(List.of(0, 3), bySteps.path());
        assertEquals(1L, bySteps.cost());

        final var byCost = pathFinder.findPath(0, state -> state == 3, state -> 0L).orElseThrow();
        assertEquals(List.of(0, 1, 3), byCost.path());
        assertEquals(2L, byCost.cost());
    }

    @Test
    void aSelfLoopDoesNotTrapTheSearch() {
        // 0 points at itself: the route must still terminate
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(0, 1),
                1, List.of(0),
                2, List.<Integer>of())));

        assertEquals(List.of(0, 1), pathFinder.findPathBreadthFirst(0, state -> state == 1)
                .orElseThrow().path());
        assertEquals(List.of(0, 1), pathFinder.findPathDepthFirst(0, state -> state == 1)
                .orElseThrow().path());
    }

    @Test
    void depthFirstReturnsAPathButNotTheShortest() {
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(1, 2),
                1, List.of(3),
                2, List.of(3),
                3, List.of(4))));

        final var outcome = pathFinder.findPathDepthFirst(0, state -> state == 4).orElseThrow();
        assertEquals(0, outcome.initialState());
        assertEquals(4, outcome.goalState());
        assertTrue(outcome.path().contains(4));
        assertTrue(outcome.path().size() >= 2);
    }

    @Test
    void startStateMayAlreadyBeTheGoal() {
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(0, List.<Integer>of())));

        assertEquals(List.of(7), pathFinder.findPathBreadthFirst(7, state -> state == 7)
                .orElseThrow().path());
        assertEquals(List.of(7), pathFinder.findPathDepthFirst(7, state -> state == 7)
                .orElseThrow().path());
    }

    @Test
    void unreachableGoalYieldsNoPath() {
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(0, List.of(1))));

        assertTrue(pathFinder.findPathBreadthFirst(0, state -> state == 42).isEmpty());
        assertTrue(pathFinder.findPathDepthFirst(0, state -> state == 42).isEmpty());
    }

    @Test
    void directedEdgesAreFollowedOnlyForwards() {
        // 2 -> 0 only: asking 0 to reach 2 has no answer, asking 2 to reach 0 does
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.<Integer>of(),
                1, List.of(),
                2, List.of(0))));

        assertTrue(pathFinder.findPathBreadthFirst(0, state -> state == 2).isEmpty());
        assertEquals(List.of(2, 0), pathFinder.findPathBreadthFirst(2, state -> state == 0)
                .orElseThrow().path());
    }

    @Test
    void breadthFirstMatchesAReferenceSearchOnRandomGraphs() {
        final Random random = new Random(19);
        for (int trial = 0; trial < 200; trial++) {
            final int size = 2 + random.nextInt(8);
            final Map<Integer, List<Integer>> adjacency = randomAdjacency(random, size, 0.25);
            final var pathFinder = new PathFinder<Integer>(adjacent(adjacency));

            for (int start = 0; start < size; start++) {
                for (int goal = 0; goal < size; goal++) {
                    final int target = goal;
                    final int expected = referenceHops(adjacency, start, target);
                    final var outcome = pathFinder.findPathBreadthFirst(start, state -> state == target);
                    if (expected < 0) {
                        assertTrue(outcome.isEmpty(), "start " + start + " goal " + goal + " " + adjacency);
                    } else {
                        assertEquals(expected, outcome.orElseThrow().path().size() - 1,
                                "start " + start + " goal " + goal + " " + adjacency);
                    }
                }
            }
        }
    }

    @Test
    void depthFirstVisitsEveryStateWhenTheGoalIsLast() {
        // a cycle must not trap the search: seen is recorded, so each state is settled once
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(1),
                1, List.of(2),
                2, List.of(0))));

        final var outcome = pathFinder.findPathDepthFirst(0, state -> state == 2).orElseThrow();
        assertEquals(List.of(0, 1, 2), outcome.path());
    }

    // -- BROKEN: bidirectional search, see @Deprecated on PathFinder.findPath(S, S)

    @Test
    @Disabled("bidirectional search expands forwards from both ends; broken on directed spaces")
    void bidirectionalSearchFindsAPathOnADirectedSpace() {
        // 0 -> 1 -> 2: there is no route backwards, yet a path forwards exists
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(1),
                1, List.of(2),
                2, List.<Integer>of())));

        final var outcome = pathFinder.findPath(0, 2).orElseThrow();
        assertEquals(List.of(0, 1, 2), outcome.path());
    }

    @Test
    @Disabled("bidirectional search misses the meeting state: marks seen on pop, not on generate")
    void bidirectionalSearchReturnsAShortestRouteOnAnUndirectedSpace() {
        // 0 - 5 - 1 is two hops; the search reports three
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(4, 5, 6, 2, 3),
                1, List.of(5),
                2, List.of(0, 4),
                3, List.of(0),
                4, List.of(0, 2, 5, 6),
                5, List.of(0, 1, 4),
                6, List.of(0, 4))));

        final var outcome = pathFinder.findPath(0, 1).orElseThrow();
        assertEquals(1, outcome.path().size() - 1);
    }

    @Test
    @Disabled("bidirectional search loops forever on a self-loop: inverseRoute has no cycle guard")
    void bidirectionalSearchSurvivesASelfLoop() {
        final var pathFinder = new PathFinder<Integer>(adjacent(Map.of(
                0, List.of(0, 1),
                1, List.of(0),
                2, List.<Integer>of())));

        assertEquals(List.of(0, 1), pathFinder.findPath(0, 1).orElseThrow().path());
    }

    // -- HELPER

    /**
     * Adjacency lists read as unit-cost steps.
     */
    private static StateSpace<Integer> adjacent(final Map<Integer, List<Integer>> adjacency) {
        return (state, visitor) ->
                adjacency.getOrDefault(state, List.of()).forEach(next -> visitor.visit(next, 1L));
    }

    private static Map<Integer, List<Integer>> randomAdjacency(final Random random, final int size, final double probability) {
        final Map<Integer, List<Integer>> adjacency = new HashMap<>();
        for (int from = 0; from < size; from++) {
            final List<Integer> to = new ArrayList<>();
            for (int candidate = 0; candidate < size; candidate++) {
                if (from != candidate && random.nextDouble() < probability) {
                    to.add(candidate);
                }
            }
            adjacency.put(from, to);
        }
        return adjacency;
    }

    /**
     * Fewest steps from start to goal, or -1 when unreachable.
     */
    private static int referenceHops(final Map<Integer, List<Integer>> adjacency, final int start, final int goal) {
        final var seen = new HashSet<Integer>();
        final var frontier = new ArrayDeque<Integer>();
        frontier.add(start);
        seen.add(start);
        int hops = 0;
        while (!frontier.isEmpty()) {
            for (int breadth = frontier.size(); breadth > 0; breadth--) {
                final int state = frontier.pollFirst();
                if (state == goal) {
                    return hops;
                }
                for (final int next : adjacency.getOrDefault(state, List.of())) {
                    if (seen.add(next)) {
                        frontier.add(next);
                    }
                }
            }
            hops++;
        }
        return -1;
    }

}