/*
 *  Licensed to GraphHopper GmbH under one or more contributor
 *  license agreements. See the NOTICE file distributed with this work for
 *  additional information regarding copyright ownership.
 *
 *  GraphHopper GmbH licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except in
 *  compliance with the License. You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package com.graphhopper.routing.util.parsers;

import com.graphhopper.reader.ReaderRelation;
import com.graphhopper.reader.ReaderWay;
import com.graphhopper.routing.ev.*;
import com.graphhopper.storage.IntsRef;
import com.graphhopper.util.Helper;

import java.util.List;

import static com.graphhopper.routing.util.EncodingManager.getKey;

public class OSMFootNetworkTagParser implements RelationTagParser {
    private EnumEncodedValue<RouteNetwork> footRouteEnc;
    // used for internal transformation from relations into footRouteEnc
    private EnumEncodedValue<RouteNetwork> transformerRouteRelEnc;

    @Override
    public void createRelationEncodedValues(EncodedValueLookup lookup, List<EncodedValue> registerNewEncodedValue) {
        registerNewEncodedValue.add(transformerRouteRelEnc = new EnumEncodedValue<>(getKey("foot", "route_relation"), RouteNetwork.class));
    }

    // ORS-GH MOD START - lists like route=bicycle;foot and network=rcn;rwn have to give the same
    // result as separate relations, so every value is handled as if it had a relation of its own
    @Override
    public IntsRef handleRelationTags(IntsRef relFlags, ReaderRelation relation) {
        for (String route : relation.getTagValues("route")) {
            switch (route.trim()) {
                case "hiking", "foot" -> handleFootNetworks(relFlags, relation);
                case "ferry" -> mergeNetwork(relFlags, RouteNetwork.FERRY);
                case "bicycle", "inline_skates" -> mergeNetwork(relFlags, RouteNetwork.OTHER); // for wheelchair profile
            }
        }
        return relFlags;
    }

    private void handleFootNetworks(IntsRef relFlags, ReaderRelation relation) {
        boolean hasFootNetwork = false;
        for (String network : relation.getTagValues("network")) {
            RouteNetwork footNetwork = switch (Helper.toLowerCase(network.trim())) {
                case "lwn" -> RouteNetwork.LOCAL;
                case "rwn" -> RouteNetwork.REGIONAL;
                case "nwn" -> RouteNetwork.NATIONAL;
                case "iwn" -> RouteNetwork.INTERNATIONAL;
                default -> RouteNetwork.MISSING; // e.g. the network of another mode in the list
            };
            if (footNetwork != RouteNetwork.MISSING) {
                mergeNetwork(relFlags, footNetwork);
                hasFootNetwork = true;
            }
        }
        if (!hasFootNetwork)
            mergeNetwork(relFlags, RouteNetwork.LOCAL);
    }

    private void mergeNetwork(IntsRef relFlags, RouteNetwork newFootNetwork) {
        RouteNetwork oldFootNetwork = transformerRouteRelEnc.getEnum(false, relFlags);
        if (oldFootNetwork == RouteNetwork.MISSING || oldFootNetwork.ordinal() > newFootNetwork.ordinal())
            transformerRouteRelEnc.setEnum(false, relFlags, newFootNetwork);
    }
    // ORS-GH MOD END

    @Override
    public void createEncodedValues(EncodedValueLookup lookup, List<EncodedValue> registerNewEncodedValue) {
        registerNewEncodedValue.add(footRouteEnc = new EnumEncodedValue<>(FootNetwork.KEY, RouteNetwork.class));
    }

    @Override
    public IntsRef handleWayTags(IntsRef edgeFlags, ReaderWay way, boolean ferry, IntsRef relationFlags) {
        // just copy value into different bit range
        RouteNetwork footNetwork = transformerRouteRelEnc.getEnum(false, relationFlags);
        footRouteEnc.setEnum(false, edgeFlags, footNetwork);
        return edgeFlags;
    }
}
