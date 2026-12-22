package com.graphhopper.routing.util.parsers;

import com.graphhopper.reader.ReaderRelation;
import com.graphhopper.reader.ReaderWay;
import com.graphhopper.routing.ev.BikeNetwork;
import com.graphhopper.routing.ev.RouteNetwork;
import com.graphhopper.routing.util.EncodingManager;
import com.graphhopper.storage.IntsRef;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class OSMBikeNetworkTagParserTest {
    private final OSMBikeNetworkTagParser parser = new OSMBikeNetworkTagParser();
    private final EncodingManager em = new EncodingManager.Builder().addRelationTagParser(parser).build();

    @ParameterizedTest
    @CsvSource({
            "bicycle, , LOCAL",
            "bicycle, lcn, LOCAL",
            "bicycle, RCN, REGIONAL",
            "bicycle, ncn, NATIONAL",
            "bicycle, icn, INTERNATIONAL",
            "bicycle, mtb, MTB",
            "bicycle, deprecated, DEPRECATED",
            "bicycle, rwn, LOCAL",
            "ferry, , FERRY",
            "mtb, lcn, OTHER",
            "foot, rcn, MISSING"
    })
    public void testSingleValues(String route, String network, RouteNetwork expected) {
        assertEquals(expected, getNetwork(relation(route, network)));
    }

    @ParameterizedTest
    @CsvSource({
            // the position of a value has no meaning
            "bicycle;foot, rcn;rwn, REGIONAL",
            "foot;bicycle, rcn;rwn, REGIONAL",
            "bicycle;foot, rwn;rcn, REGIONAL",
            "bicycle, rcn;rwn, REGIONAL",
            // surrounding whitespace, empty and repeated values
            "foot; bicycle, rwn ; RCN, REGIONAL",
            ";bicycle;;bicycle;, ;rcn;;rcn;, REGIONAL",
            // no cycling network is the same as a missing network
            "bicycle;foot, , LOCAL",
            "bicycle;foot, rwn, LOCAL",
            "bicycle;foot, rwn;unknown, LOCAL",
            // but another value must not hide the cycling network
            "bicycle;hiking, mtb;lwn, MTB",
            "bicycle, unknown;deprecated, DEPRECATED",
            // the lower ordinal wins, as it does for a way in several relations
            "bicycle, lcn;ncn, NATIONAL",
            "bicycle;mtb, rcn, REGIONAL",
            "mtb;bicycle, rcn, REGIONAL",
            "ferry;bicycle, lcn, LOCAL",
            "bicycle;ferry, deprecated, FERRY",
            "mtb;hiking, lwn;lcn, OTHER",
            // only whole values match
            "bicycle_road;foot, rcn;rwn, MISSING",
            "bicycle;foot, rcn_old;rwn, LOCAL",
            "foot;hiking, rcn;rwn, MISSING"
    })
    public void testMultipleValues(String route, String network, RouteNetwork expected) {
        assertEquals(expected, getNetwork(relation(route, network)));
    }

    @ParameterizedTest
    @CsvSource({
            "ncn, NATIONAL",
            "lcn, REGIONAL"
    })
    public void testMultipleValuesWithOtherRelation(String otherNetwork, RouteNetwork expected) {
        ReaderRelation multipleValues = relation("bicycle;foot", "rcn;rwn");
        ReaderRelation other = relation("bicycle", otherNetwork);
        assertEquals(expected, getNetwork(multipleValues, other));
        assertEquals(expected, getNetwork(other, multipleValues));
    }

    private static ReaderRelation relation(String route, String network) {
        ReaderRelation relation = new ReaderRelation(1);
        relation.setTag("route", route);
        if (network != null)
            relation.setTag("network", network);
        return relation;
    }

    private RouteNetwork getNetwork(ReaderRelation... relations) {
        IntsRef relFlags = em.createRelationFlags();
        for (ReaderRelation relation : relations)
            relFlags = parser.handleRelationTags(relFlags, relation);
        IntsRef edgeFlags = parser.handleWayTags(em.createEdgeFlags(), new ReaderWay(1), false, relFlags);
        return em.getEnumEncodedValue(BikeNetwork.KEY, RouteNetwork.class).getEnum(false, edgeFlags);
    }
}
