package com.dnsguard.app;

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

/**
 * Dual-SIM SubscriptionManager + TelephonyManager wrapper reporting carrier,
 * network type (NR/LTE), RSRP/dBm, and signal level safely without crashing on permission denial.
 */
public final class SimTelephonyHelper {

    public static final class SimSnapshot {
        public final int slotIndex;
        public final String carrierName;
        public final String networkType;
        public final int rsrpDbm;
        public final int signalLevel; // 0..4

        public SimSnapshot(int slotIndex, String carrierName, String networkType, int rsrpDbm, int signalLevel) {
            this.slotIndex = slotIndex;
            this.carrierName = carrierName;
            this.networkType = networkType;
            this.rsrpDbm = rsrpDbm;
            this.signalLevel = signalLevel;
        }
    }

    private SimTelephonyHelper() {}

    @SuppressLint("MissingPermission")
    public static List<SimSnapshot> getActiveSimSnapshots(Context context) {
        List<SimSnapshot> list = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            return list;
        }

        SubscriptionManager sm = context.getSystemService(SubscriptionManager.class);
        TelephonyManager baseTm = context.getSystemService(TelephonyManager.class);
        if (sm == null || baseTm == null) {
            return list;
        }

        List<SubscriptionInfo> subs = sm.getActiveSubscriptionInfoList();
        if (subs == null) {
            return list;
        }

        for (SubscriptionInfo info : subs) {
            TelephonyManager subTm = baseTm.createForSubscriptionId(info.getSubscriptionId());
            String carrier = info.getCarrierName() != null ? info.getCarrierName().toString() : "SIM " + (info.getSimSlotIndex() + 1);
            String netType = mapNetworkType(subTm.getDataNetworkType());
            int dbm = -95;
            int level = 3;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                SignalStrength ss = subTm.getSignalStrength();
                if (ss != null) {
                    level = ss.getLevel();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        for (CellSignalStrength css : ss.getCellSignalStrengths()) {
                            dbm = css.getDbm();
                            break;
                        }
                    }
                }
            }
            list.add(new SimSnapshot(info.getSimSlotIndex(), carrier, netType, dbm, level));
        }
        return list;
    }

    private static String mapNetworkType(int type) {
        switch (type) {
            case TelephonyManager.NETWORK_TYPE_NR:
                return "5G NR";
            case TelephonyManager.NETWORK_TYPE_LTE:
                return "4G LTE";
            case TelephonyManager.NETWORK_TYPE_HSPAP:
            case TelephonyManager.NETWORK_TYPE_HSPA:
                return "3G HSPA+";
            default:
                return "Cellular";
        }
    }
}
