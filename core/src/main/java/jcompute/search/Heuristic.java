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
package jcompute.search;

/**
 * Estimates the cost still to pay on the cheapest route from a state
 * to the goal, which is what turns a blind search into A*.
 * <p>
 * An estimate that never overshoots (admissible) keeps the search
 * optimal but may revisit states; an estimate that also never increases
 * faster than the steps themselves (consistent) keeps it optimal and
 * lets each state be settled once.
 * <p>
 * The zero heuristic, {@code state -> 0}, is always admissible and
 * turns the search into Dijkstra's algorithm.
 * @param <S> the state type
 */
@FunctionalInterface
public interface Heuristic<S> {

    /**
     * Returns the estimated cost from the given state to the goal,
     * never more than the true cost when the estimate is admissible.
     */
    long estimate(final S state);

}