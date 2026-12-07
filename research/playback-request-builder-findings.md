# Camera downloader branch selection (2026-12-07)

Workflow: [MC210 camera download branch analysis](https://github.com/sergilva/MC210-Alert-Research/actions/runs/47860803934)
Commit: `67711d35a144c3885a3dda1d38c6165dd76a0bbc`
Artifact: `mercusys-camera-branch-analysis` (successful; 38,835 bytes)

## Directly confirmed branch condition

The full Dalvik body of `pc1.g0.h(VideoInfo, callback)` establishes:

- It first checks whether a downloader already exists for the VideoInfo.
- If not, it reads `VideoInfo.m()` (the `WifiCameraParam`).
- It selects `pc1.j` only if all of these are true:
  1. `WifiCameraParam` is non-null;
  2. `WifiCameraParam.isDualShotCamera()` is false;
  3. `h31.c.G(VideoInfo.c())` returns true.
- Otherwise it instantiates `pc1.f0`.

The exact body of `h31.c.G(String)` is also present. It returns false for a null identifier. Otherwise it looks up a `TPMediaDevice` using `h31.c.p(identifier)`; it returns true only when that lookup succeeds and the resulting device's `isDualShotCamera()` is true.

Therefore the `pc1.j` path is a special case requiring a device record identified as Dual Shot while the attached `WifiCameraParam` reports that it is not Dual Shot. The default/fallback path is `pc1.f0`.

## What this means for MC210

The MC210 is a single-camera model, so the expected path is `pc1.f0`. However, the APK's runtime `TPMediaDevice` registry and the exact `WifiCameraParam.isDualShotCamera()` value for this installed device have not been observed in a live session. The source analysis therefore establishes the branch predicate and makes `pc1.f0` the strong expectation for MC210, but does not claim runtime proof.

## Downloader class distinction

- `pc1.f0` is the standard `VideoDataFetcher` implementation. Its constructor creates a transport/connection helper (`wc1.b`), a TS demuxer and the state used to assemble and flush timestamped data.
- `pc1.j` is a distinct alternative downloader with its own transport/data handling and TS demuxer state. It is not selected merely because the camera supports ordinary Playback.

## Next technical step

Trace `pc1.f0.b(callback)` and its subsequent connection callbacks through to `rc1.b` / `VideoStreamConnection`, then map the values passed from `VideoInfo` into `GetDownloadParams`. Keep the MC210 runtime branch as an explicit unknown until confirmed without collecting credentials, tokens, cookies, keys, MAC addresses or device identifiers.


## Standard downloader deep trace (2026-12-07)

Workflow: [MC210 standard downloader deep trace](https://github.com/sergilva/MC210-Alert-Research/actions/runs/47863374154)  
Commit: `99293bfd0f0014681cd55a07599a6cb6b665dce6`  
Artifact: `mc210-standard-downloader-trace` (successful; 758,085 bytes; SHA-256 `736055f5a7566951a37dae883d1363a7e0bf904d2f13976d0131b21ca9a9d52b`)  
The JSON contains 1,165 disassembled methods. It is the authoritative output; the accompanying TXT/index files currently contain literal escaped newline sequences, a presentation defect that does not affect the JSON.

### DownloadBean -> VideoInfo mapping (directly confirmed)

`wn.s.j(DownloadBean)` constructs `pc1.i0` (`VideoInfo`) as follows:

| VideoInfo member | Source on DownloadBean | Underlying value when SnapshotBean is present |
|---|---|---|
| `a` / `c()` | `e()` | `SnapshotBean.f()` |
| `c` / `b()` | `B()` | `SnapshotBean.u()` |
| `d` / `j()` | `w()` | `SnapshotBean.r()` |
| `e` / `d()` | `k()` | `SnapshotBean.j()` |
| `j` / `i()` | `s()` | DownloadBean field `o` |
| `k` / `g()` | `p()` | DownloadBean field `p` |
| `g` / `e()` | `l()` | DownloadBean field `m` (`int[]`) |
| `h` / `f()` | `d()` | DownloadBean field `A` |
| `b` / `m()` | `D()` | DownloadBean field `z` (`WifiCameraParam`) |

There is also an optional string from DownloadBean `v()` (field `y`), normalized with `l71.c.c()` and stored in VideoInfo's `k` field. Do not confuse this with the VideoInfo `k` field populated from DownloadBean `p()`: the normalization call overwrites that field when the optional value is non-null. The class uses the combined values for its download identity/key.

### GetDownloadParams construction (directly confirmed)

`cb1.t1.t1(...)` retrieves the current `rc1.c` download context and calls `k41.i0.z0(...)`. The latter constructs `GetDownloadParams` and sets:

- `channels`: a singleton list containing channel 0;
- `streams`: the supplied stream list;
- `cameraMac` and `cameraDeviceId`: from `WifiCameraParam`, only when non-empty;
- `clientId` and `mediaType`: integer arguments supplied to the builder;
- `startTime` and `endTime`: the two long arguments converted to decimal strings, in that order;
- `eventType`: the supplied integer array;
- `audioConfig`: the supplied audio configuration.

It wraps this in `GetDownloadRequest`, then in `StreamControlRequest`, and requests a `GetDownloadResponse`. No literal credential or secret is required to understand this request shape.

### Connection establishment and session (directly confirmed)

`cb1.t1.g1(...)` creates `rc1.b` (the `VideoStreamConnection`) using the selected `BaseConnection` IP, port and connection type, attaches callbacks, and submits its `Callable` to an executor. It also supplies the application/device nonce values to the connection object; those values are sensitive and are not reproduced here.

In `rc1.b`, the response-processing path:
- parses a control response as `GetDownloadResponse`;
- checks the response error code;
- requires a non-empty `session_id` on success;
- stores the session ID and signals the download callback;
- recognises the `stream_status` notification and the terminal status `finished`.

The same connection class handles `DOWNLOAD_VIDEO` stream statistics and the data path. This corroborates the previously identified HTTP media socket implementation; it does not indicate QUIC/HTTP3 in this download path.

### Media pipeline (directly confirmed)

`pc1.f0` constructs a TS demuxer (`com.tplink.libtpdemux.tsdemux.b`) and a media-output helper implementing `ad1.b` (the instantiated implementation is `wc1.b`). Its callbacks accept byte blocks with connection type and PTS metadata, track/merge data by PTS, and feed the TS demuxer. The resulting `StreamMediaData` is dispatched by media type:
- video and AAC-LATM audio are sent to the output helper;
- Opus audio is converted through an audio-frame path before output;
- G.711 audio is converted before output.

The output helper delegates to media-output components including `zc1.e`. This is the post-demux media assembly path. The current trace establishes the classes and hand-off points, but the exact file creation/finalisation semantics and all container-writing details still need a narrower inspection before implementing a compatible writer.

### Remaining gap

The successful trace has not yet proved the complete runtime bridge from `pc1.f0` through the intermediate manager/connection orchestration for the MC210. In particular, the exact runtime connection type (P2P/Relay/UPnP/Local) and the precise mapping of the obfuscated `clientId`, `mediaType`, stream list and event array to semantic user-facing choices remain to be confirmed. Continue without capturing credentials, tokens, cookies, keys, MAC addresses, device IDs or raw sensitive logs.
