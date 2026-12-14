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
package jcompute.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.util.function.LongConsumer;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import jcompute.util.exception.JComputeException;
import jcompute.util.function.BiIntConsumer;
import jcompute.util.function.BiIntFunction;
import jcompute.util.function.BiLongConsumer;
import jcompute.util.function.BiLongFunction;
import jcompute.util.function.TriLongConsumer;
import jcompute.util.io.LongMarshaller;

/**
 * Describes the shape (dimensions) and size of a multi-dimensional array:
 * a tuple of {@code long}s where each element gives the length of the
 * corresponding dimension.
 *
 * <p>Shapes support up to three dimensions, addressed as
 * {@link #sizeI()}, {@link #sizeJ()} and {@link #sizeK()}. The global index (gid)
 * of an element is computed row-major: for a 2D shape it is {@code i * sizeY + j},
 * see {@link #gid2d(long, long)}; for a 3D shape {@code (i * sizeY + j) * sizeZ + k},
 * see {@link #gid3d(long, long, long)}. In other words {@code i} is the slowest
 * varying and {@code j}/{@code k} the fastest varying dimension.</p>
 *
 * <p>All visit methods ({@code forEach*}) iterate in memory-contiguous order,
 * that is they visit gids ascending from 0 to ({@link #totalSize()} - 1),
 * with {@code i} as outermost and the last present dimension as innermost loop.</p>
 *
 * @param dimensionCount the number of dimensions, in [0..3]
 * @param totalSize the product of all dimension sizes
 * @param sizeI length of the first (slowest varying) dimension
 * @param sizeJ length of the second dimension, zero if {@code dimensionCount < 2}
 * @param sizeK length of the third dimension, zero if {@code dimensionCount < 3}
 */
public value record Shape(int dimensionCount, long totalSize, long sizeI, long sizeJ, long sizeK)
implements Serializable {

    public static Shape empty() {
        return new Shape(0, 0, 0, 0, 0);
    }

    public static Shape of(final long size) {
        return new Shape(1, size, size, 0, 0);
    }

    public static Shape of(final long sizeI, final long sizeJ) {
        return new Shape(2, Math.multiplyExact(sizeI, sizeJ), sizeI, sizeJ, 0);
    }

    public static Shape of(final long sizeI, final long sizeJ, final long sizeK) {
        return new Shape(3,
                Math.multiplyExact(Math.multiplyExact(sizeI, sizeJ), sizeK), sizeI, sizeJ, sizeK);
    }

    /**
     * Returns the global indices as {@link LongStream} ranging from zero up to ({@link #totalSize} - 1).
     * @return 0..(totalSize-1)
     */
    public LongStream stream() {
        return LongStream.range(0, totalSize());
    }
    public <T> Stream<T> stream2d(final BiLongFunction<T> biMapper) {
        return stream()
            .mapToObj(gid->biMapper.applyAsLong(i2d(gid), j2d(gid)));
    }
    public <T> Stream<T> stream2dInt(final BiIntFunction<T> biMapper) {
        return stream()
            .mapToObj(gid->biMapper.applyAsInt(Math.toIntExact(i2d(gid)), Math.toIntExact(j2d(gid))));
    }

    /**
     * Visits the global indices from zero up to ({@link #totalSize} - 1).
     * @return this
     */
    public Shape forEach(final LongConsumer onIndex) {
        final long end = totalSize();
        for(long i = 0L; i<end; ++i) {
            onIndex.accept(i);
        }
        return this;
    }

    /**
     * Visits the global indices from offset up to (offset + size - 1).
     * @return this
     */
    public Shape forEach(final long offset, final long size, final LongConsumer onIndex) {
        long end = offset + size;
        for(long i = offset; i<end; ++i) {
            onIndex.accept(i);
        }
        return this;
    }

    /**
     * Visits all indices of up to two dimensions in memory-contiguous order
     * (ascending global indices, {@code i} outermost).
     * @param onIndex callback receiving the 1st and 2nd dimension index;
     *                receives zero for any dimension that is not present
     */
    public void forEachAsInt(final BiIntConsumer onIndex) {
    	final int upperI = Math.toIntExact(sizeI);
        switch (dimensionCount) {
        case 1: {
            for(int i = 0; i<upperI; ++i) {
                onIndex.accept(i, 0);
            }
            return;
        }
        case 2: {
        	final int upperJ = Math.toIntExact(sizeJ);
            for(int i = 0; i<upperI; ++i) {
            	for(int j = 0; j<upperJ; ++j) {
                    onIndex.accept(i, j);
                }
            }
            return;
        }
        default:
            throw new IllegalArgumentException("Unexpected value: " + dimensionCount);
        }
    }

    /**
     * Visits all indices of up to two dimensions in memory-contiguous order
     * (ascending global indices, {@code i} outermost).
     * @param onIndex callback receiving the 1st and 2nd dimension index;
     *                receives zero for any dimension that is not present
     */
    public void forEach(final BiLongConsumer onIndex) {
        switch (dimensionCount) {
        case 1: {
            for(long i = 0L; i<sizeI; ++i) {
                onIndex.accept(i, 0L);
            }
            return;
        }
        case 2: {
            for(long i = 0L; i<sizeI; ++i) {
            	for(long j = 0L; j<sizeJ; ++j) {
                    onIndex.accept(i, j);
                }
            }
            return;
        }
        default:
            throw new IllegalArgumentException("Unexpected value: " + dimensionCount);
        }
    }

    /**
     * Visits all indices of up to three dimensions in memory-contiguous order
     * (ascending global indices, {@code i} outermost).
     * @param onIndex callback receiving the 1st, 2nd and 3rd dimension index;
     *                receives zero for any dimension that is not present
     */
    public void forEach(final TriLongConsumer onIndex) {
        switch (dimensionCount) {
        case 1: {
            for(long i = 0L; i<sizeI; ++i) {
                onIndex.accept(i, 0L, 0L);
            }
            return;
        }
        case 2: {
            for(long i = 0L; i<sizeI; ++i) {
                for(long j = 0L; j<sizeJ; ++j) {
                    onIndex.accept(i, j, 0L);
                }
            }
            return;
        }
        case 3: {
            for(long i = 0L; i<sizeI; ++i) {
                for(long j = 0L; j<sizeJ; ++j) {
                    for(long k = 0L; k<sizeK; ++k) {
                        onIndex.accept(i, j, k);
                    }
                }
            }
            return;
        }
        default:
            throw new IllegalArgumentException("Unexpected value: " + dimensionCount);
        }
    }


    // -- RANGE CHECKS

    public boolean isInRange(final long ...v) {
        return switch (dimensionCount) {
            case 1-> 0<=v[0] && v[0]<sizeI;
            case 2-> 0<=v[0] && v[0]<sizeI && 0<=v[1] && v[1]<sizeJ;
            case 3-> 0<=v[0] && v[0]<sizeI && 0<=v[1] && v[1]<sizeJ && 0<=v[2] && v[2]<sizeK;
            default -> throw new IllegalArgumentException("Unexpected dimensionCount: " + dimensionCount);
        };
    }

    // -- IO

    /**
     * Writes this shape to given stream: a single byte for the dimension count,
     * followed by one {@code long} per present dimension size.
     * @param out destination stream, not closed on completion
     */
    public void write(final OutputStream out) {
        try {
            out.write(dimensionCount);
            if(dimensionCount==0) return;
            var marshaller = new LongMarshaller(1);
            marshaller.write(sizeI, out);
            if(dimensionCount>1) {
                marshaller.write(sizeJ, out);
            }
            if(dimensionCount>2) {
                marshaller.write(sizeK, out);
            }
        } catch (IOException e) {
            throw JComputeException.wrap(e);
        }
    }

    /**
     * Reads a shape that was written by {@link #write(OutputStream)}.
     * @param in source stream, not closed on completion
     */
    public static Shape read(final InputStream in) {
        try {
            final int dimensionCount = in.read();
            if(dimensionCount==0) return empty();
            var marshaller = new LongMarshaller(1);
            if(dimensionCount==1)
                return Shape.of(
                        marshaller.read(in));
            if(dimensionCount==2)
                return Shape.of(
                        marshaller.read(in),
                        marshaller.read(in));
            if(dimensionCount==3)
                return Shape.of(
                        marshaller.read(in),
                        marshaller.read(in),
                        marshaller.read(in));
            throw new IllegalArgumentException("Unexpected value: " + dimensionCount);
        } catch (IOException e) {
            throw JComputeException.wrap(e);
        }
    }

    // -- INDEX CONVERSION

    /**
     * Return the global index for given 2d index (i,j).
     */
    public long gid2d(final long i, final long j) {
        return i * sizeJ() + j;
    }

    /**
     * Return the global index for given 3d index (i,j,k).
     */
    public long gid3d(final long i, final long j, final long k) {
        return ( i * sizeJ() + j ) * sizeK() + k;
    }

    /**
     * Recovers i from global index respecting 2d index (i,j).
     */
    public long i2d(final long gid) {
        return Math.floorDiv(gid, sizeJ());
    }

    /**
     * Recovers j from global index respecting 2d index (i,j).
     */
    public long j2d(final long gid) {
        return Math.floorMod(gid, sizeJ());
    }

}

