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
import java.util.function.Function;
import java.util.stream.Stream;

import jcompute.core.Shape;
import jcompute.util.function.BiIntConsumer;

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

    public Grid(final Shape shape, final Class<T> elementType, final Function<Pos, T> generator) {
        this(shape, elementType);
        shape.forEachAsInt((i, j) -> rowMajor[i][j] = generator.apply(new Pos(i, j))); // skips range checking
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
    /// Throws {@link IndexOutOfBoundsException} if out of range.
    public T get(final int i, final int j) {
    	if(!shape.isInRange(i, j))
				throw new IndexOutOfBoundsException(
						"position (%d,%d) outside grid of shape %s".formatted(i, j, shape));
    	return rowMajor[i][j];
    }

    /// The element at the given position, bounds-checked against the shape.
    /// Throws {@link IndexOutOfBoundsException} if out of range.
    public T get(final Pos pos) {
        return get(pos.i(), pos.j());
    }

    /// The element at the given position, bounds-checked against the shape.
    /// Returns fallback if out of range.
    public Optional<T> lookup(final int i, final int j) {
    	return shape.isInRange(i, j)
    			? Optional.ofNullable(rowMajor[i][j])
				: Optional.empty();
    }

    /// Optionally the element at the given position,
    /// based on whether inside bounds and not null.
    public Optional<T> lookup(final Pos pos) {
        return lookup(pos.i(), pos.j());
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Throws {@link IndexOutOfBoundsException} if out of range.
    public void set(final int i, final int j, final T value) {
    	if(!shape.isInRange(i, j))
    		throw new IndexOutOfBoundsException(
					"position (%d,%d) outside grid of shape %s".formatted(i, j, shape));
        rowMajor[i][j] = value;
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Throws {@link IndexOutOfBoundsException} if out of range.
    public void set(final Pos pos, final T value) {
    	set(pos.i(), pos.j(), value);
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Calls onOutOfRange, if out of range.
    public void set(final int i, final int j, final T value, final BiIntConsumer onOutOfRange) {
    	if(!shape.isInRange(i, j)) {
    		onOutOfRange.accept(i, j);
    		return;
    	}
        rowMajor[i][j] = value;
    }

    /// Sets the element at the given position, bounds-checked against the shape.
    /// Calls onOutOfRange, if out of range.
    public void set(final Pos pos, final T value, final Consumer<Pos> onOutOfRange) {
    	set(pos.i(), pos.j(), value, (_, _)->onOutOfRange.accept(pos));
    }

    // -- TRAVERSAL

    public interface GridVisitor<T> {
        void accept(Pos at, T t);
    }

    /// Visits all positions in memory-contiguous order: ascending global
    /// indices, `i` outermost and `j` innermost loop.
    public void forEach(final GridVisitor<T> visitor) {
        shape.forEachAsInt((i, j) -> visitor.accept(new Pos(i, j), rowMajor[i][j])); // skips range checking
    }

    public <R> Grid<R> map(final Function<T, R> mapper, final Class<R> elementType) {
    	var grid = new Grid<>(shape, elementType);
    	shape.forEachAsInt((i, j) -> grid.rowMajor[i][j] = mapper.apply(rowMajor[i][j])); // skips range checking
    	return grid;
    }

    // -- MAPPING

    /// Streams all positions in memory-contiguous order (see `forEach`).
    public Stream<Pos> streamPositions() {
    	return shape().stream2dInt(Pos::new);
    }

    // -- TO STRING

	@Override
	public final String toString() {
		var sb = new StringBuilder();
		for(T[] row : rowMajor) {
			for(var t : row) {
				sb.append(t).append(' ');
			}
			sb.append(row).append("\n");
		}
		return sb.toString();
	}

}