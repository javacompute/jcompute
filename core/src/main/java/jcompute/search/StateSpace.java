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
 * Implicit state space: the states reachable from a given state,
 * each paired with the cost of that one step.
 * <p>
 * States need not be indexable, enumerable, or even finite up front:
 * the search only ever asks for the successors of the states it has
 * actually reached, so a state space may describe an unbounded search
 * as long as the goal is reachable and the costs stay non-negative.
 * <p>
 * Implementations are expected to be cheap and side-effect free:
 * the search asks for the successors of a state more than once,
 * whenever a cheaper route to it turns up.
 * @param <S> the state type
 */
@FunctionalInterface
public interface StateSpace<S> {

    /**
     * Visits the states reachable from the given state in one step,
     * each together with the cost of that step.
     * <p>
     * A state with no successors visits nothing at all, which is how
     * a dead end is expressed: no call, no special case.
     */
    void visitSuccessors(final S state, final SuccessorVisitor<S> visitor);

}