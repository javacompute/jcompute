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

import java.util.Collections;
import java.util.List;

/// The outcome of solving a system of linear equations, cf. {@link LinearSolver#solveExact}.
///
/// <h2>Solution space</h2>
///
/// The solutions of {@code A x = b} form an affine space: a particular solution plus the null space of
/// {@code A}. Its dimension is {@code variableCount - rank}; the columns of {@code A} that are <em>not</em>
/// pivot columns are the <em>free variables</em>, listed ascending by {@link #freeVariableColumns()}.
///
/// <h2>Determined variables</h2>
///
/// A variable may take more than one value across the solution space even if its column <em>is</em> a pivot
/// column: that happens when its pivot row has a nonzero coefficient on some free variable. {@link #isDetermined(int)}
/// answers exactly that question; {@link #determinedVariables()} lists all such variables ascending.
///
/// <h2>Particular solution</h2>
///
/// {@link #particularSolution()} pins every free variable to zero and reads off the pivot variables; it is the
/// solution a Gauss-Jordan elimination naturally produces. It is <em>not</em> necessarily the minimum-norm
/// solution (that would require an SVD or QR-based solver, cf. LAPACK's {@code gelsd}). For an inconsistent
/// system the list is empty, and {@link #consistent()} is {@code false}.
public record LinearSolution(
        boolean consistent,
        int rank,
        List<Integer> pivotColumns,
        List<Integer> freeVariableColumns,
        List<Integer> determinedVariables,
        List<Rational> particularSolution) {

    public LinearSolution {
        pivotColumns = List.copyOf(pivotColumns);
        freeVariableColumns = List.copyOf(freeVariableColumns);
        determinedVariables = List.copyOf(determinedVariables);
        particularSolution = List.copyOf(particularSolution);
    }

    /// Returns {@code true} if the variable at position {@code variableIndex} takes the same value in every
    /// solution of the system.
    public boolean isDetermined(final int variableIndex) {
        return Collections.binarySearch(determinedVariables, variableIndex) >= 0;
    }

    /// Returns the value of the variable at position {@code variableIndex} in the {@link #particularSolution()};
    /// throws {@code IndexOutOfBoundsException} if the system is inconsistent.
    public Rational valueOf(final int variableIndex) {
        return particularSolution.get(variableIndex);
    }

}
