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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jcompute.core.Shape;

class PosTest {

    @Test
    void arithmetic() {
        final var a = new Pos(1, 2);
        final var b = new Pos(3, -4);
        assertEquals(new Pos(4, -2), a.add(b));
        assertEquals(new Pos(-2, 6), a.subtract(b));
        assertEquals(new Pos(2, 4), a.multiply(2));
        assertEquals(new Pos(0, 0), a.subtract(a));
    }

    @Test
    void movedInAllDirections() {
        final var p = new Pos(5, 5);
        assertEquals(new Pos(4, 5), p.walk(Dir.UP));
        assertEquals(new Pos(5, 6), p.walk(Dir.RIGHT));
        assertEquals(new Pos(6, 5), p.walk(Dir.DOWN));
        assertEquals(new Pos(5, 4), p.walk(Dir.LEFT));
        // the four unit steps sum to zero
        var q = p;
        for(var d : Dir.values()) {
            q = q.walk(d);
        }
        assertEquals(p, q);
    }

    @Test
    void manhattanDistance() {
        assertEquals(0, new Pos(1, 2).manhattanDistance(new Pos(1, 2)));
        assertEquals(8, new Pos(1, 2).manhattanDistance(new Pos(3, -4))); // |1-3| + |2-(-4)|
        assertEquals(1, new Pos(0, 0).manhattanDistance(new Pos(0, 1)));
        assertEquals(1, new Pos(0, 0).manhattanDistance(new Pos(1, 0)));
        // symmetric
        assertEquals(new Pos(3, -4).manhattanDistance(new Pos(1, 2)),
                new Pos(1, 2).manhattanDistance(new Pos(3, -4)));
    }

    @Test
    void insideAndGid() {
        final var shape = Shape.of(3, 5);
        assertTrue(new Pos(0, 0).isInside(shape));
        assertTrue(new Pos(2, 4).isInside(shape));
        assertFalse(new Pos(3, 0).isInside(shape));
        assertFalse(new Pos(0, 5).isInside(shape));
        assertFalse(new Pos(-1, 0).isInside(shape));
        // row-major: gid = i * sizeJ + j
        assertEquals(14L, new Pos(2, 4).gid(shape));
        // gid round-trips through the shape
        final var pos = new Pos(2, 4);
        final long gid = pos.gid(shape);
        assertEquals(new Pos(
                Math.toIntExact(shape.i2d(gid)),
                Math.toIntExact(shape.j2d(gid))), pos);
    }

    @Test
    void componentWiseOperations() {
        final var a = new Pos(1, 2);
        assertEquals(new Pos(4, 0), a.add(3, -2));
        assertEquals(new Pos(-2, 4), a.subtract(3, -2));
        // apply combines this position and the operand component-wise
        assertEquals(new Pos(3, 2), a.apply(Math::max, 3, -2));
        assertEquals(new Pos(1, -2), a.apply(Math::min, 3, -2));
        assertEquals(new Pos(3, 2), a.apply(Math::max, new Pos(3, -4)));
    }

    @Test
    void floorDivAndFloorMod() {
        // floor division rounds towards negative infinity, unlike truncating /
        assertEquals(new Pos(-1, 2), new Pos(-1, 5).floorDiv(new Pos(3, 2)));
        // floor modulo takes the sign of the divisor
        assertEquals(new Pos(2, 1), new Pos(-1, 5).floorMod(new Pos(3, 2)));
        // positive operands agree with plain division and modulo
        assertEquals(new Pos(2, 2), new Pos(7, 5).floorDiv(new Pos(3, 2)));
        assertEquals(new Pos(1, 1), new Pos(7, 5).floorMod(new Pos(3, 2)));
    }

    @Test
    void walkShortcuts() {
        final var p = new Pos(5, 5);
        assertEquals(new Pos(4, 5), p.up());
        assertEquals(new Pos(5, 4), p.left());
        assertEquals(new Pos(5, 6), p.right());
        assertEquals(new Pos(6, 5), p.down());
        // shortcuts agree with walk(dir)
        assertEquals(p.walk(Dir.UP), p.up());
        assertEquals(p.walk(Dir.LEFT), p.left());
        assertEquals(p.walk(Dir.RIGHT), p.right());
        assertEquals(p.walk(Dir.DOWN), p.down());
        assertEquals(new Pos(0, 0), Pos.ORIGIN);
    }

    @Test
    void closedRangeCheck() {
        final var p = new Pos(2, 4);
        // the closed range includes the boundary, isInside excludes it
        assertTrue(p.isInsideZeroBasedClosedRange(2, 4));
        assertFalse(p.isInside(Shape.of(2, 4)));
        assertFalse(p.isInsideZeroBasedClosedRange(1, 4));
        assertFalse(p.isInsideZeroBasedClosedRange(2, 3));
        assertFalse(new Pos(-1, 0).isInsideZeroBasedClosedRange(2, 2));
    }
}