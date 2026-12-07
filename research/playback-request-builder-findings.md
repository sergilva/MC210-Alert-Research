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


## Downloader orchestration and media pipeline findings (2026-12-07)

Based on the successful standard trace artifact (1,165 methods; 6.34 MB JSON), the following additional points are directly visible in Dalvik:

### Orchestration bridge

- `cb1.t1.t1(...)` stores the selected recording parameters in an `rc1.c` context, including two timestamps, the event-type array, the camera parameter, integer request options, audio configuration and a stream list.
- `cb1.t1.g1(...)` obtains the active `BaseConnection`, constructs `rc1.b`, assigns its IP, port and connection type, installs callbacks, and submits its `Callable` to an executor.
- It also supplies application/device nonce values and builds a `StreamUriParams` object. These nonce values are sensitive and intentionally not recorded.
- The response callback `cb1.f1.accept()` casts the result to `GetDownloadResponse` and forwards it to `cb1.t1.n0(...)`; the error callback `cb1.g1.accept()` forwards the throwable to `cb1.t1.A0(...)`.
- The request builder is called with values read back from `rc1.c`: integer options, start/end timestamps, event array, audio config and streams. This closes the code-level bridge between the playback context and the request builder. Runtime values for those obfuscated integer options and stream list remain unknown.

### Standard downloader media handling

- `pc1.f0.I(StreamMediaData)` sends video and AAC-LATM directly to the media output interface.
- Opus audio is passed through an Opus-to-audio-frame converter; resulting frames are relabelled as raw audio with the decoded sample frequency and PTS.
- G.711 μ-law / A-law audio is converted to raw audio before output.
- `pc1.f0.E(byte[], isIFrame, ptsMs)` groups incoming TS byte chunks by PTS and key-frame status. `pc1.f0.G()` flushes those groups into the TS demultiplexer and then calls the output interface's completion method.
- The standard output helper `wc1.b` fans each `StreamMediaData` into a distortion-processing component, an ES-buffer component and `zc1.e`. Its `flush()`, `destroy()` and `a()` methods coordinate the respective components' flush, stop and release lifecycle.
- `zc1.e` maintains a queue and worker thread, uses Android `MediaCodec` output callbacks and forwards encoded audio/video buffers to `t71.a`. It normalises presentation timestamps relative to a starting PTS and calls writer methods for audio and video samples. The class exposes separate audio/video format handling and a start gate that waits for the required formats.
- This is strong direct evidence that the final MP4 is produced by a MediaCodec + writer/muxer stage, not by simply renaming or concatenating the incoming MPEG-TS bytes. The exact writer class internals, output file creation, muxer start/stop/release, and final filename policy are not in the current artifact and remain under investigation.

### Remaining work

A second targeted workflow, `mc210-media-writer-context.yml`, has been added and triggered to extract the complete `t71.a`, `zc1.e`, `rc1.c`, `cb1.t1` and related class bodies. Its run is pending/in progress at the time of this update. It should establish the writer's container/file lifecycle and clarify the obfuscated playback context fields. The MC210's actual runtime connection type and the semantic values of the request's integer/stream parameters still require a privacy-preserving live observation or further static call-site analysis.


## MP4 writer and file lifecycle (2026-12-07)

Workflow: [MC210 media writer context](https://github.com/sergilva/MC210-Alert-Research/actions/runs/47878200811)  
Commit: `e4b72add487f1f1ae86c392abbf8b6520db4be5a`  
Job: `146835495172` — completed successfully.  
Artifact: `mc210-media-writer-context` (232,046 bytes; SHA-256 `787a0438cee9dfa6b9e60b1cc93e666dc91a5f5a02e385f84c54075bc97703a9`).  
The APKM hash verification, DEX extraction, class extraction, symbol index and artifact upload all passed. The artifact includes 1,936,775-byte JSON Dalvik context, 714,818-byte text context, writer index and candidate-class inventory. An absent optional class (`Lad1/b;`) was correctly treated as non-fatal; the targeted writer classes were extracted.

### Actual MP4 muxer implementation (directly confirmed)

- `t71.a` is the concrete MP4 writer wrapper (log tag `MP4Muxer`). Its constructor creates Android `MediaMuxer(outputPath, MUXER_OUTPUT_MPEG_4)`.
- It maintains separate track indices for video and audio. `b(MediaFormat)` adds the video track; `a(MediaFormat)` adds the audio track.
- `c()` starts the muxer.
- `e(ByteBuffer, BufferInfo)` writes audio samples and `g(ByteBuffer, BufferInfo)` writes video samples. Both delegate to `MediaMuxer.writeSampleData`, with the corresponding track index.
- The common sample writer `f(...)` respects `BufferInfo.offset` and `size`, skips codec-config buffers (flag 2), and forwards the original presentation timestamp/flags in `BufferInfo`.
- `d()` stops and releases the muxer, subject to the track-initialisation guard, and catches exceptions around stop/release.

This definitively confirms that the final MP4 container is muxed by Android's native `MediaMuxer`; the incoming MPEG-TS is not merely renamed or concatenated into an MP4.

### File path and naming behaviour (directly confirmed)

- `zc1/b.i(String)` stores the output path and constructs `t71.a` using that path.
- `zc1/b.p()` generates a collision-avoidance filename by adding an incrementing suffix (`_0`, `_1`, etc.) before the extension. It handles both `.mp4` and `.MP4` spellings.
- The path passed to the muxer is therefore determined upstream and supplied to `zc1/b`; this artifact does not establish the app-wide directory-selection policy or the original base filename's semantic construction.
- The writer helper's close path calls `t71.a.d()`, which stops/releases the muxer. The enclosing `zc1/b` lifecycle also resets its recording state and releases decoder/buffer resources.

### Two output implementations and an important distinction

The artifact contains both `zc1/b` and `zc1/e` paths. The `zc1/b` implementation clearly exposes filename collision handling and explicit muxer stop/release. The `zc1/e` implementation is the queued worker path previously traced from `wc1.b`; it registers video/audio formats, starts the muxer once the required formats are available, normalises PTS, and forwards encoded samples to `t71.a`. Do not assume the two implementations are interchangeable or that both are used in every camera/download branch. The established standard MC210 path uses `wc1.b` -> `zc1.e` according to the prior call trace; `zc1/b` is an additional implementation whose exact selection conditions should be checked before using it as the standard downloader's file-naming reference.

### Updated conclusion and remaining gaps

The MP4 container writer and sample-writing/finalisation mechanism are now statically identified. Remaining unknowns are the upstream construction of the destination path/base filename, the exact semantic values of obfuscated request options and stream/event parameters, and the actual runtime connection type selected for the user's MC210 (P2P/Relay/UPnP/Local). No credentials, tokens, cookies, keys, MAC addresses, device IDs or raw sensitive logs were included in the artifact report.


## Whole-DEX writer call-site and destination path trace (2026-12-07)

Workflow: [MC210 writer call-site and destination path trace](https://github.com/sergilva/MC210-Alert-Research/actions/runs/47885255276)  
Commit: `b896e630c60b77e23184046ff15b40e0599d4b40`  
Job: `146860520751` — completed successfully.  
Artifact: `mc210-writer-callsite-trace` (914,214 bytes; SHA-256 `62fb0c49776e63dc1af16b8a3e983c67a5f51c04defcbea539810441b6bdf144`).  
The scan extracted 13.47 MB of JSON Dalvik context across all DEX files. It identifies the writer call sites and path-related methods; the generated plain-text index has escaped newline presentation, so the JSON is authoritative.

### Standard MC210 downloader selects zc1.e (directly confirmed)

The complete constructor of `pc1.f0` shows it creates `wc1.b(1, 0, cameraIdentifier)` and registers it as its media-output interface. In `wc1.b.q()`, selector value 1 instantiates `zc1.e`; selector 3 instantiates `zc1.b`, while selector 2 selects `zc1.f`. Therefore the standard downloader `pc1.f0` uses `zc1.e`, not `zc1.b`. This resolves the earlier uncertainty about the two writer implementations for the standard MC210 path. The alternative `zc1.b` remains present for a different selector/call path.

The `zc1.e` constructor receives the standard path's integer value 0 and booleans derived from the camera identifier. Its own `x` field is explicitly initialised to false. The standard downloader's writer path therefore uses the normal memory directory, not the optional temporary subdirectory selected when `x` is true.

### Destination directory and filename (directly confirmed)

- `k31.c.l()` obtains the application's `getExternalFilesDir("")` directory.
- `k31.c.m()` creates/returns a child directory named `memory` under that app-specific external-files directory.
- `k31.c.n()` creates/returns `memory/tmp`; `zc1.e.w()` uses this alternative only when its `x` flag is true. For the standard `pc1.f0` construction, `x=false`.
- `zc1.e.w()` builds the MP4 destination from the selected directory, the decimal value of `System.currentTimeMillis()`, and the `.mp4` extension. It adds an underscore and the integer held in field `c` when that field is non-negative. The precise runtime value of this field for a given recording is not established by this static scan.
- It then constructs `t71.a` with that full path. The same worker later calls `t71.a.d()` to stop and release the muxer.
- `zc1.e.r()` checks available storage using `Environment.getExternalStorageDirectory()` and `StatFs`; `s()` subtracts a 400 MiB reserve. This is a free-space guard, not the output directory selection.

Thus, for the standard MC210 download implementation, the confirmed destination is under the app-specific external-files area, in its `memory` subdirectory, with a timestamp-based MP4 filename (and a possible numeric suffix). This is not a public Movies/DCIM location.

### Alternative zc1.b path

The `zc1.b` implementation is selected by `wc1.b` selector 3, not by the standard `pc1.f0` constructor's selector 1. Its lifecycle differs: it creates a muxer using an upstream-provided base path, closes/renames the output to a collision-avoiding suffix, then creates a fresh writer for the next segment. Do not apply this rename/suffix logic to the standard `zc1.e` path.

### Implementation implications and remaining gaps

A compatible independent implementation does not need to reproduce MERCUSYS's internal destination directory or timestamp filename scheme; it needs to reproduce the media pipeline/container semantics and write to an app-owned location appropriate to the new app. For the user's MC210 Alert, the official app's app-specific external-files directory is private to the MERCUSYS package and is not a viable shared destination for a separate app. The static analysis still does not establish whether the app exposes the completed file through a content URI/export copy step after muxing, nor the complete higher-level retention/deletion policy. The semantic meaning/runtime value of field `c`, actual connection type and obfuscated request option values also remain open.


## Post-download completion, file hand-off and export scan (2026-12-07)

Workflow: [MC210 post-download completion and export trace](https://github.com/sergilva/MC210-Alert-Research/actions/runs/47891217653)  
Commit: `5a8ea1f1a65f5d39521f7e8b44982e8b968f3cba`  
Run: `47891217653` — completed successfully.  
Job: `146881686884` — all steps successful.  
Artifact: `mc210-post-download-export-trace`, ID `16092995200`, 6,238,487 bytes; SHA-256 `7aa5832205ed5d9df3e5d7d52d114cb7e003a5ff2bcd5b48649e0d342c2351dc`.  
The artifact contains whole-DEX callback context (92.1 MB JSON), framework/file API hits (15.2 MB JSON), target caller index and method index. Analysis below is static DEX evidence, not runtime observation.

### Writer completion callback (directly confirmed)

- Standard downloader `pc1.f0` constructs `wc1.b(1, 0, cameraIdentifier)`, then registers itself as the `Lyc1/a` callback through `wc1.b.e(callback)`. Selector 1 creates `zc1.e`.
- `zc1.e` reports progress through `Lyc1/a.recordProgress(long)`.
- On successful worker completion, `zc1.e.w()` first closes the MP4 writer with `t71.a.d()` (which stops/releases Android `MediaMuxer`), then invokes `Lyc1/a.c(String, String)`. On failure it invokes `Lyc1/a.d(errorCode, String, String)`.
- The standard callback implementation is `pc1.f0.c(String, String)`. It schedules the second string argument to `pc1.f0.N(String)`; that method forwards the string and elapsed/download timing to `pc1.a.a(String, long)`. This establishes a post-writer hand-off of a string representing the output location/path to the downloader's higher-level callback. It is not merely a notification that bytes arrived.
- The worker also removes a failed/too-short output through `k31.c.q(path)` on the relevant error branches. This is a failure cleanup path, not evidence of normal retention policy.

### Download manager and recording metadata (directly confirmed)

- `wn.s.G(Context, SnapshotBean)` finds an existing `DownloadBean` matching the recording identity/timestamps, updates its stream/event metadata and state, and calls the configured `VideoDownloadManager` callback/interface to start or resume the download.
- `wn.s.F(DownloadBean)` writes the updated `SnapshotBean` to the GreenDAO database, including fields updated from the download bean. This confirms database persistence of recording metadata, but the inspected body alone does not establish that the final filesystem path is retained in that row.
- The callback `pc1.a.a(path, elapsed)` is the next concrete hand-off after muxer completion. The scan establishes the path string reaches that interface, but the current trace has not yet mapped the concrete runtime implementation of `pc1.a` to a final UI/export action or proved a later copy.

### Export/share/public media API scan — negative result with scope

The whole-DEX scan looked for app-code use of `MediaStore`, `ContentResolver` media insertion/output streams, `FileProvider`, `ACTION_SEND`, `EXTRA_STREAM`, share chooser, media scanner, public URI hand-off, and export/share/save method names. It did not find a relevant app-specific export path tied to the standard playback downloader. The `ContentResolver` occurrence found belongs to an unrelated system-settings/library class; generic file deletion/copy utility hits are not connected to the standard downloader in this artifact.

This is a scoped negative result, not proof that no export feature exists anywhere: an export may use a separately invoked helper, a UI path not connected to the scanned downloader symbols, reflection/native code, or a framework/plugin component. In particular, the static scan does not yet identify a public `content://` URI or a post-mux copy into Movies/DCIM.

### Retention/deletion — what is and is not established

- Directly observed: failure cleanup can delete the generated path via `k31.c.q(path)`.
- Not established: normal successful-file retention duration, automatic pruning, deletion when the user removes a download, or whether the app copies the completed MP4 elsewhere before exposing it in the UI.
- GreenDAO persistence of `SnapshotBean` metadata is confirmed; it must not be conflated with proof of a persisted file path or a file-retention policy.

### Consequence for MC210 Alert

The most useful new result is that the standard writer's completion callback receives and forwards the generated output path after muxer finalisation. This strengthens the conclusion that `zc1.e` creates a completed MP4 output, rather than a disposable transport fragment. However, the concrete `pc1.a` callback implementation and the UI/export pathway remain unresolved. The confirmed standard output remains in MERCUSYS's app-specific `getExternalFilesDir("")/memory/` area, so MC210 Alert cannot assume it can read that file directly from its own package sandbox. A separate app-owned output remains the correct design unless a documented, user-mediated share/export URI is identified.

### Next targeted investigation

Trace every whole-DEX implementation/call-site of `pc1.a` and the callback object supplied to `pc1.f0`; follow its `a(String,long)` method into the download manager, model/database update and download-list UI. In parallel, identify the UI action labelled save/export/share and its exact file/URI hand-off. Keep runtime-only behaviour explicitly unresolved and do not collect authentication material or device identifiers.
