# MC210 Alert 0.7.0 — transfer bridge status

Date: 2026-12-16  
Base: `feature/event-correlation-foundation` (MC210 Alert 0.6.0 reference)

## Reference preservation

This work is isolated on `feature/automatic-download-bridge-0.7.0`. The 0.6.0 reference branch and its source files are not modified. The notification listener continues to:
- accept only notifications from `com.mercusys.halo`;
- correlate motion/person alerts by the event timestamp;
- reuse the original MERCUSYS `PendingIntent` for click-through;
- remain independent of the MERCUSYS process being visible in Recents.

## Android integration-surface result

The APKM for MERCUSYS 2.4.931 was hash-verified in the existing analysis workflows. The manifest exposes `com.tplink.mercusys.component.notification.view.NotificationClickActivity` with action `notification.CLICK`. Its handler deserializes notification-message data and routes into internal notification handling. It is not a download endpoint and does not provide a public recording identifier or download contract.

The relevant playback/download activities (including `com.tplink.camera.tmp.view.play.SaveToPhoneActivity`) are not exported. The second notification activity `com.tplink.iot.view.notification.NotificationClickActivity` is exported but has no intent filter and likewise routes notification data, not a public download operation.

**Decision:** do not invoke guessed extras on the exported notification activity; do not use reflection, Accessibility, non-exported activities, private app storage, or reproduce MERCUSYS authentication/encryption. There is currently no supported external Android component that starts a microSD download.

## 0.7.0 implementation delivered in this branch

This version implements the safe post-export bridge, not automatic download initiation:

1. The user authorizes Android video-media access.
2. MC210 Alert observes MediaStore video changes while its notification-listener service is connected.
3. It scans only `DCIM/Halo/` for completed `.mp4` exports.
4. It requires two consecutive MediaStore samples with the same size and modification timestamp, retries after four seconds when a file is still changing or a copy fails, checks the copied byte count, copies to `DCIM/MC210/`, and validates basic ISO-BMFF markers (`ftyp`, `moov`, `mdat`) before publishing the destination item. The content observer is registered when the notification-listener service connects even if video permission has not yet been granted; scanning remains permission-gated, so granting permission later can be followed by a manual scan.
5. Imported source URIs are recorded locally to avoid duplicate copies.

The MP4 check is a conservative container sanity check, not a complete decode or cryptographic integrity proof. The importer does not claim to identify a matching notification or initiate a download. It only detects and imports videos that MERCUSYS has already exported to shared storage.

## Next gate for true automatic initiation

A supported bridge must supply a stable recording reference and let MC210 Alert invoke the official download operation through a documented/exported API or an explicitly supported integration contract. The notification PendingIntent is opaque to notification listeners; click-through proves playback navigation only, not access to its private extras or download state.

If the vendor exposes no such boundary, automatic initiation cannot be implemented safely as a third-party app using public Android APIs alone. The viable next experiments are:
- inspect a documented MERCUSYS SDK/API or obtain vendor confirmation of a public deep link;
- validate MediaStore visibility and completion detection on the Pixel 10 Pro after a manual official-app download;
- compare the imported MP4 against the official export and test playback/duration.

## Device validation required

The GitHub build is not device validation. On the Pixel 10 Pro, verify:
- grant the video permission from the app's import button;
- manually download one known clip in MERCUSYS to `DCIM/Halo`;
- confirm a single copy appears in `DCIM/MC210`;
- confirm the copy opens and plays, and that repeat scans do not duplicate it;
- repeat with mobile data only.

Do not remove or replace the installed 0.6.0 until the new APK is separately installed and its notification behaviour has been revalidated.
