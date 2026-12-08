# Research spikes S1, S2, S3, S6, S7: tester runbook (phase 8b, tasks T023–T027)

The tools are in the **debug build only** (`app/src/debug/.../spike/`). They add a second launcher
icon, **"FbRP Spikes"**. Every run writes one log file inside the app's private storage and mirrors it
to logcat (tag `FbRadioProbe-S1`, `-S2`, ...). Logs contain radio values, timings and Facebook
foreground events only. They never contain coordinates, text, URLs or other apps' names.

Commands are for PowerShell, run from the project folder.

## 0. One-time preparation

1. Install the debug build:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
   .\gradlew.bat installDebug
   ```
2. On the phone, open **FbRP Spikes** and press:
   - **1. Grant ...**: choose **Precise** and **While using the app**. Allow Phone and Notifications.
   - **2. Usage access**: switch on **FbRadioProbe**, then go back.
   - **3. App info**: open Battery and choose **Unrestricted** (Samsung otherwise may stop the logging).
   The status text must show `fine=1 coarse=1 phone=1 notif=1 usage=1 bg_location=0`.
3. For S1, S2, S3 and S7: **Wi-Fi off, mobile data on.**
4. Open Facebook from the **normal home screen**, never from inside Secure Folder.
5. Set Display → Screen timeout to 10 minutes, so the screen doesn't turn off during a run.

Only one spike runs at a time. Every run stops by itself after 20 minutes. Press **STOP current
spike** to end a run earlier. While you do each run, write down what you did and when (a clock
time to the minute is enough).

## S1: which radio fields the phone reports (2 runs × 10 min)

1. Press **Start S1 radio dump**.
2. Run A: **outdoors**, 10 minutes. Use Facebook normally and walk a little if you can. Then STOP.
3. Run B: **indoors**, deep inside the building, 10 minutes. Then STOP.
4. Note the network icon you saw for each run (4G, 4G+, LTE, 5G).

## S2: carrier aggregation reporting (about 12 min, phone on USB)

1. PC: `.\tools\spike\spike-capture.ps1 -Spike S2 -Action start`
2. Phone: press **Start S2 bandwidth / CA**, then follow this timeline and note the clock times:
   - 0–3 min: idle. Stay on the FbRP Spikes screen with no traffic.
   - 3–6 min: Facebook Reels playing continuously.
   - 6–8 min: idle again (go back to FbRP Spikes).
   - 8–10 min: Reels again.
   - 10 min: airplane mode **on for 20 s**, then off. Wait 1 minute.
3. Phone: **STOP**. PC: `.\tools\spike\spike-capture.ps1 -Spike S2 -Action stop`

## S3: location and cell info while Facebook is in front (about 13 min)

1. Press **Start S3 location + cell info**.
2. Press Home and open Facebook. Use Facebook (feed and Reels) for **10 minutes**.
3. Press Home and leave Facebook in the background for **1 minute**.
4. Lock the screen for **1 minute**.
5. Unlock, open FbRP Spikes, press **STOP**.

## S6: Facebook foreground detection delay (about 5 min, phone on USB)

1. PC: `.\tools\spike\spike-capture.ps1 -Spike S6 -Action start`
2. Phone: press **Start S6 Facebook foreground latency**.
3. Switch **20 times** between Facebook and another screen, staying 5–10 s each time. Use a mix:
   the Home button, the Recents button, and the Back gesture out of Facebook.
4. Phone: **STOP**. PC: `.\tools\spike\spike-capture.ps1 -Spike S6 -Action stop`

The system event log is the reference, so you don't need to write down switch times.

## S7: how often cell info really refreshes (10 min)

1. Press **Start S7 cell-info refresh rate**.
2. Minutes 0–5: phone still, on the FbRP Spikes screen.
3. Minutes 5–10: Facebook in front, walking if possible.
4. Open FbRP Spikes, press **STOP**.

## Collect the logs

```powershell
.\tools\spike\pull-spike-logs.ps1
```

This copies every log to `specs/001-fb-radio-telemetry/evidence/`. Then tell Claude which file
belongs to which run, along with your notes (place, network icon, times). Claude writes the
`S*-summary.md` files and the `research.md` results **only** from these files (task T028).
