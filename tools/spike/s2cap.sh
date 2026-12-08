#!/system/bin/sh
# S2 reference capture (T024), runs ON THE PHONE via adb shell (started by spike-capture.ps1).
# About once per second: "T <phone epoch ms>" then, per SIM slot, the cell bandwidths, display
# override, physical channel configs and data network type from dumpsys telephony.registry.
# Same clock as the app's wall_ms column. PC/adb-side evidence only: the app never parses this.
while true; do
  echo "T $(date +%s%3N)"
  dumpsys telephony.registry 2>/dev/null | awk '
    /local logs:/ { exit }
    /Phone Id=/ { print }
    /mTelephonyDisplayInfo=|mPhysicalChannelConfigs=|mDataConnectionNetworkType=/ { print }
    /mServiceState=/ { if (match($0, /mCellBandwidths=\[[^]]*\]/)) print "    " substr($0, RSTART, RLENGTH) }'
  sleep 1
done
