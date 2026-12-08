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
package jcompute.graph;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * Growable list of {@code int} values; implementation detail of the graph kernel.
 */
final class IntList {

    private int[] values;
    private int size;

    IntList() {
        this(4);
    }

    IntList(final int initialCapacity) {
        this.values = new int[Math.max(1, initialCapacity)];
    }

    IntList(final int[] copyFrom) {
        this.values = Arrays.copyOf(copyFrom, copyFrom.length);
        this.size = copyFrom.length;
    }

    void add(final int value) {
        if (size == values.length) {
            values = Arrays.copyOf(values, 2 * size);
        }
        values[size++] = value;
    }

    boolean addUnique(final int value) {
        if (indexOf(value) >= 0) {
            return false;
        }
        add(value);
        return true;
    }

    int size() {
        return size;
    }

    boolean isEmpty() {
        return size == 0;
    }

    boolean isNotEmpty() {
        return size > 0;
    }

    int get(final int index) {
        return values[index];
    }

    int indexOf(final int value) {
        for (int i = 0; i < size; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return -1;
    }

    IntStream stream() {
        return Arrays.stream(values, 0, size);
    }

    int[] toArray() {
        return Arrays.copyOf(values, size);
    }

}
