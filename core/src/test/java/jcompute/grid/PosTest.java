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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jcompute.core.Shape;

class PosTest {

    @Test
    void arithmetic() {
        final var a = new Pos(1, 2);
        final var b = new Pos(3, -4);
        assertEquals(new Pos(4, -2), a.plus(b));
        assertEquals(new Pos(-2, 6), a.minus(b));
        assertEquals(new Pos(2, 4), a.times(2));
        assertEquals(new Pos(0, 0), a.minus(a));
    }

    @Test
    void movedInAllDirections() {
        final var p = new Pos(5, 5);
        assertEquals(new Pos(4, 5), p.moved(Dir.UP));
        assertEquals(new Pos(5, 6), p.moved(Dir.RIGHT));
        assertEquals(new Pos(6, 5), p.moved(Dir.DOWN));
        assertEquals(new Pos(5, 4), p.moved(Dir.LEFT));
        // the four unit steps sum to zero
        var q = p;
        for(var d : Dir.values()) {
            q = q.moved(d);
        }
        assertEquals(p, q);
    }

    @Test
    void insideAndGid() {
        final var shape = Shape.of(3, 5);
        assertTrue(new Pos(0, 0).inside(shape));
        assertTrue(new Pos(2, 4).inside(shape));
        assertFalse(new Pos(3, 0).inside(shape));
        assertFalse(new Pos(0, 5).inside(shape));
        assertFalse(new Pos(-1, 0).inside(shape));
        // row-major: gid = i * sizeJ + j
        assertEquals(14L, new Pos(2, 4).gid(shape));
        // gid round-trips through the shape
        final var pos = new Pos(2, 4);
        final long gid = pos.gid(shape);
        assertEquals(new Pos(
                Math.toIntExact(shape.i2d(gid)),
                Math.toIntExact(shape.j2d(gid))), pos);
    }
}