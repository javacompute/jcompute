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

import java.math.BigDecimal;
import java.math.BigInteger;

/// An exact rational number, backed by {@link java.math.BigInteger} numerator and
/// denominator. Instances are immutable and normalized: the denominator is always positive, and numerator and denominator are coprime,
/// so two instances with the same mathematical value are always `equals`.
///
/// This is the exact-arithmetic foundation of {@link LinearSolver#solveExact}, used e.g. by Advent of Code puzzles whose
/// coefficients are small integers, where floating point solvers would need epsilon-tolerance guesswork.
public record Rational(BigInteger numerator, BigInteger denominator) {

    public static final Rational ZERO = new Rational(BigInteger.ZERO, BigInteger.ONE);
    public static final Rational ONE = new Rational(BigInteger.ONE, BigInteger.ONE);

    public Rational {
        if(denominator.signum()==0)
            throw new ArithmeticException("denominator must not be zero");
        if(denominator.signum()<0) {
            numerator = numerator.negate();
            denominator = denominator.negate();
        }
        if(numerator.signum()!=0) {
            var gcd = numerator.gcd(denominator);
            if(gcd.equals(BigInteger.ONE)==false) {
                numerator = numerator.divide(gcd);
                denominator = denominator.divide(gcd);
            }
        } else {
            denominator = BigInteger.ONE;
        }
    }

    public static Rational of(final long value) {
        return new Rational(BigInteger.valueOf(value), BigInteger.ONE);
    }

    /// Returns the exact rational representation of the {@code double} value (the precise binary value, not a decimal approximation).
    public static Rational valueOf(final double value) {
        var decimal = new BigDecimal(value);
        var scale = decimal.scale();
        return scale >= 0
            ? new Rational(decimal.unscaledValue(), BigInteger.TEN.pow(scale))
            : new Rational(decimal.unscaledValue().multiply(BigInteger.TEN.pow(-scale)), BigInteger.ONE);
    }

    public Rational add(final Rational other) {
        return new Rational(
                numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
                denominator.multiply(other.denominator));
    }

    public Rational subtract(final Rational other) {
        return new Rational(
                numerator.multiply(other.denominator).subtract(other.numerator.multiply(denominator)),
                denominator.multiply(other.denominator));
    }

    public Rational multiply(final Rational other) {
        return new Rational(
                numerator.multiply(other.numerator),
                denominator.multiply(other.denominator));
    }

    public Rational divide(final Rational other) {
        if(other.numerator.signum()==0)
            throw new ArithmeticException("division by zero");
        return new Rational(
                numerator.multiply(other.denominator),
                denominator.multiply(other.numerator));
    }

    public Rational negate() {
        return new Rational(numerator.negate(), denominator);
    }

    /// Returns the signum of this value: {-1, 0, 1}.
    public int signum() {
        return numerator.signum();
    }

    /// Returns {@code true} if this value equals zero.
    public boolean isZero() {
        return numerator.signum()==0;
    }

    /// Returns {@code true} if this value has an exact integer representation.
    public boolean isInteger() {
        return denominator.equals(BigInteger.ONE);
    }

    /// Returns this value as an {@code int}; throws {@link ArithmeticException} if it is not an exact integer.
    public int intValueExact() {
        if(isInteger()==false)
            throw new ArithmeticException("not an integer: %s".formatted(this));
        return numerator.intValueExact();
    }

    /// Returns this value as a {@code long}; throws {@link ArithmeticException} if it is not an exact integer.
    public long longValueExact() {
        if(isInteger()==false)
            throw new ArithmeticException("not an integer: %s".formatted(this));
        return numerator.longValueExact();
    }

    @Override
    public String toString() {
        return isInteger()
            ? numerator.toString()
            : "%s/%s".formatted(numerator, denominator);
    }

}
