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
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jcompute.core.Shape;

class GridTest {

    @Test
    void getSet() {
        final var grid = new Grid<>(Shape.of(3, 5), new Integer[3][5]);
        grid.set(new Pos(1, 2), 7);
        assertEquals(7, grid.get(new Pos(1, 2)).orElseThrow());
        // row-major: gid of Pos(1, 2) is 1 * 5 + 2
        assertEquals(7L, new Pos(1, 2).gid(grid.shape()));
        assertThrows(NoSuchElementException.class, () -> grid.get(new Pos(3, 0)).orElseThrow());
        assertThrows(NoSuchElementException.class, () -> grid.get(new Pos(0, 5)).orElseThrow());
        assertFalse(grid.set(new Pos(-1, 0), 1));
    }

    @Test
    void forEachVisitsRowMajor() {
        final var grid = new Grid<>(Shape.of(2, 3), new Character[2][3]);
        final List<Pos> visited = new ArrayList<>();
        grid.forEach(visited::add);
        assertEquals(List.of(
                new Pos(0, 0), new Pos(0, 1), new Pos(0, 2),
                new Pos(1, 0), new Pos(1, 1), new Pos(1, 2)), visited);
    }

    @Test
    void positionsStreamMatchesForEach() {
        final var grid = new Grid<>(Shape.of(2, 3), new Character[2][3]);
        final List<Pos> fromStream = grid.streamPositions().toList();
        final List<Pos> fromForEach = new ArrayList<>();
        grid.forEach(fromForEach::add);
        assertEquals(fromForEach, fromStream);
    }

    @Test
    void rejectsNon2dShape() {
        assertThrows(IllegalArgumentException.class,
                () -> new Grid<Integer>(Shape.of(3), new Integer[3][]));
        assertThrows(IllegalArgumentException.class,
                () -> new Grid<Integer>(Shape.of(2, 3, 4), new Integer[2][3]));
    }
}