package com.example.fbradioprobe.radio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Converts raw channel numbers to frequencies and bands (research.md D2).
 * <ul>
 * <li>LTE: 3GPP TS 36.101 Table 5.7.3-1, F_DL = F_DL_low + 0.1 × (N_DL − N_Offs-DL) MHz.</li>
 * <li>NR: 3GPP TS 38.104 Table 5.4.2.1-1 global raster,
 *     F_REF = F_REF-Offs + ΔF_Global × (N_REF − N_REF-Offs).</li>
 * </ul>
 * Table values were entered from the specifications and are cross-checked against device data in
 * field validation (T095); until then they are UNVERIFIED on device. Raw channel numbers are
 * always stored so frequencies can be re-derived.
 */
public final class ChannelConverter {

    /** E-UTRA downlink band: band number, F_DL_low (MHz), N_Offs-DL, last EARFCN of the band. */
    private static final double[][] LTE_BANDS = {
            {1, 2110, 0, 599},
            {2, 1930, 600, 1199},
            {3, 1805, 1200, 1949},
            {4, 2110, 1950, 2399},
            {5, 869, 2400, 2649},
            {6, 875, 2650, 2749},
            {7, 2620, 2750, 3449},
            {8, 925, 3450, 3799},
            {9, 1844.9, 3800, 4149},
            {10, 2110, 4150, 4749},
            {11, 1475.9, 4750, 4949},
            {12, 729, 5010, 5179},
            {13, 746, 5180, 5279},
            {14, 758, 5280, 5379},
            {17, 734, 5730, 5849},
            {18, 860, 5850, 5999},
            {19, 875, 6000, 6149},
            {20, 791, 6150, 6449},
            {21, 1495.9, 6450, 6599},
            {22, 3510, 6600, 7399},
            {23, 2180, 7500, 7699},
            {24, 1525, 7700, 8039},
            {25, 1930, 8040, 8689},
            {26, 859, 8690, 9039},
            {27, 852, 9040, 9209},
            {28, 758, 9210, 9659},
            {29, 717, 9660, 9769},
            {30, 2350, 9770, 9869},
            {31, 462.5, 9870, 9919},
            {32, 1452, 9920, 10359},
            {33, 1900, 36000, 36199},
            {34, 2010, 36200, 36349},
            {35, 1850, 36350, 36949},
            {36, 1930, 36950, 37549},
            {37, 1910, 37550, 37749},
            {38, 2570, 37750, 38249},
            {39, 1880, 38250, 38649},
            {40, 2300, 38650, 39649},
            {41, 2496, 39650, 41589},
            {42, 3400, 41590, 43589},
            {43, 3600, 43590, 45589},
            {44, 703, 45590, 46589},
            {45, 1447, 46590, 46789},
            {46, 5150, 46790, 54539},
            {47, 5855, 54540, 55239},
            {48, 3550, 55240, 56739},
            {65, 2110, 65536, 66435},
            {66, 2110, 66436, 67335},
            {67, 738, 67336, 67535},
            {68, 753, 67536, 67835},
            {69, 2570, 67836, 68335},
            {70, 1995, 68336, 68585},
            {71, 617, 68586, 68935},
            {72, 461, 68936, 68985},
            {73, 460, 68986, 69035},
            {74, 1475, 69036, 69465},
            {75, 1432, 69466, 70315},
            {76, 1427, 70316, 70365},
            {85, 728, 70366, 70545},
    };

    /** NR operating bands by downlink frequency range (MHz): band, low, high. */
    private static final double[][] NR_BANDS = {
            {1, 2110, 2170}, {3, 1805, 1880}, {5, 869, 894}, {7, 2620, 2690}, {8, 925, 960},
            {20, 791, 821}, {28, 758, 803}, {38, 2570, 2620}, {40, 2300, 2400}, {41, 2496, 2690},
            {66, 2110, 2200}, {71, 617, 652}, {77, 3300, 4200}, {78, 3300, 3800},
            {79, 4400, 5000}, {257, 26500, 29500}, {258, 24250, 27500}, {260, 37000, 40000},
            {261, 27500, 28350},
    };

    public static final int MAX_NRARFCN = 3_279_165;

    private ChannelConverter() {
    }

    /** LTE band for a downlink EARFCN, or null if the EARFCN is not in the table. */
    public static Integer lteBand(int earfcn) {
        double[] row = lteRow(earfcn);
        return row == null ? null : (int) row[0];
    }

    /** LTE downlink frequency in MHz (1 decimal), or null if the EARFCN is not in the table. */
    public static Double lteDownlinkMhz(int earfcn) {
        double[] row = lteRow(earfcn);
        if (row == null) {
            return null;
        }
        return round1(row[1] + 0.1 * (earfcn - row[2]));
    }

    /** NR reference frequency in MHz (3 decimals), or null if out of range. */
    public static Double nrFrequencyMhz(int nrarfcn) {
        if (nrarfcn < 0 || nrarfcn > MAX_NRARFCN) {
            return null;
        }
        double mhz;
        if (nrarfcn < 600_000) {
            mhz = 0.005 * nrarfcn;
        } else if (nrarfcn < 2_016_667) {
            mhz = 3000.0 + 0.015 * (nrarfcn - 600_000);
        } else {
            mhz = 24250.08 + 0.060 * (nrarfcn - 2_016_667);
        }
        return Math.round(mhz * 1000.0) / 1000.0;
    }

    /** NR bands whose downlink range contains the NRARFCN's frequency (may be several). */
    public static List<Integer> nrCandidateBands(int nrarfcn) {
        Double mhz = nrFrequencyMhz(nrarfcn);
        if (mhz == null) {
            return Collections.emptyList();
        }
        List<Integer> out = new ArrayList<>();
        for (double[] b : NR_BANDS) {
            if (mhz >= b[1] && mhz <= b[2]) {
                out.add((int) b[0]);
            }
        }
        return out;
    }

    private static double[] lteRow(int earfcn) {
        for (double[] row : LTE_BANDS) {
            if (earfcn >= row[2] && earfcn <= row[3]) {
                return row;
            }
        }
        return null;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
