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
