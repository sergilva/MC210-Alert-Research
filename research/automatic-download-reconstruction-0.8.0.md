# MC210 Alert — reconstruction of the official SD-download invocation path

Date: 2026-12-16  
Base app branch: `feature/automatic-download-bridge-0.7.0`  
Research branch: `feature/automatic-download-reconstruction-0.8.0`  
MERCUSYS APK: `com.mercusys.halo` 2.4.931 (base APK previously hash-verified in the repository).

## Purpose

This report records a deeper static trace of the official manual SD-card download operation and the route from an event notification to the recording selected by the official player. It is not a claim that MC210 Alert can already initiate a download.

The source is the APKM already held in the repository and two successful GitHub Actions analyses:

- [Notification-to-SD playback exact call-chain audit](https://github.com/sergilva/MC210-Alert-Research/actions/runs/48191191680), artifact `mc210-notification-sd-callchain-exact` (ID `16232305218`).
- [Notification-to-SD playback bridge audit](https://github.com/sergilva/MC210-Alert-Research/actions/runs/48186844436), artifact `mc210-notification-sd-bridge-audit` (ID `16229113707`).

These are static DEX/smali findings. They do not prove live runtime values or a public integration contract.

## 1. Notification route: the event timestamp is a locator, not a file identifier

The notification click path is:

1. `NotificationClickActivity.U9(Intent)` parses notification extras into a `CloudMessageBean`.
2. The notification router constructs and starts the internal `NotificationClickHandleEventActivity`.
3. That activity resolves the camera/device through the MERCUSYS/TP-Link device manager and its `CameraSettingRepository`.
4. The SD-card route checks the detection-event state. The callback tests `DetectEventState.isEventFinish()` and `isVideoReady()`. If the event is ready, it calls `We(deviceId, fcmTime, flag)`.
5. `We(...)` calls `VodMediaAPI.createVodVideoPreConnection(...)`, then starts `TapoPlaybackAndDownloadActivity` through its static `ld(...)` helper.

The helper passes these playback extras:

- `EXTRA_KEY_DEVICE_ID`
- `record_time` (the notification/event time in milliseconds)
- `EXTRA_KEY_IS_SD_PLAYBACK`
- `EXTRA_KEY_IS_NVR_PLAYBACK`
- `EXTRA_KEY_SD_NEED_ONLINE`
- optional notification trace ID and channel ID
- `jump_from_notification=true`

**Important result:** the notification-to-player bridge does not directly pass a `SnapshotBean`, `file_id`, or a download request. It passes the camera identity and a time anchor. The official playback screen must resolve the actual SD recording from its playback data before a download can be started.

This matches the externally validated 0.6.0 behaviour: reusing the original PendingIntent opens the correct recording. It does not mean MC210 Alert can read the PendingIntent's embedded extras or the resolved SnapshotBean.

## 2. Official manual download: exact UI-to-manager call

The manual download UI path is now traced to the following call chain:

`PlaybackHubFaceTrackingActivity.Tc(Boolean)`
→ obtains the current `SnapshotBean` through `Cb()`
→ obtains the active device ID through `PlaybackBaseVodViewModel.i2()`
→ checks `VideoDownloadManager.t(SnapshotBean)` to avoid starting a duplicate download
→ invokes `PlayBackClipViewModel.y2(SnapshotBean, deviceId)`.

The same `y2(...)` method is also called by the corresponding save-tip confirmation path. The direct callsite is present in the successful bridge-audit artifact.

### 2.1 DownloadBean construction

`PlayBackClipViewModel.y2(SnapshotBean, deviceId)` performs the following operations before starting the download:

1. Constructs `DownloadBean` directly from the selected `SnapshotBean`.
2. Enriches it with camera-context values derived from the active device ID.
3. Obtains the event/channel integer array through `PlayBackControlViewModel.M4(SnapshotBean.q())`.
4. Sets the recording duration using `SnapshotBean.j() - SnapshotBean.r()`.
5. Constructs a `WifiCameraParam` for the camera device and sets the dual-shot flag from the snapshot metadata.
6. Calls `VideoDownloadManager.h(DownloadBean)`, implemented by `wn.s.h(DownloadBean)`.

The manager then maps the `DownloadBean` into `VideoInfo` and starts the standard downloader. This closes the previously missing connection between the manual UI action and the already traced download engine.

### 2.2 What this establishes

The official manual download does not simply issue a request with the notification timestamp. It requires a fully resolved `SnapshotBean` plus camera context. The timestamp is used upstream by playback to locate the recording; the selected snapshot object is what the manual download path passes to the manager.

This gives us a concrete implementation target:

- reproduce the event-time-to-SnapshotBean selection;
- reproduce the DownloadBean enrichment from the selected snapshot and camera context;
- invoke the equivalent downloader orchestration;
- preserve the official transport and media completion semantics.

## 2.3 Playback response to SnapshotBean mapping — additional trace

A further inspection of `PlayBackControlViewModel.b7(Liz0.q)` closes part of the snapshot-resolution gap. It consumes a `DetectionList` response, iterates its `SnapshotPlaybackItem` entries and constructs one `SnapshotBean` per item.

The constructor receives, in order:

1. the active camera identifier held by `PlaybackMainViewModel`;
2. the channel/index value supplied by `PlayBackRepository.O3()`;
3. `SnapshotPlaybackItem.getFileId()`;
4. `getStartTime()`;
5. `getEndTime()`;
6. `getType()`;
7. `getEvents1()`;
8. `getSrcDeviceId()`;
9. `getChnEvents()`.

The method also copies `getEventsInfo()` into the `SnapshotBean`. It subsequently uses the snapshot's start time multiplied by 1000 for display/time formatting. The `SnapshotBean` getters confirm that `r()` returns the start-time field and `j()` returns the end-time field. The file ID is explicitly present in the playback response and is retained in the snapshot model.

**New conclusion:** the official app's playback response already contains the file ID and start/end interval needed to build the download object. The notification timestamp is therefore a search/matching anchor into a list of `SnapshotPlaybackItem` objects; it is not itself the download's file ID. We now know the exact data model that bridges the daily playback response to the `SnapshotBean` consumed by the manual download method.

What remains unproven is the exact repository request that produces this `DetectionList` in the notification-launched player, and the precise selection/matching rule applied to `record_time`. Do not assume nearest-start-time matching or a fixed interval tolerance until that method is traced.

## 3. Downloader and media transport already traced

The subsequent path is established in the earlier reports:

`DownloadBean`
→ `VideoInfo`
→ `VideoDownLoader` / standard `VideoDataFetcher` (`pc1.f0` expected for the single-camera MC210)
→ `VideoStreamConnection` (`rc1.b`)
→ authenticated stream transport
→ MPEG-TS demux and media decode/output
→ Android `MediaMuxer` MP4 finalisation.

The download control request uses `GetDownloadRequest` / `GetDownloadParams`. The response supplies a `session_id`; the video data then arrives through a separate stream connection. The standard path writes the completed MP4 under the MERCUSYS app-specific external-files `memory` directory.

For P2P and Relay, the traced stream transport uses TCP with the app's HTTP/1.1 multipart protocol. The UPnP branch uses TLS-PSK. Digest authentication and negotiated stream encryption/HMAC are part of the transfer path. The actual branch and negotiated parameters for this user's MC210 have not been observed in a live session.

## 4. Remaining blockers — now more precisely isolated

The main missing part is no longer an unknown downloader class or an unknown manual start method. Those are now identified.

The unresolved pieces are:

1. **Snapshot resolution:** trace how the player uses `record_time` to query the daily/event recording list and select the correct `SnapshotBean`, including the exact time matching and event-type handling.
2. **Camera context:** identify which values the official app obtains from its authenticated device context and how they populate `DownloadBean` / `WifiCameraParam`.
3. **Authenticated transport context:** the stream implementation uses the app's connection manager, Digest challenge handling, native key-generation support where applicable, and negotiated encryption/HMAC. No supported third-party API or independent authenticated context has yet been identified.
4. **Runtime route:** determine whether this MC210 session uses P2P or Relay over TCP and observe only non-secret transport metadata.

The existing exported-component audit found no exported SD-download activity or provider. The exported notification activity is a notification-routing entry point, not a download API. The internal playback/download activities and manager are not a supported cross-application contract.

## 5. Implementation decision

Do not add a guessed Intent, reflection bridge, Accessibility automation, or calls to non-exported activities. Do not copy tokens, passwords, cookies, device keys or private database contents out of the MERCUSYS sandbox. Do not disable Digest, encryption or HMAC validation.

The next engineering task is a targeted trace of the playback snapshot query and its event-time matching. In parallel, determine whether TP-Link/MERCUSYS provides a documented SDK or supported account/device integration that can supply an authenticated camera context. If a supported route exists, implement a standalone downloader using the verified request/stream/media pipeline and write the MP4 directly to MC210 Alert's own storage.

If no supported authentication boundary exists, the code-level downloader can be reconstructed but cannot be safely or reliably operated by a separate app without crossing the app's authentication boundary. That limitation must be stated rather than hidden behind an APK that only imitates the manual UI.

## 6. Status

- [x] Official notification route to playback page traced.
- [x] Event timestamp identified as playback locator, not direct file ID.
- [x] Manual UI callsite to `SnapshotBean` → `DownloadBean` → `VideoDownloadManager.h()` traced.
- [x] Standard download transport, demux, MP4 writer and completion callback traced in earlier reports.
- [ ] Snapshot query and exact event-time-to-`SnapshotBean` selection traced.
- [ ] Supported independent authenticated camera context identified.
- [ ] MC210-specific runtime P2P/Relay and encryption branch observed.
- [ ] Independent end-to-end download implemented and validated on the Pixel over mobile data.

No new APK is produced by this research-only change. The 0.6.0 functional baseline and 0.7.0 copy experiment remain untouched.
