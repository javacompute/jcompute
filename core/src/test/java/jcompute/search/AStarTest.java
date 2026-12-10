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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AStarTest {

    record Position(int x, int y) {
    }

    @Test
    void prefersTheCheapRouteOverTheShortOne() {
        // 0 -1-> 1 -1-> 3 -1-> 4 costs 3, while 0 -5-> 2 -1-> 3 -1-> 4 costs 7
        final var steps = Map.of(
                0, Map.of(1, 1L),
                1, Map.of(3, 1L),
                2, Map.of(3, 1L),
                3, Map.of(4, 1L));
        final StateSpace<Integer> space = (state, visitor) ->
                steps.getOrDefault(state, Map.of()).forEach(visitor::visit);

        final var aStar = new AStar<>(space, state -> 0L);
        var outcome = aStar.findPath(0, state -> state == 4).orElseThrow();
        assertEquals(List.of(0, 1, 3, 4), outcome.path());
        assertEquals(3L, outcome.cost());
    }

    @Test
    void startStateMayAlreadyBeTheGoal() {
        final StateSpace<Integer> space = (state, visitor) -> {
        };
        final var aStar = new AStar<>(space);
        var outcome = aStar.findPath(7, state -> state == 7).orElseThrow();
        assertEquals(List.of(7), outcome.path());
        assertEquals(0L, outcome.cost());
    }

    @Test
    void unreachableGoalYieldsNoPathAndNoCost() {
        final StateSpace<Integer> space = (state, visitor) -> {
            if (state == 0) {
                visitor.visit(1, 1L);
            }
        };
        final var aStar = new AStar<>(space);
        assertTrue(aStar.findPath(0, state -> state == 42).isEmpty());
    }

    @Test
    void heuristicGuidesTheSearchWithoutChangingTheAnswer() {
        final var aStar = new AStar<>(gridSpace(5, 5), state -> 0L);
        final var guided = new AStar<>(gridSpace(5, 5),
                state -> (long) (Math.abs(state.x() - 4) + Math.abs(state.y() - 4)));

        final var start = new Position(0, 0);
        var outcome = aStar.findPath(start, state -> state.equals(new Position(4, 4))).orElseThrow();
        var outcomeGuided = guided.findPath(start, state -> state.equals(new Position(4, 4))).orElseThrow();

        assertEquals(outcome.cost(), outcomeGuided.cost());
        assertEquals(8L, outcomeGuided.cost());

        assertEquals(start, outcomeGuided.initialState());
        assertEquals(new Position(4, 4), outcomeGuided.goalState());
        var path = outcomeGuided.path();
        for (int i = 1; i < path.size(); i++) {
            final var previous = path.get(i - 1);
            final var current = path.get(i);
            final int manhattan = Math.abs(previous.x() - current.x()) + Math.abs(previous.y() - current.y());
            assertEquals(1, manhattan, "each step moves to a neighbouring position");
        }
    }

    @Test
    void goalTestMayAcceptAnyOfSeveralStates() {
        final var aStar = new AStar<>(gridSpace(3, 3), state -> 0L);
        var outcome = aStar.findPath(new Position(0, 0), state -> state.x() + state.y() >= 2)
                .orElseThrow();
        assertEquals(2L, outcome.cost());
    }

    // -- HELPER

    /**
     * Four-connected grid: each step to a neighboring position costs one.
     */
    private static StateSpace<Position> gridSpace(final int width, final int height) {
        return (state, visitor) -> {
            if (state.x() > 0) {
                visitor.visit(new Position(state.x() - 1, state.y()), 1L);
            }
            if (state.x() < width - 1) {
                visitor.visit(new Position(state.x() + 1, state.y()), 1L);
            }
            if (state.y() > 0) {
                visitor.visit(new Position(state.x(), state.y() - 1), 1L);
            }
            if (state.y() < height - 1) {
                visitor.visit(new Position(state.x(), state.y() + 1), 1L);
            }
        };
    }

}