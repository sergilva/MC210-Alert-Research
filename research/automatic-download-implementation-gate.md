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
