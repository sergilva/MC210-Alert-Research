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
