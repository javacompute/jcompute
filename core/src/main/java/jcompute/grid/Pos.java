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
import jcompute.util.function.BiIntOperator;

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

    // -- ARITHMETIC

    /// Translates this position by the given offset.
    public Pos add(final int i, final int j) {
        return new Pos(this.i + i, this.j + j);
    }
    /// Translates this position by the given offset.
    public Pos add(final Pos operand) {
        return new Pos(i + operand.i, j + operand.j);
    }

    /// Translates this position by the negated given offset.
    public Pos subtract(final int i, final int j) {
        return new Pos(this.i - i, this.j - j);
    }
    /// Translates this position by the negated given offset.
    public Pos subtract(final Pos operand) {
        return new Pos(i - operand.i, j - operand.j);
    }

    /// Scales both components by the given factor.
    public Pos multiply(final int factor) {
        return new Pos(i * factor, j * factor);
    }

    /// Translates this position by the negated given offset.
    public Pos apply(final BiIntOperator operator, final int i, final int j) {
        return new Pos(operator.applyAsInt(this.i, i), operator.applyAsInt(this.j, j));
    }
    /// Translates this position by the negated given offset.
    public Pos apply(final BiIntOperator operator, final Pos operand) {
        return new Pos(operator.applyAsInt(i, operand.i), operator.applyAsInt(j, operand.j));
    }

    public Pos floorDiv(final Pos operand) {
        return apply(Math::floorDiv, operand);
    }
    public Pos floorMod(final Pos operand) {
        return apply(Math::floorMod, operand);
    }
    public Pos floorDiv(final int i, final int j) {
        return new Pos(Math.floorDiv(this.i, i), Math.floorDiv(this.j, j));
    }
    public Pos floorMod(final int i, final int j) {
        return new Pos(Math.floorMod(this.i, i), Math.floorMod(this.j, j));
    }

    // -- DISTANCE METRIC

    /// The taxicab (Manhattan) distance to another position:
    /// `|i - other.i| + |j - other.j|`. This is the canonical admissible
    /// heuristic for A* search on a grid with unit step costs.
    public int manhattanDistance(final int i, final int j) {
    	return Math.abs(i - this.i) + Math.abs(j - this.j);
    }

    /// The taxicab (Manhattan) distance to another position:
    /// `|i - other.i| + |j - other.j|`. This is the canonical admissible
    /// heuristic for A* search on a grid with unit step costs.
    public int manhattanDistance(final Pos other) {
    	return Math.abs(i - other.i) + Math.abs(j - other.j);
    }

    // -- WALK

    /// Walks from this position one step in the given direction.
    public Pos walk(final Dir dir) { return add(dir.step()); }
    /// Short for walk(UP)
    public Pos up() 	{ return add(Dir.UP.step()); }
    /// Short for walk(LEFT)
    public Pos left() 	{ return add(Dir.LEFT.step()); }
    /// Short for walk(RIGHT)
    public Pos right() 	{ return add(Dir.RIGHT.step()); }
    /// Short for walk(DOWN)
    public Pos down() 	{ return add(Dir.DOWN.step()); }

    // -- RANGE CHECKING

    /// Whether this position lies within the bounds of the given shape,
    /// i.e. `0 <= i < sizeI` and `0 <= j < sizeJ`.
    public boolean isInside(final Shape shape) {
        return 0 <= i && i < shape.sizeI() && 0 <= j && j < shape.sizeJ();
    }

    /// Whether this position lies within the bounds of {(0..maxI),(0..maxJ)}
    public boolean isInsideZeroBasedClosedRange(final int maxI, final int maxJ) {
        return 0 <= i && i <= maxI && 0 <= j && j <= maxJ;
    }

    // -- GLOBAL ID

    /// The global (row-major) index of this position within the given shape:
    /// `i * sizeJ + j`, see `Shape.gid2d`.
    public long gid(final Shape shape) {
        return shape.gid2d(i, j);
    }
}