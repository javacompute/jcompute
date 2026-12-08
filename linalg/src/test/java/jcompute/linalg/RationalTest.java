/*
 *  Licensed to the Apache Software Foundation (ASF) under one
 *  or more contributor license agreements.  See the NOTICE file
 *  distributed with this work for additional information
 *  regarding copyright ownership.  The ASF licenses this file
 *  to you under the Apache License, Version 2.0 (the
 *  "License"); you may not use this file except in compliance
 *  with the License. You may obtain a copy of the License at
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
package jcompute.linalg;

import java.math.BigInteger;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RationalTest {

    @Test
    void normalization() {
        assertEquals(new Rational(BigInteger.valueOf(1), BigInteger.valueOf(2)),
                new Rational(BigInteger.valueOf(2), BigInteger.valueOf(4)));
        assertEquals(new Rational(BigInteger.valueOf(1), BigInteger.valueOf(2)),
                new Rational(BigInteger.valueOf(-1), BigInteger.valueOf(-2)));
        assertEquals(new Rational(BigInteger.ZERO, BigInteger.ONE),
                new Rational(BigInteger.ZERO, BigInteger.valueOf(-7)));
        assertEquals(Rational.ONE, new Rational(BigInteger.TEN, BigInteger.TEN));
    }

    @Test
    void arithmetic() {
        final var half = new Rational(BigInteger.ONE, BigInteger.valueOf(2));
        final var third = new Rational(BigInteger.ONE, BigInteger.valueOf(3));
        assertEquals(new Rational(BigInteger.valueOf(5), BigInteger.valueOf(6)), half.add(third));
        assertEquals(new Rational(BigInteger.ONE, BigInteger.valueOf(6)), half.subtract(third));
        assertEquals(new Rational(BigInteger.ONE, BigInteger.valueOf(6)), half.multiply(third));
        assertEquals(new Rational(BigInteger.valueOf(3), BigInteger.valueOf(2)), half.divide(third));
        assertEquals(new Rational(BigInteger.valueOf(-1), BigInteger.valueOf(2)), half.negate());
        assertEquals(-1, half.negate().signum());
        assertEquals(0, Rational.ZERO.signum());
        assertEquals(1, half.add(half).signum());
    }

    @Test
    void divisionByZero() {
        assertThrows(ArithmeticException.class, () -> Rational.ONE.divide(Rational.ZERO));
        assertThrows(ArithmeticException.class, () -> new Rational(BigInteger.ONE, BigInteger.ZERO));
    }

    @Test
    void valueOfDouble() {
        assertEquals(new Rational(BigInteger.ONE, BigInteger.valueOf(2)), Rational.valueOf(0.5));
        assertEquals(new Rational(BigInteger.valueOf(3), BigInteger.valueOf(4)), Rational.valueOf(0.75));
        // 0.1 is not exactly 1/10 in binary; valueOf must give the precise binary value
        final var tenth = Rational.valueOf(0.1);
        assertFalse(tenth.equals(new Rational(BigInteger.ONE, BigInteger.valueOf(5))), "0.1 != 1/10 exactly in binary");
        // as a double, 0.1 is 3602879701896397 / 2^55
        assertEquals(new Rational(BigInteger.valueOf(3602879701896397L), BigInteger.valueOf(36028797018963968L)), tenth);
    }

    @Test
    void exactIntegerConversion() {
        assertEquals(2, Rational.of(2).intValueExact());
        assertEquals(2L, Rational.of(2).longValueExact());
        assertTrue(Rational.of(4).divide(Rational.of(2)).isInteger());
        final var third = new Rational(BigInteger.ONE, BigInteger.valueOf(3));
        assertFalse(third.isInteger());
        assertThrows(ArithmeticException.class, third::intValueExact);
        assertThrows(ArithmeticException.class, third::longValueExact);
    }

    @Test
    void toStringPrintsOnlyFractionsWhenNeeded() {
        assertEquals("2", Rational.of(2).toString());
        assertEquals("1/2", new Rational(BigInteger.ONE, BigInteger.valueOf(2)).toString());
        assertEquals("-1/2", new Rational(BigInteger.ONE, BigInteger.valueOf(-2)).toString());
    }

    @Test
    void valueEquality() {
        assertEquals(
                new Rational(BigInteger.valueOf(2), BigInteger.valueOf(4)),
                new Rational(BigInteger.valueOf(-1), BigInteger.valueOf(-2)));
        assertEquals(List.of(new Rational(BigInteger.ONE, BigInteger.TWO), Rational.of(3)),
                List.of(new Rational(BigInteger.valueOf(2), BigInteger.valueOf(4)), Rational.of(3)));
    }

}
