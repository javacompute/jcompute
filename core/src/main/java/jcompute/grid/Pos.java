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
package jcompute.grid;

import jcompute.core.Shape;

/// A position in a 2D integer grid: a lattice point given by the pair
/// `{i, j}`.
///
/// The components follow the row-major convention of `Shape`: `i` is the row
/// (slowest varying) coordinate, `j` the column (fastest varying) coordinate.
/// Positions are points of an affine space: they support translation (`plus`,
/// `minus`), scaling (`times`) and movement along a `Dir`.
///
/// @param i row coordinate, increasing downwards (`Dir.UP` decreases it)
/// @param j column coordinate, increasing rightwards (`Dir.RIGHT` increases it)
public value record Pos(int i, int j) {

    /// The position `{0, 0}`.
    public final static Pos ORIGIN = new Pos(0, 0);

    /// Translates this position by the given offset.
    public Pos plus(final Pos operand) {
        return new Pos(i + operand.i, j + operand.j);
    }

    /// Translates this position by the negated given offset.
    public Pos minus(final Pos operand) {
        return new Pos(i - operand.i, j - operand.j);
    }

    /// Scales both components by the given factor.
    public Pos times(final int factor) {
        return new Pos(i * factor, j * factor);
    }

    /// Moves this position one step in the given direction.
    public Pos moved(final Dir dir) {
        return plus(dir.step());
    }

    /// Whether this position lies within the bounds of the given shape,
    /// i.e. `0 <= i < sizeI` and `0 <= j < sizeJ`.
    public boolean inside(final Shape shape) {
        return 0 <= i && i < shape.sizeI() && 0 <= j && j < shape.sizeJ();
    }

    /// The global (row-major) index of this position within the given shape:
    /// `i * sizeJ + j`, see `Shape.gid2d`.
    public long gid(final Shape shape) {
        return shape.gid2d(i, j);
    }
}