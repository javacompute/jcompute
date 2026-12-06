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
package jcompute.opencl.bytedeco;

import java.util.stream.Collectors;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jcompute.opencl.ClDevice;
import jcompute.opencl.ClDevice.DeviceType;
import jcompute.opencl.ClPlatform;

class ClPlatformTest {

    /* verbose test output: on by default (e.g. Eclipse JUnit runs), silent under maven surefire,
     force with -Djcompute.test.debug=true */
    private static final boolean VERBOSE =
        Boolean.getBoolean("jcompute.test.debug") || !Boolean.getBoolean("isRunningWithSurefire");

    @Test
    void platform() {
        var clPlatforms = ClPlatform.listPlatforms();
        //assertTrue(clPlatforms.size()>0);
        if (VERBOSE) System.err.printf("NumberOfPlatforms: %d%n", clPlatforms.size());
    }

    @Test
    void device() {
        var clPlatforms = ClPlatform.listPlatforms();
        clPlatforms.forEach(platform->{
            if (VERBOSE) System.err.printf("Platform: %s%n", platform.getPlatformVersion());

            //assertTrue(platform.getDevices().size()>0);

            platform.getDevices().forEach(device->{
                if (VERBOSE) System.err.printf("\t Device[%d]: %s%n", device.getIndex(), device.getName());
                if (VERBOSE) System.err.printf("\t\t Type: %s%n", device.getType().name());
                if (VERBOSE) System.err.printf("\t\t CUs: %d%n", device.getMaxComputeUnits());
                if (VERBOSE) System.err.printf("\t\t Max Clock: %d%n", device.getMaxClockFrequency());
                if (VERBOSE) System.err.printf("\t\t Max Work Group Size: %d%n", device.getMaxWorkGroupSize());
                if (VERBOSE) System.err.printf("\t\t Max Work Item Sizes: %s%n", LongStream.of(device.getMaxWorkItemSizes())
                        .mapToObj(x->""+x).collect(Collectors.joining(", ")));
            });
        });
    }

    @Test
    void defaultDevice() {
        ClDevice.getDefault().ifPresent(device->{
            assertEquals(DeviceType.GPU, device.getType());
        });
    }

}
