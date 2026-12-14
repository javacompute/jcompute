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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jcompute.core.Shape;

class GridTest {

    @Test
    void getSet() {
        final var grid = new Grid<>(Shape.of(3, 5), new Integer[3][5]);
        grid.set(new Pos(1, 2), 7);
        assertEquals(7, grid.get(new Pos(1, 2)));
        // row-major: gid of Pos(1, 2) is 1 * 5 + 2
        assertEquals(7L, new Pos(1, 2).gid(grid.shape()));
        assertThrows(IndexOutOfBoundsException.class, () -> grid.get(new Pos(3, 0)));
        assertThrows(IndexOutOfBoundsException.class, () -> grid.get(new Pos(0, 5)));
        assertThrows(IndexOutOfBoundsException.class, () -> grid.set(new Pos(-1, 0), 1));
    }

    @Test
    void forEachVisitsRowMajor() {
        final var grid = new Grid<>(Shape.of(2, 3), new Character[2][3]);
        final List<Pos> visited = new ArrayList<>();
        grid.forEach((at, _)->visited.add(at));
        assertEquals(List.of(
                new Pos(0, 0), new Pos(0, 1), new Pos(0, 2),
                new Pos(1, 0), new Pos(1, 1), new Pos(1, 2)), visited);
    }

    @Test
    void positionsStreamMatchesForEach() {
        final var grid = new Grid<>(Shape.of(2, 3), new Character[2][3]);
        final List<Pos> fromStream = grid.streamPositions().toList();
        final List<Pos> fromForEach = new ArrayList<>();
        grid.forEach((at, _)->fromForEach.add(at));
        assertEquals(fromForEach, fromStream);
    }

    @Test
    void rejectsNon2dShape() {
        assertThrows(IllegalArgumentException.class,
                () -> new Grid<Integer>(Shape.of(3), new Integer[3][]));
        assertThrows(IllegalArgumentException.class,
                () -> new Grid<Integer>(Shape.of(2, 3, 4), new Integer[2][3]));
    }

    @Test
    void arrayAndClassConstructors() {
        // Grid(T[][]) derives the shape from the array
        final var fromArray = new Grid<>(new Integer[2][3]);
        assertEquals(Shape.of(2, 3), fromArray.shape());
        // Class-based constructors allocate a null-filled array
        final var viaShape = new Grid<>(Shape.of(2, 3), Integer.class);
        assertNull(viaShape.get(new Pos(0, 0)));
        viaShape.set(new Pos(1, 2), 7);
        assertEquals(7, viaShape.get(new Pos(1, 2)));
        final var viaDims = new Grid<>(2, 3, Integer.class);
        assertEquals(Shape.of(2, 3), viaDims.shape());
        assertEquals(Optional.empty(), viaDims.lookup(new Pos(1, 2)));
    }

    @Test
    void getWithFallback() {
        final var grid = new Grid<>(Shape.of(2, 3), new Integer[2][3]);
        grid.set(new Pos(1, 2), 7);
        assertEquals(7, grid.get(new Pos(1, 2), -1));
        assertEquals(-1, grid.get(new Pos(3, 0), -1)); // outside bounds
        assertEquals(-1, grid.get(0, 5, -1));          // outside bounds
    }

    @Test
    void lookupWrapsElement() {
        final var grid = new Grid<>(Shape.of(2, 3), new Integer[2][3]);
        grid.set(new Pos(0, 1), 5);
        assertEquals(Optional.of(5), grid.lookup(new Pos(0, 1)));
        assertEquals(Optional.of(5), grid.lookup(0, 1));
        assertEquals(Optional.empty(), grid.lookup(new Pos(2, 0))); // outside bounds
        assertEquals(Optional.empty(), grid.lookup(new Pos(0, 0))); // null element
    }

    @Test
    void setWithOutOfRangeCallback() {
        final var grid = new Grid<>(Shape.of(2, 3), new Integer[2][3]);
        final var visited = new ArrayList<Pos>();
        grid.set(new Pos(3, 0), 1, visited::add);                 // Consumer<Pos> overload
        grid.set(0, 5, 2, (i, j) -> visited.add(new Pos(i, j)));  // BiIntConsumer overload
        assertEquals(List.of(new Pos(3, 0), new Pos(0, 5)), visited);
        // an in-range set does not invoke the callback
        grid.set(new Pos(0, 0), 9, visited::add);
        assertEquals(2, visited.size());
        assertEquals(9, grid.get(new Pos(0, 0)));
    }

    @Test
    void mapChangesElementType() {
        final var grid = new Grid<>(2, 3, Integer.class);
        grid.set(new Pos(1, 2), 7);
        final var mapped = grid.map(x -> x == null ? "." : x.toString(), String.class);
        assertEquals(Shape.of(2, 3), mapped.shape());
        assertEquals("7", mapped.get(new Pos(1, 2)));
        assertEquals(".", mapped.get(new Pos(0, 0)));
        // map is pure: the source grid is unchanged
        assertEquals(7, grid.get(new Pos(1, 2)));
    }
}