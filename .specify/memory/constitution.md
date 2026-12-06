# FbRadioProbe Constitution

FbRadioProbe is a Java Android app that, on a normal (non-rooted, stock) phone, records location,
cellular radio, device and network-traffic measurements while the user uses the official Facebook
app (`com.facebook.katana`, and `com.facebook.lite` if installed).

## Core Principles

### I. Non-Root Only (NON-NEGOTIABLE)

- The app MUST run on unmodified Android 12+ (API 31+) phones.
- The app MUST NOT require root, ADB-granted privileged permissions, platform signature, carrier
  privileges, Xposed/Frida/hooking, or a modified Facebook APK.
- Permissions of the `READ_PRECISE_PHONE_STATE` / `READ_PRIVILEGED_PHONE_STATE` class MUST NOT be
  used (see Additional Constraints for the full forbidden list).

Rationale: the research question is what can be measured on a phone a normal user owns; any
privileged path invalidates the result.

### II. Truthful Data (NON-NEGOTIABLE)

- A value that cannot be measured MUST be stored as NULL with exactly one reason code from:
  `NOT_COLLECTABLE_NON_ROOT`, `PERMISSION_DENIED`, `PERMISSION_LIMITED`, `DEVICE_DID_NOT_REPORT`,
  `NOT_APPLICABLE_RAT`, `NO_SERVICE`, `NOT_APPLICABLE_STATE` (the value does not exist because a
  precondition is not met, e.g. no rate estimate while Facebook is in the background, or no watch
  segment has started yet).
- Values MUST NOT be fabricated, defaulted to 0, or guessed.
- Android sentinel values (`Integer.MAX_VALUE`, `CellInfo.UNAVAILABLE`, `-1` channel numbers)
  MUST become NULL with a reason code.

Testable by: every NULL cell in a stored row or CSV has a matching reason in `null_reasons`; no
stored value equals a known Android sentinel.

### III. Measured vs Derived vs Estimated

- Every field MUST have exactly one availability class (`DIRECT`, `GENERATED`,
  `DEVICE_DEPENDENT`, `DERIVED_OR_ESTIMATED`, `NOT_COLLECTABLE`) recorded in one data dictionary.
- Derived or estimated values MUST carry a source and a confidence.
- `NOT_COLLECTABLE` fields MUST exist as columns and MUST always be NULL with reason
  `NOT_COLLECTABLE_NON_ROOT`; they MUST NOT be described as collected anywhere.

### IV. Carrier Aggregation Honesty (NON-NEGOTIABLE)

- The app MUST NOT claim carrier aggregation is "active".
- On a non-rooted phone only "reported as multiple serving cells" is observable. Code, UI, CSV
  and docs MUST say "reported".
- A display indicator alone (e.g. an LTE-Advanced icon state) MUST NOT set `ca_flag` to TRUE.

### V. Public APIs Only (NON-NEGOTIABLE)

- Only documented public Android SDK APIs MAY be used.
- The app MUST NOT use hidden/non-SDK APIs, reflection into framework internals, or parsing of
  `ServiceState.toString()` (or any other framework `toString()` output).

### VI. Privacy and Consent

- Explicit in-app consent and a rationale screen per permission MUST precede each request.
- The app MUST collect only data-dictionary fields.
- The app MUST NOT read Facebook content (posts, messages, names, other users' data).
- The app MUST NOT store packet payloads; only byte counters and host names MAY be stored.
- Data MUST stay on the device unless the user exports it.
- Advertising or analytics SDKs MUST NOT be included.

### VII. Low Overhead

- Collection MUST NOT visibly degrade Facebook playback.
- The sampling interval MUST be configurable (default 1 s).
- Battery impact MUST be measured and reported before a release is called done.

### VIII. Engineering Standards

- Language: Java (language level 17), AndroidX, Gradle. No Kotlin in app source.
- JUnit tests MUST exist for all parsing and conversion code.
- Radio APIs MUST be covered by instrumented tests run on a physical phone.

### IX. Verification Before Claims

- A field is "done" only when a validation note records how it was cross-checked on a real phone.
- Unverified behaviour MUST be documented as unverified.
- Spike or test evidence MUST come from real device runs; it MUST NOT be invented.

## Additional Constraints

- **Forbidden in the manifest and code**: `READ_PRECISE_PHONE_STATE`,
  `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE`, any signature-level or privileged
  permission, and `TelephonyCallback.PhysicalChannelConfigListener` (needs a forbidden
  permission).
- **Allowed user-granted access** (each justified in the spec): fine/coarse location,
  `READ_PHONE_STATE`, foreground service (location type), `POST_NOTIFICATIONS`, Usage access,
  VPN consent, an optional Accessibility service limited to the Facebook package, and
  `ACCESS_BACKGROUND_LOCATION` only if a spike proves it necessary.
- **Platform**: minSdk 31; testing on physical phones with a SIM (emulators are not evidence).
- **Out of scope**: rooted phones, modifying/hooking/automating Facebook, iOS, server back end.

## Development Workflow & Quality Gates

- Order of work: constitution → specify → clarify → plan → checklist → tasks → analyze →
  implement. Each step is committed to Git and passes its review checkpoint before the next.
- Research spikes that depend on device behaviour run before the tasks that rely on them.
- Every plan MUST include a Constitution Check confirming principles I, II, IV and V.
- Before merging implementation work: `testDebugUnitTest` and `assembleDebug` pass, and failures
  are reported honestly.

## Governance

- This constitution supersedes all other project practices.
- Any change to the data dictionary MUST be reflected in the spec, plan and tasks before code
  changes.
- Amendments: edit via `/speckit-constitution`, record the reason, bump the version and update
  dependent artifacts in the same change.
- Versioning: MAJOR for removing or redefining a principle; MINOR for a new principle or section
  or materially expanded guidance; PATCH for clarifications and wording.
- Compliance review: `/speckit-analyze` and every plan's Constitution Check verify compliance;
  any violation is CRITICAL and blocks implementation.

**Version**: 1.1.0 | **Ratified**: 2026-12-06 | **Last Amended**: 2026-12-06
