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

import java.util.function.Consumer;
import java.util.stream.Stream;

/// The four cardinal directions of a 2D grid, declared in clockwise order:
/// `UP`, `RIGHT`, `DOWN`, `LEFT`.
///
/// Each constant carries its unit step as a `Pos`; `UP` decreases `i`,
/// `RIGHT` increases `j`, `DOWN` increases `i` and `LEFT` decreases `j`.
public enum Dir {
    UP(-1, 0),
    RIGHT(0, 1),
    DOWN(1, 0),
    LEFT(0, -1);

    private static final Dir[] CLOCKWISE = values();

    private final Pos step;

    Dir(final int di, final int dj) {
        this.step = new Pos(di, dj);
    }

    /// The unit offset applied to a position when moving in this direction.
    public Pos step() {
        return step;
    }

    /// The direction facing the opposite way, e.g. `UP.opposite()` is `DOWN`.
    public Dir opposite() {
        return CLOCKWISE[(ordinal() + 2) % 4];
    }

    /// The direction 90 degrees counter-clockwise of this one,
    /// e.g. `UP.rotCCW()` is `LEFT`.
    public Dir rotCCW() {
        return CLOCKWISE[(ordinal() + 3) % 4];
    }

    /// The direction 90 degrees clockwise of this one,
    /// e.g. `UP.rotCW()` is `RIGHT`.
    public Dir rotCW() {
        return CLOCKWISE[(ordinal() + 1) % 4];
    }

    /// Stream directions in order UP, RIGHT, DOWN, LEFT.
    public static Stream<Dir> stream() {
        return Stream.of(CLOCKWISE);
    }

    /// Visits directions in order UP, RIGHT, DOWN, LEFT.
    public static void forEach(final Consumer<Dir> dirConsumer) {
        for (Dir dir : CLOCKWISE) {
			dirConsumer.accept(dir);
		}
    }
}