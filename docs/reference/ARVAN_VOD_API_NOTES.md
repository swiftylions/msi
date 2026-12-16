# Arvan VOD API: what is verified (2026-12-16)

Sources: Arvan docs (docs.arvancloud.ir/en/vod/...), the Arvan OpenAPI spec as shown by third-party Go/PHP/Python SDKs.
**Not yet verified against the official API reference. Check each item there before building.** Items marked ❓ are unknown.

## Basics
- Base URL: `https://napi.arvancloud.ir/vod/2.0` (OpenAPI: `https://napi.arvancloud.com/docs/vod/2.0`).
- Auth: header `Authorization: Apikey <uuid>`. A machine-user API key, not the S3 keys. 401 body: `{"message":"Unauthenticated."}`.
- Hierarchy: **channel → videos / audios / profiles / watermarks / files**. A video belongs to one channel.
- Only m4v, mov, mp4 accepted. Other formats are converted first.

## Upload
1. `POST /channels/{channel}/files` (TUS create): headers `Tus-Resumable`, `Upload-Length`, `Upload-Metadata` (needs `filename`, `filetype`). The answer's `Location` is the file.
2. `PATCH /channels/{channel}/files/{file}`: headers `Tus-Resumable`, `Upload-Offset`, `Content-Type`. `HEAD` gives the offset (resume).
3. `POST /channels/{channel}/videos` with `title`, `convert_mode` (auto | profile | manual), `file_id` (or `video_url` for pull-by-URL), optional `profile_id`, `thumbnail_time`, `watermark_id`, `watermark_area`, `parallel_convert` (extra charge).
- Conversion is asynchronous: links work only after it ends. `Status`/`Available` on the video tell when. The status values are ❓ (a plain string in the SDK).
- Edit after creation: only `title` and `description`. Subtitles (SRT), audio tracks and thumbnails have their own endpoints.

## Playback fields on a video
`player_url`, `hls_playlist`, `dash_playlist`, `mp4_videos[]`, `video_url` (source), `config_url`, `thumbnail_url`, `tooltip_url`, `job_status_url`, `file_info`, `status`, `available`, `completed_at`, `convert_info`.

## Secure link (access control: the part MSI needs)
- Channel fields: `secure_link_enabled`, `secure_link_key`, `secure_link_with_ip`. Once enabled, plain links stop working.
- A valid link is **requested from Arvan**: `GET /videos/{video}` (also lists, thumbnails, subtitles, audio tracks) with query `secure_ip` and `secure_expire_time` (Unix seconds). The response carries URLs already signed.
- The hash recipe is **not published**. Never sign locally; ask the API each time. Playback fails if IP or expiry do not match at access time.
- ❓ Exact response field names for the signed URLs. ❓ Whether one signed link covers all HLS segments for the whole expiry.
- Pattern seen in the wild: server checks the user's purchase → asks Arvan for a link bound to the viewer's IP with a short expiry → player renews before expiry and resumes at the same second.

## Gaps to settle before building
- ❓ Webhook or only polling for "conversion finished" (none found; plan: poll `job_status_url`/status).
- ❓ Limits: file size, channels per account, rate limits.
- ❓ Behind NAT/mobile networks the viewer's IP can change mid-video; decide whether to use `secure_link_with_ip`.
- ❓ DRM/AES key encryption: not found in the docs read.
- Cost: see the Arvan price notes in the Project docs.

## How it maps to MSI (proposal for the owner's approval)
- New `FileStorage`-like port for video, `ArvanVodStorage`, beside `LocalFileStorage` (docs/02-ARCHITECTURE.md). Switched by `MSI_VIDEO_STORAGE=local|arvan`.
- One channel per instructor, created on first upload, named from the username (owner decision), under MSI's own Arvan account. Store `channel_id` and `video_id` in MSI's tables; never expose Arvan ids or URLs of the unsigned kind.
- Upload from the browser straight to Arvan via TUS needs the API key → **never in the browser**. Either MSI's backend proxies the TUS stream, or MSI creates the upload and hands the browser only that upload's `Location` (check whether that URL works without the key ❓).
- Playback: the existing authorization check (owner/preview/purchase/admin) runs first; only then the backend asks Arvan for a signed link (short expiry) and returns it.
- Migration of existing local videos: a one-off job that pushes each file by TUS and records the new ids.
