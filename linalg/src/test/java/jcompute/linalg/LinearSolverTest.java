/*
 *  Licensed to the Apache Software Foundation (ASF) under one
 *  or more contributor license agreements.  See the NOTICE file
 *  distributed with this work for additional information
 *  regarding copyright ownership.  The ASF licenses this file
 *  to you under the Apache License, Version 2.0 (the
 *  "License"); you may not use this file except in compliance
 *  with the License. You may obtain a copy of the License at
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
package jcompute.linalg;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinearSolverTest {

    @Test
    void emptySystem() {
        // no equations at all: every variable is free, the system is consistent
        final var solution = LinearSolver.solveExact(new LinearSystem(3, List.of()));
        assertTrue(solution.consistent());
        assertEquals(0, solution.rank());
        assertEquals(List.of(), solution.pivotColumns());
        assertEquals(List.of(0, 1, 2), solution.freeVariableColumns());
        assertEquals(List.of(), solution.determinedVariables());
        assertEquals(List.of(Rational.ZERO, Rational.ZERO, Rational.ZERO), solution.particularSolution());
    }

    @Test
    void emptySystemWithNoVariables() {
        final var solution = LinearSolver.solveExact(new LinearSystem(0, List.of()));
        assertTrue(solution.consistent());
        assertEquals(0, solution.rank());
        assertEquals(List.of(), solution.particularSolution());
    }

    @Test
    void inconsistentSystem() {
        // x + y = 1 and x + y = 2 cannot both hold
        final var solution = LinearSolver.solveExact(LinearSystem.of(2,
                new long[] {1, 1, 1},
                new long[] {1, 1, 2}));
        assertFalse(solution.consistent());
        assertEquals(1, solution.rank());
        assertEquals(List.of(), solution.particularSolution());
        assertEquals(List.of(1), solution.freeVariableColumns());
    }

    @Test
    void uniqueSolution() {
        // x + y = 3, x - y = 1  =>  x = 2, y = 1
        final var solution = LinearSolver.solveExact(LinearSystem.of(2,
                new long[] {1, 1, 3},
                new long[] {1, -1, 1}));
        assertTrue(solution.consistent());
        assertEquals(2, solution.rank());
        assertEquals(List.of(0, 1), solution.pivotColumns());
        assertEquals(List.of(), solution.freeVariableColumns());
        assertEquals(List.of(0, 1), solution.determinedVariables());
        assertEquals(Rational.of(2), solution.valueOf(0));
        assertEquals(Rational.of(1), solution.valueOf(1));
        assertTrue(solution.isDetermined(0));
        assertTrue(solution.isDetermined(1));
    }

    @Test
    void underdeterminedSystem() {
        // x + y + z = 6 with only one equation: rank 1, two free columns, nothing determined
        final var solution = LinearSolver.solveExact(LinearSystem.of(3,
                new long[] {1, 1, 1, 6}));
        assertTrue(solution.consistent());
        assertEquals(1, solution.rank());
        assertEquals(List.of(0), solution.pivotColumns());
        assertEquals(List.of(1, 2), solution.freeVariableColumns());
        assertEquals(List.of(), solution.determinedVariables());
        assertFalse(solution.isDetermined(1));
        assertFalse(solution.isDetermined(2));
        // particular solution pins free variables to zero: x = 6, y = 0, z = 0
        assertEquals(Rational.of(6), solution.valueOf(0));
        assertEquals(Rational.ZERO, solution.valueOf(1));
    }

    @Test
    void determinedTargetInUnderdeterminedSystem() {
        // The shape of the day 7 puzzle: the system is underdetermined (variable G appears in no
        // equation, so its column is entirely free), yet X is pinned through a chain of equations:
        //   X - T = 0, T = 5  =>  X = 5, T = 5, G free
        final var solution = LinearSolver.solveExact(LinearSystem.of(3,
                new long[] {1, -1, 0, 0},   // X - T = 0
                new long[] {0, 1, 0, 5}));  // T = 5
        assertTrue(solution.consistent());
        assertEquals(2, solution.rank());
        assertEquals(List.of(0, 1), solution.pivotColumns());
        assertEquals(List.of(2), solution.freeVariableColumns());
        // X and T are determined; G is free
        assertTrue(solution.isDetermined(0));
        assertTrue(solution.isDetermined(1));
        assertFalse(solution.isDetermined(2));
        assertEquals(List.of(0, 1), solution.determinedVariables());
        assertEquals(Rational.of(5), solution.valueOf(0));
        assertEquals(Rational.of(5), solution.valueOf(1));
        assertEquals(Rational.ZERO, solution.valueOf(2));
    }

    @Test
    void underdeterminedTargetIsNotDetermined() {
        // X - G = 2 alone leaves both X and G free: X is NOT determined
        final var solution = LinearSolver.solveExact(LinearSystem.of(2,
                new long[] {1, -1, 2}));
        assertTrue(solution.consistent());
        assertEquals(1, solution.rank());
        assertEquals(List.of(1), solution.freeVariableColumns());
        assertEquals(List.of(), solution.determinedVariables());
        assertFalse(solution.isDetermined(0));
    }

    @Test
    void rationalCoefficients() {
        // (1/2)x + (1/3)y = 1, x - y = -1
        final var solution = LinearSolver.solveExact(new LinearSystem(2, List.of(
                new Rational(java.math.BigInteger.ONE, java.math.BigInteger.valueOf(2)),
                new Rational(java.math.BigInteger.ONE, java.math.BigInteger.valueOf(3)),
                Rational.ONE,
                Rational.ONE, Rational.of(-1), Rational.of(-1))));
        assertTrue(solution.consistent());
        assertEquals(2, solution.rank());
        // by hand: x - y = -1 => y = x + 1; x/2 + (x+1)/3 = 1 => 3x + 2x + 2 = 6 => 5x = 4 => x = 4/5
        assertEquals(new Rational(java.math.BigInteger.valueOf(4), java.math.BigInteger.valueOf(5)), solution.valueOf(0));
        assertEquals(new Rational(java.math.BigInteger.valueOf(9), java.math.BigInteger.valueOf(5)), solution.valueOf(1));
    }

    @Test
    void zeroRowsWithNonZeroRhsAreInconsistent() {
        // 0*x = 5 is already inconsistent, even alongside a perfectly solvable equation
        final var solution = LinearSolver.solveExact(LinearSystem.of(1,
                new long[] {0, 5},
                new long[] {1, 3}));
        assertFalse(solution.consistent());
        assertEquals(1, solution.rank());
    }

    @Test
    void rowAccessor() {
        final var system = LinearSystem.of(2,
                new long[] {1, 2, 3},
                new long[] {4, 5, 6});
        assertEquals(2, system.rowCount());
        assertEquals(List.of(Rational.of(1), Rational.of(2), Rational.of(3)), system.row(0));
        assertEquals(List.of(Rational.of(4), Rational.of(5), Rational.of(6)), system.row(1));
    }

    @Test
    void raggedRowsAreRejected() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> LinearSystem.of(2, new long[] {1, 2})); // row too short: needs 3 entries
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new LinearSystem(2, List.of(Rational.ONE, Rational.ONE))); // 2 entries, stride 3
    }

}
