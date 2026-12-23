package com.graphhopper.routing.util.parsers;

import com.graphhopper.reader.ReaderRelation;
import com.graphhopper.reader.ReaderWay;
import com.graphhopper.routing.ev.FootNetwork;
import com.graphhopper.routing.ev.RouteNetwork;
import com.graphhopper.routing.util.EncodingManager;
import com.graphhopper.storage.IntsRef;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class OSMFootNetworkTagParserTest {
    private final OSMFootNetworkTagParser parser = new OSMFootNetworkTagParser();
    private final EncodingManager em = new EncodingManager.Builder().addRelationTagParser(parser).build();

    @ParameterizedTest
    @CsvSource({
            "hiking, , LOCAL",
            "hiking, lwn, LOCAL",
            "foot, RWN, REGIONAL",
            "hiking, nwn, NATIONAL",
            "foot, iwn, INTERNATIONAL",
            "foot, rcn, LOCAL",
            "ferry, , FERRY",
            "bicycle, rcn, OTHER",
            "inline_skates, , OTHER",
            "mtb, lwn, MISSING"
    })
    public void testSingleValues(String route, String network, RouteNetwork expected) {
        assertEquals(expected, getNetwork(relation(route, network)));
    }

    @ParameterizedTest
    @CsvSource({
            // the position of a value has no meaning
            "bicycle;foot, rcn;rwn, REGIONAL",
            "foot;bicycle, rcn;rwn, REGIONAL",
            "bicycle;hiking, rwn;rcn, REGIONAL",
            "foot, rcn;rwn, REGIONAL",
            // surrounding whitespace, empty and repeated values
            "bicycle; foot, rcn ; RWN, REGIONAL",
            ";foot;;hiking;foot;, ;rwn;;rwn;, REGIONAL",
            // no walking network is the same as a missing network
            "bicycle;foot, , LOCAL",
            "bicycle;foot, rcn, LOCAL",
            "mtb;hiking, lcn;unknown, LOCAL",
            // the lower ordinal wins, as it does for a way in several relations
            "hiking, lwn;nwn, NATIONAL",
            "foot;ferry, lwn, LOCAL",
            "bicycle;ferry, rcn, FERRY",
            "mtb;bicycle, rcn;rwn, OTHER",
            "mtb;inline_skates, lcn, OTHER",
            // only whole values match
            "footway;mtb, rwn;rcn, MISSING",
            "foot;mtb, rwn_old;rcn, LOCAL",
            "mtb;horse, rwn;rcn, MISSING"
    })
    public void testMultipleValues(String route, String network, RouteNetwork expected) {
        assertEquals(expected, getNetwork(relation(route, network)));
    }

    @ParameterizedTest
    @CsvSource({
            "nwn, NATIONAL",
            "lwn, REGIONAL"
    })
    public void testMultipleValuesWithOtherRelation(String otherNetwork, RouteNetwork expected) {
        ReaderRelation multipleValues = relation("bicycle;foot", "rcn;rwn");
        ReaderRelation other = relation("hiking", otherNetwork);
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
        return em.getEnumEncodedValue(FootNetwork.KEY, RouteNetwork.class).getEnum(false, edgeFlags);
    }
}
