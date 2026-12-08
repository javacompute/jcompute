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

import java.util.ArrayList;

import lombok.experimental.UtilityClass;

/// Solvers for systems of linear equations, cf. {@link LinearSystem}.
///
/// <h2>Exact solving</h2>
///
/// {@link #solveExact} performs Gauss-Jordan elimination over the rationals ({@link Rational}), so results
/// are exact: no epsilon-tolerance guesswork, no rounding. For systems with small integer coefficients --
/// e.g. Advent of Code puzzle inputs -- this is both the simplest and the most trustworthy option.
@UtilityClass
public class LinearSolver {

    /// Solves {@code A x = b} exactly: Gauss-Jordan elimination with partial pivoting over the rationals.
    ///
    /// The result reports whether the system is consistent, its rank, the pivot and free columns, the
    /// variables that are determined across the whole solution space, and a particular solution with all
    /// free variables pinned to zero. See {@link LinearSolution}.
    public static LinearSolution solveExact(final LinearSystem system) {
        final int m = system.rowCount();
        final int n = system.variableCount();

        // working copy, reduced to reduced row echelon form in place
        final var mat = new Rational[m][n + 1];
        for (int i = 0; i < m; ++i) {
            final var row = system.row(i);
            for (int j = 0; j <= n; ++j) {
				mat[i][j] = row.get(j);
			}
        }

        final int[] pivotColOfRow = new int[m];
        int row = 0; // the echelon front: rows [0, row) are pivot rows
        for (int col = 0; col < n && row < m; ++col) {
            // find a pivot: first row at or after the front with a nonzero in this column
            int pivotRow = -1;
            for (int r = row; r < m; ++r)
                if (mat[r][col].isZero() == false) {
                    pivotRow = r;
                    break;
                }
            if (pivotRow < 0) {
				continue; // no pivot in this column: it is a free column
			}

            // bring the pivot row to the echelon front
            if (pivotRow != row) {
                final var tmp = mat[pivotRow];
                mat[pivotRow] = mat[row];
                mat[row] = tmp;
            }

            // normalize the pivot row; entries left of `col` are zero in this row
            // (processed pivot columns were cleared from it, free columns are all-zero below the front),
            // so the update can start at `col`
            final var pr = mat[row];
            final var pivot = pr[col];
            for (int j = col; j <= n; ++j) {
				pr[j] = pr[j].divide(pivot);
			}

            // clear this column from all other rows
            for (int r = 0; r < m; ++r) {
                if (r == row) {
					continue;
				}
                final var factor = mat[r][col];
                if (factor.isZero()) {
					continue;
				}
                final var rr = mat[r];
                for (int j = col; j <= n; ++j) {
					rr[j] = rr[j].subtract(factor.multiply(pr[j]));
				}
            }
            pivotColOfRow[row++] = col;
        }

        // rows [row, m) now have an all-zero coefficient part; they are contradictory iff their rhs is nonzero
        final int rank = row;
        boolean consistent = true;
        for (int r = rank; r < m; ++r)
            if (mat[r][n].isZero() == false) {
                consistent = false;
                break;
            }

        final var isPivotColumn = new boolean[n];
        for (int r = 0; r < rank; ++r) {
			isPivotColumn[pivotColOfRow[r]] = true;
		}
        final var pivotColumns = new ArrayList<Integer>(rank);
        final var freeVariableColumns = new ArrayList<Integer>(n - rank);
        for (int c = 0; c < n; ++c)
            if (isPivotColumn[c]) {
				pivotColumns.add(c);
			} else {
				freeVariableColumns.add(c);
			}

        // a pivot-column variable is determined iff its pivot row has no support on the free columns:
        // its value is then the rhs of that row, independent of the free variables
        final var determinedVariables = new ArrayList<Integer>();
        for (int r = 0; r < rank; ++r) {
            final var pr = mat[r];
            boolean determined = true;
            for (int f : freeVariableColumns)
                if (pr[f].isZero() == false) {
                    determined = false;
                    break;
                }
            if (determined) {
				determinedVariables.add(pivotColOfRow[r]);
			}
        }

        // particular solution: free variables pinned to zero, pivot variables read off their pivot rows
        final var particularSolution = new ArrayList<Rational>(n);
        if (consistent) {
            for (int c = 0; c < n; ++c) {
				particularSolution.add(Rational.ZERO);
			}
            for (int r = 0; r < rank; ++r) {
				particularSolution.set(pivotColOfRow[r], mat[r][n]);
			}
        }

        return new LinearSolution(
                consistent,
                rank,
                pivotColumns,
                freeVariableColumns,
                determinedVariables,
                particularSolution);
    }

}
