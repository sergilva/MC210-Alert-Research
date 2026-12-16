# MC210 Alert — automatic-download implementation gate

## Confirmed on the Pixel 10 Pro
- The listener receives MERCUSYS notifications while MC210 Alert is backgrounded.
- The mirrored notification reuses the original MERCUSYS PendingIntent.
- After MC210 Alert is swiped away, tapping the mirrored notification opens MERCUSYS and plays the matching microSD recording.

This proves click-through, not access to the PendingIntent's private Intent extras or a background download API.

## 0.4.0 groundwork
- Parse the local HH:mm:ss in the MERCUSYS notification body.
- Resolve the event date against notification post time, including local-midnight rollover.
- Persist a bounded local index of event epoch seconds and motion/person type flags only.
- Merge motion/person alerts for the same event second and suppress repeats of the same type.
- Preserve the original PendingIntent and use a stable notification ID based on event time.

No notification body, camera identifier, MAC address, credentials, PendingIntent token, account token or session data is persisted. The app still has no INTERNET permission.

## Download path: unresolved prerequisites
Static analysis of MERCUSYS 2.4.931 identifies SnapshotBean -> DownloadBean -> VideoInfo -> VideoDataFetcher / VideoStreamConnection -> encrypted MPEG-TS stream -> MP4 writer.

The internal request needs recording metadata (device identity, file ID, start/end time, event type, camera parameters, stream selection) and an authenticated connection context. The notification listener receives only the Android notification and an opaque PendingIntent; it cannot inspect the PendingIntent's embedded Intent payload.

The stream uses MERCUSYS connection/authentication machinery, including Digest authentication and negotiated encryption/HMAC. The runtime branch and authenticated values for this MC210 have not been independently observed. They must not be guessed, hardcoded, logged or bypassed.

The official app's output is in its app-specific storage area. MC210 Alert cannot assume it can read that private path; a separate app-owned output is required.

## Validation gates
1. Confirm timestamp parsing against real Portuguese notifications, including around midnight.
2. Confirm motion/person alerts for one physical event merge while distinct events remain separate.
3. Identify a documented or user-authorized integration boundary that supplies recording metadata and an authenticated session without extracting secrets from private storage.
4. Only then implement the downloader and verify the MP4 in an app-owned DCIM/MC210 Alert directory.

Automatic downloading is not implemented by this groundwork build.

## Confirmed remote-download behaviour (user test, 2026-12-16)
- The user manually downloaded a recording from the MC210 microSD to the Pixel 10 Pro while away from home, with the Pixel using mobile data only.
- Therefore, the official MERCUSYS app supports remote microSD recording download in this tested configuration; a same-Wi-Fi requirement must not be assumed.
- This is a user-observed functional result, not a claim about the protocol or a public third-party API.

## Revised implementation direction
The remaining problem is no longer remote reachability. It is how to invoke the official download operation and identify its exact recording without relying on Accessibility or private credentials.
- Preserve the original notification PendingIntent for the already validated click-through behaviour.
- Do not infer that the PendingIntent exposes its Intent extras; Android keeps those opaque to the listener.
- Continue investigating supported exported Android components, documented deep links/intents, and app-owned integration points. Do not invoke non-exported components, bypass signature/permission checks, extract account/device secrets, or reproduce private authentication/encryption.
- If no supported invocation boundary exists, the honest fallback is a companion workflow that detects and indexes the video after the user initiates the official download; this is not equivalent to automatic initiation and must be labelled accordingly.
- A MediaStore observer can potentially detect a completed export in shared storage (the user previously observed exports under DCIM/Halo), but this must be verified on Android 17 and must not be described as a downloader.

## Next validation gates
1. Inspect the MERCUSYS APK manifest for exported activities/providers/receivers and their declared permissions; distinguish public entry points from internal implementation classes.
2. Determine whether the official download UI is reachable through a documented intent/deep link containing a stable recording reference.
3. If there is no supported entry point, prototype only the post-download MediaStore detection/indexing path, with explicit user consent to media access and no Accessibility.
4. Do not ship automatic-download claims until a recording can be initiated, transferred over mobile data, and verified end-to-end without manual interaction.
