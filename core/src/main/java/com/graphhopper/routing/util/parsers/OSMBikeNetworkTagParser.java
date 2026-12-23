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

public class OSMBikeNetworkTagParser implements RelationTagParser {
    private EnumEncodedValue<RouteNetwork> bikeRouteEnc;
    // used only for internal transformation from relations into edge flags
    private EnumEncodedValue<RouteNetwork> transformerRouteRelEnc;

    @Override
    public void createRelationEncodedValues(EncodedValueLookup lookup, List<EncodedValue> registerNewEncodedValue) {
        registerNewEncodedValue.add(transformerRouteRelEnc = new EnumEncodedValue<>(getKey("bike", "route_relation"), RouteNetwork.class));
    }

    // ORS-GH MOD START - lists like route=bicycle;foot and network=rcn;rwn have to give the same
    // result as separate relations, so every value is handled as if it had a relation of its own
    @Override
    public IntsRef handleRelationTags(IntsRef relFlags, ReaderRelation relation) {
        for (String route : relation.getTagValues("route")) {
            switch (route.trim()) {
                case "bicycle" -> handleBikeNetworks(relFlags, relation);
                case "ferry" -> mergeNetwork(relFlags, RouteNetwork.FERRY);
                case "mtb" -> mergeNetwork(relFlags, RouteNetwork.OTHER); // for MTB profile
            }
        }
        return relFlags;
    }

    private void handleBikeNetworks(IntsRef relFlags, ReaderRelation relation) {
        boolean hasBikeNetwork = false;
        for (String network : relation.getTagValues("network")) {
            RouteNetwork bikeNetwork = switch (Helper.toLowerCase(network.trim())) {
                case "lcn" -> RouteNetwork.LOCAL;
                case "rcn" -> RouteNetwork.REGIONAL;
                case "ncn" -> RouteNetwork.NATIONAL;
                case "icn" -> RouteNetwork.INTERNATIONAL;
                case "mtb" -> RouteNetwork.MTB;
                case "deprecated" -> RouteNetwork.DEPRECATED;
                default -> RouteNetwork.MISSING; // e.g. the network of another mode in the list
            };
            if (bikeNetwork != RouteNetwork.MISSING) {
                mergeNetwork(relFlags, bikeNetwork);
                hasBikeNetwork = true;
            }
        }
        if (!hasBikeNetwork)
            mergeNetwork(relFlags, RouteNetwork.LOCAL);
    }

    private void mergeNetwork(IntsRef relFlags, RouteNetwork newBikeNetwork) {
        RouteNetwork oldBikeNetwork = transformerRouteRelEnc.getEnum(false, relFlags);
        if (oldBikeNetwork == RouteNetwork.MISSING || oldBikeNetwork.ordinal() > newBikeNetwork.ordinal())
            transformerRouteRelEnc.setEnum(false, relFlags, newBikeNetwork);
    }
    // ORS-GH MOD END

    @Override
    public void createEncodedValues(EncodedValueLookup lookup, List<EncodedValue> registerNewEncodedValue) {
        registerNewEncodedValue.add(bikeRouteEnc = new EnumEncodedValue<>(BikeNetwork.KEY, RouteNetwork.class));
    }

    @Override
    public IntsRef handleWayTags(IntsRef edgeFlags, ReaderWay way, boolean ferry, IntsRef relationFlags) {
        // just copy value into different bit range
        RouteNetwork routeNetwork = transformerRouteRelEnc.getEnum(false, relationFlags);
        bikeRouteEnc.setEnum(false, edgeFlags, routeNetwork);
        return edgeFlags;
    }
}
