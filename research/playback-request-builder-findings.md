# Playback request-builder findings

Date: 2026-12-07
APK: MERCUSYS 2.4.931 (base APK extracted from the validated APKM)

## Workflow result

Workflow: `Playback request builder and stream orchestration decompilation`
Run: https://github.com/sergilva/MC210-Alert-Research/actions/runs/47828912386
Commit: `049d21a108b9ccd54117b3663695a29668aea032`

The run completed with **failure** in step 6 (JADX focused decompilation). Steps 1–5 and 7–8 succeeded. In particular:
- APKM LFS object and SHA-256 verification succeeded;
- DEX scan with Androguard succeeded;
- artifact `mercusys-playback-request-builders` was uploaded.

The artifact does not contain decompiled Java class files. Its callsite scan and request-builder index are useful DEX-level evidence, but they do not expose full method bodies or all register values. Therefore this report distinguishes confirmed method references and setter calls from inferred roles.

## Confirmed GetDownloadParams builders

The DEX scan identifies four methods that instantiate `GetDownloadParams`, set fields, instantiate `GetDownloadRequest`, and call `setDownload`:

### `j41.a.k(...)`

Descriptor:
`(I, WifiCameraParam, I, J, J, int[], String, AudioConfig, List, Integer, I) -> String`

Observed setter calls:
- `setStreams`
- `setChannels`
- `setClientId`
- `setCameraMac`
- `setCameraDeviceId`
- `setMediaType`
- `setStartTime`
- `setEndTime`
- `setEventType`
- `setPlayerId`
- `setAudioConfig`

It then creates `GetDownloadRequest` and assigns the params through `setDownload`. Its return type is String, so it serializes/encodes the request or returns a string representation; the exact serialization format has not yet been established.

### `j41.a.e(...)`

Descriptor:
`(int, int, List, WifiCameraParam, int) -> String`

Observed setter calls:
- `setChannels`
- `setClientId`
- `setMediaType`
- `setSnapIds`
- `setCameraDeviceId`
- `setCameraMac`

It also creates `GetDownloadRequest` and assigns the params. The presence of `snapIds` distinguishes this variant from the time-range builder above.

### `k41.i0.z0(...)`

Descriptor:
`(StreamConnection, WifiCameraParam, int, int, long, long, int[], AudioConfig, List) -> Observable`

Observed setter calls:
- `setChannels`
- `setStreams`
- `setCameraMac`
- `setCameraDeviceId`
- `setClientId`
- `setMediaType`
- `setStartTime`
- `setEndTime`
- `setEventType`
- `setAudioConfig`

It creates `GetDownloadRequest` and assigns the params. This is a strong candidate for the time-range download control request because it accepts a `StreamConnection` and returns an asynchronous result. The DEX scan alone does not prove which UI operation invokes it.

### `k41.i0.y0(...)` and `k41.i0.x0(...)`

Both also create `GetDownloadParams` and `GetDownloadRequest`.
- `y0` sets channels, client ID, media type, snap IDs, camera MAC and device ID.
- `x0` sets channels, client ID, media type, start time, camera MAC and device ID.

These are separate request variants and must not be conflated with `z0`.

## Callers and orchestration evidence

The DEX scan found these callsites:

- `cb1.g0.r(...)` calls `j41.a.e(...)`.
- `cb1.g0.s(...)` calls `k41.i0.y0(...)`.
- `cb1.t1.g1(...)` calls `j41.a.k(...)`, then obtains a `k41.i0` via `G1(...)`, and creates callback `cb1.t1$f`, whose constructor receives `rc1.b`, `rc1.c`, and `rc1.a`.
- `cb1.t1.t1(...)` calls `k41.i0.z0(...)`, then creates callbacks `cb1.f1` and `cb1.g1`; `cb1.f1` receives an `rc1.b` instance and the time range, and later calls back into `cb1.t1.n0(..., GetDownloadResponse)`.
- `cb1.t1.m1(...)` calls `k41.i0.x0(...)` and creates callbacks that eventually handle a `GetDownloadResponse`.

These callsites show that the `cb1.t1` orchestration class contains several distinct download/control flows. The `t1 -> z0 -> f1` chain is particularly consistent with a time-range download stream, but confirmation that it is the exact MC210 Playback export action still requires reading the full method bodies and correlating it with the original `PlaybackClipPlayViewModel.z2()` path.

## Current conclusion

We can now identify the concrete request builders and the fields each one sets at DEX level. The exact mapping between the MC210 export button and one of these builders is **not yet conclusively proven**. Nor have we established the precise JSON/protobuf/string serialization produced by `j41.a.k`, or all values/constants passed into the setters.

Next analysis should extract method-level Dalvik instructions for:
- `cb1.t1.t1`, `cb1.t1.g1`, `cb1.t1.m1`;
- `k41.i0.z0`, `k41.i0.y0`, `k41.i0.x0`;
- `j41.a.k`, `j41.a.e`;
- the callers from `PlaybackClipPlayViewModel.z2()` through `VideoDownloadManager`.

Use DEX-level disassembly if JADX single-class decompilation remains unreliable. Do not infer credentials or collect tokens, cookies, keys, MAC addresses, or device identifiers.


## Playback export path: direct Dalvik disassembly

Workflow: `Playback Dalvik method disassembly`
Run: https://github.com/sergilva/MC210-Alert-Research/actions/runs/47855348416
Commit containing the corrected disassembler: `ea484d0d29f3e7e44f7e70df5228bf4e29955088`

The corrected artifact was validated locally:
- 798 methods selected;
- 21,313 Dalvik instructions decoded;
- no disassembly errors;
- non-empty call-chain index.

### Directly confirmed UI-to-manager handoff

`PlaybackClipPlayViewModel.z2(SnapshotBean)` performs the following operations:

1. Checks that the playback source is local and that the download limit has not been reached.
2. Constructs `iy0.a` (DownloadBean) from the selected `SnapshotBean`.
3. Populates several fields using the current playback device context and the selected playback interval. The interval is computed from two ViewModel fields (`j - i`); the exact units and meaning of each endpoint still require corroboration from their setters/getters.
4. Copies the selected snapshot's identifier through `SnapshotBean.q()` into the DownloadBean when present.
5. Creates `WifiCameraParam`, sets the current device ID and MAC from the ViewModel's camera context, sets the device type to `TAPO_CAMERA`, and attaches it to the DownloadBean.
6. Calls `wn.s.h(DownloadBean)`. If accepted, the ViewModel posts the “start download” UI message.

This is direct evidence that the Playback download action enters `VideoDownloadManager` through `wn.s.h`. It is no longer merely an inferred association between the Playback screen and the request builders.

### Manager handoff

`wn.s.h(iy0.a)`:
- derives a `pc1.i0` VideoInfo from the DownloadBean via its internal `j(...)` method;
- rejects an item already present in its active-download map;
- attaches progress/state observers;
- stores the VideoInfo-to-DownloadBean association;
- calls `pc1.j0.h(VideoInfo, callback)` through its downloader interface;
- persists the updated snapshot record.

The body of `wn.s.j(iy0.a)`, which constructs the VideoInfo and maps the DownloadBean fields, was not included in the first focused artifact. A second targeted workflow has therefore been added to extract the manager, bean, VideoInfo and downloader classes in full.

### Request/stream path

The already extracted `cb1.t1.t1(...)` body confirms:
- it resolves an existing `rc1.c` connection context;
- copies start/end times, event types, player ID and camera parameters into that context;
- obtains a `k41.i0` control helper;
- calls `k41.i0.z0(...)` with the `rc1.b` stream connection, camera parameters, channel/client/media parameters, start/end timestamps, event types, audio configuration and stream list;
- subscribes to the result with `cb1.f1` for `GetDownloadResponse` and `cb1.g1` for errors.

The `k41.i0.z0(...)` method builds `GetDownloadParams`, sets channels, streams, camera MAC/device ID, client ID, media type, start/end times, event type and audio configuration, wraps it in `GetDownloadRequest` and `StreamControlRequest`, then sends it through the connection's control-request method.

### What is now proven versus still open

**Proven by direct DEX instructions:** the Playback selection reaches the download manager; the manager accepts a DownloadBean and dispatches a VideoInfo; a time-range download-control path builds and sends GetDownloadRequest over a StreamConnection; its response supplies a GetDownloadResponse to the stream setup callback.

**Still to be confirmed:** the exact field mapping inside `wn.s.j`; the precise constants/units used for timestamps, client ID, media type, channel and event type; and the exact implementation selected by the manager for the MC210. The next workflow `playback-manager-deep-dive.yml` targets these gaps. No credentials, tokens, cookies, keys, MAC addresses or device identifiers are required for this work.
