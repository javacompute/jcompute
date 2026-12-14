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

class DirTest {

    @Test
    void steps() {
        assertEquals(new Pos(-1, 0), Dir.UP.step());
        assertEquals(new Pos(0, 1), Dir.RIGHT.step());
        assertEquals(new Pos(1, 0), Dir.DOWN.step());
        assertEquals(new Pos(0, -1), Dir.LEFT.step());
    }

    @Test
    void oppositeAndTurns() {
        assertEquals(Dir.DOWN, Dir.UP.opposite());
        assertEquals(Dir.UP, Dir.DOWN.opposite());
        assertEquals(Dir.LEFT, Dir.RIGHT.opposite());
        // clockwise order: UP, RIGHT, DOWN, LEFT
        assertEquals(Dir.RIGHT, Dir.UP.rotCW());
        assertEquals(Dir.DOWN, Dir.RIGHT.rotCW());
        assertEquals(Dir.LEFT, Dir.DOWN.rotCW());
        assertEquals(Dir.UP, Dir.LEFT.rotCW());
        // counter-clockwise
        assertEquals(Dir.LEFT, Dir.UP.rotCCW());
        assertEquals(Dir.UP, Dir.RIGHT.rotCCW());
        assertEquals(Dir.RIGHT, Dir.DOWN.rotCCW());
        assertEquals(Dir.DOWN, Dir.LEFT.rotCCW());
        // four right turns return to the start
        var d = Dir.UP;
        for(var k = 0; k < 4; ++k) {
            d = d.rotCCW();
        }
        assertEquals(Dir.UP, d);
    }

    @Test
    void streamAndForEachVisitAllInOrder() {
        final var fromStream = Dir.UP.stream().toList();
        final var fromForEach = new ArrayList<Dir>();
        Dir.DOWN.forEach(d -> fromForEach.add(d));
        assertEquals(List.of(Dir.UP, Dir.RIGHT, Dir.DOWN, Dir.LEFT), fromStream);
        assertEquals(fromStream, fromForEach);
    }
}