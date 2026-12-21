package com.aub.smd.dashboard.dto;

import java.util.List;

/**
 * Geometry of the connectivity map: app nodes on the left, linked to one Postgres node on the right.
 * <p>
 * SVG viewBox is {@code 0 0 480 height} (about the card's width, so text stays at its real size); the server
 * computes every coordinate, so the page needs no chart library.
 *
 * @param height viewBox height (grows with the number of apps)
 * @param dbY    top of the Postgres node
 * @param links  one per app, in config order
 */
public record ConnectivityMap(int height, double dbY, List<Link> links) {

    /** Left edge and size of the nodes (fixed; the page draws with them). */
    public static final int NODE_X = 2;
    public static final int NODE_W = 170;
    public static final int NODE_H = 54;
    public static final int DB_X = 318;
    public static final int DB_W = 160;
    public static final int DB_H = 104;

    /**
     * One app node and its link to Postgres.
     *
     * @param nodeY  top of the app node
     * @param path   SVG path of the link (cubic curve from the node to the Postgres node)
     * @param midX   middle of the link, where a broken link shows its gap label
     */
    public record Link(AppConnectionView app, double nodeY, String path, double midX, double midY) {
    }
}
