package com.example.helpers;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.CellSignalStrength;
import android.telephony.SignalStrength;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;

public final class SimTelephonyHelper {

    public static final class SimInfo {
        public final int slot;
        public final String carrier;
        public final String networkType;
        public final int rsrpDbm;
        public final int level;

        public SimInfo(int slot, String carrier, String networkType, int rsrpDbm, int level) {
            this.slot = slot;
            this.carrier = carrier;
            this.networkType = networkType;
            this.rsrpDbm = rsrpDbm;
            this.level = level;
        }
    }

    private SimTelephonyHelper() {}

    @SuppressLint("MissingPermission")
    public static List<SimInfo> readSims(Context context) {
        List<SimInfo> out = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            return out;
        }
        SubscriptionManager sm = context.getSystemService(SubscriptionManager.class);
        TelephonyManager tm = context.getSystemService(TelephonyManager.class);
        if (sm == null || tm == null) return out;
        List<SubscriptionInfo> list = sm.getActiveSubscriptionInfoList();
        if (list == null) return out;
        for (SubscriptionInfo sub : list) {
            TelephonyManager subTm = tm.createForSubscriptionId(sub.getSubscriptionId());
            String carrier = sub.getCarrierName() != null ? sub.getCarrierName().toString() : "SIM " + (sub.getSimSlotIndex() + 1);
            String netType = mapType(subTm.getDataNetworkType());
            int dbm = -94;
            int lvl = 3;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                SignalStrength ss = subTm.getSignalStrength();
                if (ss != null) {
                    lvl = ss.getLevel();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        for (CellSignalStrength css : ss.getCellSignalStrengths()) {
                            dbm = css.getDbm();
                            break;
                        }
                    }
                }
            }
            out.add(new SimInfo(sub.getSimSlotIndex(), carrier, netType, dbm, lvl));
        }
        return out;
    }

    private static String mapType(int t) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && t == TelephonyManager.NETWORK_TYPE_NR) {
            return "5G NR";
        }
        if (t == TelephonyManager.NETWORK_TYPE_LTE) return "4G LTE";
        return "Cellular";
    }
}
