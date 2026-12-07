# MC210 result receiver trace — preliminary findings

## Confirmed from callback artifact 16095727951

- `Liy0/a;` is the sole direct implementer of `Lpc1/a;`.
- Its `a(Ljava/lang/String;J)V` method marks the download complete, sets progress to 100%, updates its LiveData, creates a `Liy0/b` result carrying the completed MP4 path, and calls `Ljy0/c;->a(Liy0/b;)V`.
- `Lwn/s;` is the VideoDownloadManager. Its constructor creates `Lwn/q;` and stores it in field `g` typed as `Ljy0/c;`.
- Both `Lwn/s;.G(Context,SnapshotBean)` and `Lwn/s;.h(Liy0/a;)` inject that field into the DownloadBean using `Liy0/a;.R(Ljy0/c;)` before starting the downloader.
- Thus `Lwn/q;` is the concrete receiver object supplied to the DownloadBean. Its method implementation and downstream actions are the target of the next whole-DEX trace.

## Key limitation

The callback artifact did not include the bytecode for `Lwn/q;`. The next workflow scans all DEX classes for direct `Ljy0/c;` implementers, callback invocations, `Liy0/b;` consumers and file/export APIs. No conclusion about public export, MediaStore, or FileProvider is made until that scan is inspected.

## Relevant methods

- `Lwn/s;.<init>()V`: `new-instance Lwn/q;`, then `iput-object ... Lwn/s;->g Ljy0/c;`.
- `Lwn/s;.G(Context,SnapshotBean)V`: sets callback field `g` on DownloadBean, then calls downloader `h(VideoInfo, DownloadBean)`.
- `Lwn/s;.h(DownloadBean)Z`: same callback injection for a prebuilt download.
- `Liy0/a;.a(String,long)V`: constructs the success result and calls `jy0.c.a(Liy0/b)`.


## Trace execution

The workflow is configured to run on updates to this report. Awaiting the resulting whole-DEX artifact before drawing conclusions about the concrete receiver implementation.


Retry marker: trigger receiver trace after correcting workflow startup configuration.

Smoke-test trigger.
