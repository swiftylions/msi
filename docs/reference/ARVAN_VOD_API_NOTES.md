# Arvan VOD API: what is verified (2026-12-16)

## VERIFIED BY REAL CALLS (owner's free plan, 2026-12-16, `scripts/arvan-probe.mjs`)
- The free plan allows the VOD API: list/create/delete channels, TUS upload, create/delete videos, all worked with a machine-user key.
- JSON is wrapped: `{"data": {...}, "message": "..."}`; lists add `links` and `meta` (15 per page).
- Channel fields (snake_case): `id`, `title`, `description`, `secure_link_enabled`, `secure_link_key`, `secure_link_with_ip`, `videos_count`, `audios_count`. Creating a channel with `secure_link_enabled: true` + our own random `secure_link_key` works. The key is echoed back in responses: treat the channel object as secret, never send it to the browser.
- TUS: `POST /channels/{c}/files` answers 201 with an absolute `Location` (`.../channels/{c}/files/{file_id}`); `file_id` is the last path segment and may contain `+`, `~`, `-`. `PATCH` with `Upload-Offset: 0`, `Content-Type: application/offset+octet-stream` answers 204 with the new `Upload-Offset`.
- `POST /channels/{c}/videos` `{title, description, convert_mode: "auto", file_id}` answers 201 at once, status `queue_download`.
- Status sequence: `queue_download` → `queue_convert` → `configurating` → `complete`. `available` is 0/1 (null before). `play_ready` turns 1 **before** `complete` (about 13 s in; `play_ready_at`), so playing can start earlier. A 5 s video took about 30 s end to end.
- Auto convert made 240p and 360p from a 360p source (it does not upscale). `converted_info` lists what exists.
- Playback fields (all present once ready): `hls_playlist`, `dash_playlist`, `mp4_videos[]`, `player_url`, `config_url`, `thumbnail_url`, `tooltip_url`, `video_url` (the origin file), `file_info.general.duration` (seconds; useful for lesson length).
- **Every URL a video GET returns is already signed**: `https://<account>.arvanvod.ir/<id>/<token32>/<expiry unix>/<video>/...?secure=true`. Without parameters the expiry was **24 h** after the call. With `?secure_expire_time=<unix>` the expiry is exactly that. So the backend must always pass a short `secure_expire_time`; never store or return the default link.
- The account has a playback subdomain (`swiftylions.arvanvod.ir`).

SECURITY, VERIFIED (second run, same day):
- Refused requests do **not** use 403. Arvan answers with its own codes: **483** expired link, **484** wrong token or wrong IP, **485** no token. Treat any non-2xx as "refused".
- A tampered token (484) and a link with the token removed (485) are refused.
- The **original file link `video_url` is refused (485)** without a signature, so the source mp4 is not public.
- One signed link covers everything of that video under it: master playlist, variant playlists and every segment (all 200 with the same token and expiry). **But the expiry is checked on every request**: a link that expires during playback breaks the next segment (a 15 s link was refused after 25 s). So the link must outlive the whole viewing, or the player must fetch a fresh link before it ends.
- `secure_link_with_ip: true` works: a link made for another IP is refused (484); a link made for the caller's own IP plays (200). Changing the flag later is `PATCH /channels/{id}` (needs `title` too), and it applies to already existing videos.
- Channels created before the flag (e.g. the owner's old channel "موزیک لرن") have `secure_link_enabled: 0`: their links are not protected. New channels must be created with the secure link on.

DECISIONS NEEDED FROM THE OWNER (not invented here): link lifetime, and whether to bind links to the viewer's IP. IP binding risks: mobile/CGNAT IP changes mid-video, IPv4 vs IPv6 differences between our backend's view and Arvan's view, proxies in front of our backend.

---

Older notes below (sources: docs and SDKs; superseded where the section above says otherwise).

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
