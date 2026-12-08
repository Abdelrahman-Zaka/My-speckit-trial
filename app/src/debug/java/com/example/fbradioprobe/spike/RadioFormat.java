package com.example.fbradioprobe.spike;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.telephony.CellIdentityNr;
import android.telephony.CellInfo;
import android.telephony.CellInfoGsm;
import android.telephony.CellInfoLte;
import android.telephony.CellInfoNr;
import android.telephony.CellInfoWcdma;
import android.telephony.CellSignalStrength;
import android.telephony.CellSignalStrengthLte;
import android.telephony.CellSignalStrengthNr;
import android.telephony.NetworkRegistrationInfo;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.telephony.TelephonyDisplayInfo;

import java.util.Arrays;
import java.util.List;

/**
 * Formats telephony objects for spike logs using public getters only (constitution V: no
 * toString() parsing, no hidden APIs). Raw values are kept, sentinels included.
 */
final class RadioFormat {

    private RadioFormat() {
    }

    static String cell(CellInfo ci) {
        StringBuilder b = new StringBuilder(200);
        b.append("reg=").append(ci.isRegistered() ? 1 : 0)
                .append(" conn=").append(ci.getCellConnectionStatus())
                .append(" ts=").append(ci.getTimestampMillis());
        if (ci instanceof CellInfoLte lte) {
            var id = lte.getCellIdentity();
            CellSignalStrengthLte s = lte.getCellSignalStrength();
            b.append(" rat=LTE ci=").append(id.getCi())
                    .append(" pci=").append(id.getPci())
                    .append(" tac=").append(id.getTac())
                    .append(" earfcn=").append(id.getEarfcn())
                    .append(" bands=").append(ints(id.getBands()))
                    .append(" bw_khz=").append(id.getBandwidth())
                    .append(" plmn=").append(id.getMccString()).append('-').append(id.getMncString());
            lteSignal(b, s);
        } else if (ci instanceof CellInfoNr nr) {
            CellIdentityNr id = (CellIdentityNr) nr.getCellIdentity();
            CellSignalStrengthNr s = (CellSignalStrengthNr) nr.getCellSignalStrength();
            b.append(" rat=NR nci=").append(id.getNci())
                    .append(" pci=").append(id.getPci())
                    .append(" tac=").append(id.getTac())
                    .append(" nrarfcn=").append(id.getNrarfcn())
                    .append(" bands=").append(ints(id.getBands()))
                    .append(" plmn=").append(id.getMccString()).append('-').append(id.getMncString());
            nrSignal(b, s);
        } else if (ci instanceof CellInfoGsm gsm) {
            var id = gsm.getCellIdentity();
            var s = gsm.getCellSignalStrength();
            b.append(" rat=GSM cid=").append(id.getCid())
                    .append(" lac=").append(id.getLac())
                    .append(" arfcn=").append(id.getArfcn())
                    .append(" rssi_dbm=").append(s.getDbm())
                    .append(" ta=").append(s.getTimingAdvance())
                    .append(" level=").append(s.getLevel());
        } else if (ci instanceof CellInfoWcdma w) {
            var id = w.getCellIdentity();
            var s = w.getCellSignalStrength();
            b.append(" rat=WCDMA cid=").append(id.getCid())
                    .append(" lac=").append(id.getLac())
                    .append(" psc=").append(id.getPsc())
                    .append(" uarfcn=").append(id.getUarfcn())
                    .append(" rscp_dbm=").append(s.getDbm())
                    .append(" ecno=").append(s.getEcNo())
                    .append(" level=").append(s.getLevel());
        } else {
            b.append(" rat=").append(ci.getClass().getSimpleName());
        }
        return b.toString();
    }

    static void lteSignal(StringBuilder b, CellSignalStrengthLte s) {
        b.append(" rsrp=").append(s.getRsrp())
                .append(" rsrq=").append(s.getRsrq())
                .append(" rssnr=").append(s.getRssnr())
                .append(" cqi=").append(s.getCqi())
                .append(" rssi=").append(s.getRssi())
                .append(" ta=").append(s.getTimingAdvance())
                .append(" level=").append(s.getLevel());
    }

    static void nrSignal(StringBuilder b, CellSignalStrengthNr s) {
        b.append(" ss_rsrp=").append(s.getSsRsrp())
                .append(" ss_rsrq=").append(s.getSsRsrq())
                .append(" ss_sinr=").append(s.getSsSinr())
                .append(" csi_rsrp=").append(s.getCsiRsrp())
                .append(" csi_rsrq=").append(s.getCsiRsrq())
                .append(" csi_sinr=").append(s.getCsiSinr())
                .append(" level=").append(s.getLevel());
    }

    /** One entry per reported CellSignalStrength, separated by " | ". */
    static String signal(SignalStrength ss) {
        if (ss == null) {
            return "null=1";
        }
        StringBuilder b = new StringBuilder("ts=").append(ss.getTimestampMillis())
                .append(" level=").append(ss.getLevel());
        List<CellSignalStrength> list = ss.getCellSignalStrengths();
        b.append(" n=").append(list.size());
        for (CellSignalStrength s : list) {
            b.append(" | ").append(s.getClass().getSimpleName().replace("CellSignalStrength", ""));
            if (s instanceof CellSignalStrengthLte lte) {
                lteSignal(b, lte);
            } else if (s instanceof CellSignalStrengthNr nr) {
                nrSignal(b, nr);
            } else {
                b.append(" dbm=").append(s.getDbm()).append(" level=").append(s.getLevel());
            }
        }
        return b.toString();
    }

    static String service(ServiceState st) {
        if (st == null) {
            return "null=1";
        }
        StringBuilder b = new StringBuilder("state=").append(st.getState())
                .append(" bw=").append(ints(st.getCellBandwidths()))
                .append(" chan=").append(st.getChannelNumber())
                .append(" duplex=").append(st.getDuplexMode());
        for (NetworkRegistrationInfo nri : st.getNetworkRegistrationInfoList()) {
            b.append(" | nri dom=").append(nri.getDomain())
                    .append(" tr=").append(nri.getTransportType())
                    .append(" ant=").append(nri.getAccessNetworkTechnology())
                    .append(" reg=").append(nri.isRegistered() ? 1 : 0);
        }
        return b.toString();
    }

    static String display(TelephonyDisplayInfo d) {
        if (d == null) {
            return "disp=none";
        }
        return "disp_net=" + d.getNetworkType() + " disp_ovr=" + d.getOverrideNetworkType();
    }

    /** CELL, WIFI, OTHER or NONE for the default network. */
    static String transport(ConnectivityManager cm) {
        Network n = cm.getActiveNetwork();
        NetworkCapabilities c = n == null ? null : cm.getNetworkCapabilities(n);
        if (c == null) {
            return "NONE";
        }
        if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return "WIFI";
        }
        if (c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
            return "CELL";
        }
        return "OTHER";
    }

    static String ints(int[] a) {
        return a == null ? "null" : Arrays.toString(a).replace(" ", "");
    }
}
