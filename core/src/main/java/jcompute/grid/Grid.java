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

import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import jcompute.core.Shape;

/// A 2D grid of elements: a `Shape` giving the extent (`sizeI` rows, `sizeJ`
/// columns) paired with a row-major array of elements.
///
/// Positions are addressed via `Pos`; the global index of a position is
/// `shape.gid2d(pos.i(), pos.j())` = `i * sizeJ + j`, so iteration order
/// matches the memory layout of the backing array.
///
/// @param <T> element type
/// @param shape the extent of this grid, must be 2-dimensional
/// @param rowMajor the elements, `rowMajor[i][j]` for position `Pos(i, j)`
public record Grid<T>(Shape shape, T[][] rowMajor) {

	// -- CONSTRUCTORS

    public Grid {
        if(shape.dimensionCount() != 2)
			throw new IllegalArgumentException("Grid requires a 2D shape, got " + shape.dimensionCount() + "D");
    }

    public Grid(final T[][] rowMajor) {
        this(Shape.of(rowMajor.length, rowMajor[0].length), rowMajor);
    }

    @SuppressWarnings("unchecked")
	public Grid(final Shape shape, final Class<T> elementType) {
        this(shape, (T[][]) java.lang.reflect.Array.newInstance(
        		elementType, Math.toIntExact(shape.sizeI()), Math.toIntExact(shape.sizeJ())));
    }

    public Grid(final int sizeI, final int sizeJ, final Class<T> elementType) {
        this(Shape.of(sizeI, sizeJ), elementType);
    }

    // -- ACCESSORS

    /// The element at the given position, bounds-checked against the shape.
    /// Returns fallback if out of range.
    public T get(final int i, final int j, final T fallback) {
    	return shape.isInRange(i, j)
    			? rowMajor[i][j]
				: fallback;
    }

    /// The element at the given position, bounds-checked against the shape.
    /// Returns fallback if out of range.
    public T get(final Pos pos, final T fallback) {
        return get(pos.i(), pos.j(), fallback);
    }

    /// The element at the given position, bounds-checked against the shape.
    /// Returns fallback if out of range.
    public Optional<T> get(final int i, final int j) {
    	return shape.isInRange(i, j)
    			? Optional.ofNullable(rowMajor[i][j])
				: Optional.empty();
    }

    /// The element at the given position, bounds-checked against the shape.
    /// Returns fallback if out of range.
    public Optional<T> get(final Pos pos) {
        return get(pos.i(), pos.j());
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Returns whether operation was performed (was in range).
    public boolean set(final int i, final int j, final T value) {
    	if(!shape.isInRange(i, j))
    		return false;
        rowMajor[i][j] = value;
        return true;
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Returns whether operation was performed (was in range).
    public boolean set(final Pos pos, final T value) {
    	return set(pos.i(), pos.j(), value);
    }

    /// Visits all positions in memory-contiguous order: ascending global
    /// indices, `i` outermost and `j` innermost loop.
    public void forEach(final Consumer<Pos> onPos) {
        shape.forEachAsInt((i, j) -> onPos.accept(new Pos(i, j)));
    }

    /// Streams all positions in memory-contiguous order (see `forEach`).
    public Stream<Pos> streamPositions() {
        return shape.stream()
            .mapToObj(gid -> new Pos(
                    Math.toIntExact(shape.i2d(gid)),
                    Math.toIntExact(shape.j2d(gid))));
    }

}