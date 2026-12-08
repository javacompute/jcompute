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

/// A system of linear equations {@code A x = b} over the rationals.
///
/// The system is described by {@code m} rows, each of which holds {@code variableCount + 1} entries:
/// the {@code variableCount} coefficients of one equation, followed by its right-hand side. Rows are
/// stored flat in row-major order, so row {@code i} occupies the range
/// {@code [i * (variableCount + 1), (i + 1) * (variableCount + 1))} of {@link #rows()}.
///
/// This is a value object: two instances with equal components behave identically.
public record LinearSystem(
        int variableCount,
        List<Rational> rows) {

    public LinearSystem {
        if(variableCount < 0)
            throw new IllegalArgumentException("variableCount must not be negative: %d".formatted(variableCount));
        if(rows.size() % (variableCount + 1) != 0)
            throw new IllegalArgumentException(
                    "row size mismatch: %d entries are not a multiple of variableCount+1 = %d"
                    .formatted(rows.size(), variableCount + 1));
        rows = List.copyOf(rows);
    }

    /// Creates a system from an augmented matrix: {@code augmented[i]} holds the coefficients of row
    /// {@code i} followed by its right-hand side, i.e. each row has length {@code variableCount + 1}.
    /// An empty augmented matrix describes the empty system over {@code variableCount} variables.
    public static LinearSystem of(
            final int variableCount,
            final long[]... augmented) {
        final var rows = new Rational[augmented.length * (variableCount + 1)];
        for(int r = 0; r < augmented.length; ++r) {
            final var row = augmented[r];
            if(row.length != variableCount + 1)
                throw new IllegalArgumentException(
                        "row %d has length %d, expected %d".formatted(r, row.length, variableCount + 1));
            for(int c = 0; c <= variableCount; ++c)
                rows[r * (variableCount + 1) + c] = Rational.of(row[c]);
        }
        return new LinearSystem(variableCount, List.of(rows));
    }

    /// Returns the number of equations (rows) of this system.
    public int rowCount() {
        return rows.size() / (variableCount + 1);
    }

    /// Returns row {@code rowIndex} as an immutable list of {@code variableCount + 1} entries:
    /// the coefficients followed by the right-hand side.
    public List<Rational> row(final int rowIndex) {
        final int stride = variableCount + 1;
        return rows.subList(rowIndex * stride, (rowIndex + 1) * stride);
    }

}
