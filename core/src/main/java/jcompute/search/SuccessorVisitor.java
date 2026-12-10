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
 * Callback for the states handed out by a {@link StateSpace},
 * one state together with the cost of the step that reaches it.
 * @param <S> the state type
 */
@FunctionalInterface
public interface SuccessorVisitor<S> {

    /**
     * Receives one state reachable from the state being expanded,
     * together with the cost of that single step.
     * <p>
     * Step costs are expected to be non-negative: A* stays optimal
     * only as long as no route ever gets cheaper by taking more steps.
     */
    void visit(final S successor, final long stepCost);

}