# Simple Multi Player — Play Store Metadata (English / en-US)

Manual localization, not auto-translated. Style follows
`morphyca-app/docs/store-copy-style.md` (concrete examples, no emotional
filler, no rhetorical symmetry).

## App Name (max 30 chars)

```
Simple Multi Player - 4 Videos
```

30 chars. Carries "multi player" and "4 videos" keywords up front.

Alternatives:
- `Simple Multi Player - Compare` (29 chars) — leans on the comparison angle
- `Multi Video Player - Side by Side` (33 chars) — over the limit, drop
- `Simple Multi Player` (19 chars) — bare name, weakest for ASO

## Short Description (max 80 chars)

```
Watch up to 4 videos side by side. Sync playback, A/B loop, and per-cell volume.
```

80 chars. Carries "4 videos", "side by side", "sync playback", "A/B loop".

## Long Description (max 4,000 chars, current ~ 2,400)

```
Simple Multi Player lets you watch up to 4 videos side by side on a single screen. Useful for comparing your sports form to a reference clip, watching dance footage from multiple angles, or studying a music piece against your own recording.

Switching between two videos by pausing one and reopening another is slow when you only want to see them at the same time. Putting them on the same screen and driving them with one play / pause / seek is faster, which is what this app focuses on.

■ Up to 4 videos at once
Switch between 1 / 2 / 3 / 4 cell layouts. The grid auto-adjusts for portrait and landscape. Pick local video files via Android's standard file picker; selections persist across device restarts so you don't have to repick them each launch.

■ Sync playback
Toggle the sync icon in the top bar so play, pause, and seek on any cell apply to every cell at once. Optionally sync playback speed too — slow motion at 0.25x stays in lockstep across all videos.

■ Solo audio
Four cells playing at once means four audio tracks, which gets noisy. Solo audio mode keeps audio output on a single cell. Drag vertically on any other cell to switch the audio source to that cell. Useful when one clip is a teacher's narration and the others are silent reference footage.

■ A/B loop
Mark a start (A) and end (B) point in the controls overlay to repeat that section automatically. A and B toggle independently — clear B alone, advance playback, then re-mark B at a new spot to adjust the end point. Tap "Clear" to wipe both at once.

■ Gestures
Vertical drag on a cell changes its volume; horizontal drag scrubs the timeline. Each gesture can be disabled in Settings if you'd rather only use the on-screen buttons.

■ Layout presets
Save the current setup (videos, layout, per-cell settings) as a named preset. Load any preset with one tap. Useful when you have a sports-comparison setup, a music-practice setup, and a family-videos setup that you switch between regularly.

■ Reorder by long-press drag
Long-press a cell (about 0.4 s) to lift it, then drag onto another cell to swap the two videos instantly. Playback continues uninterrupted, so you can rearrange the grid mid-watch without restarting anything.

■ Lock screen
Tap the lock icon in the top bar to block all taps, gestures, and the volume keys. Useful when watching with the device on a stand and you don't want accidental input. Long-press anywhere for about 1.5 seconds without sliding to unlock.

■ Display mode
Per-cell switch between Fit / Zoom / Fill. Pick Zoom to crop out the black bars that appear when a video's aspect ratio differs from the cell.

■ Useful for
- Comparing your sports form against a reference clip
- Multi-angle dance analysis (front, side, back)
- Music practice (a teacher's clip vs. your own recording)
- Take-by-take footage comparison while editing
- Watching multiple sports broadcast angles at once

■ Device requirements
Android 8.0 and up. Plays standard formats Android can already decode (MP4 / H.264 / HEVC). Playing four 1080p high-bitrate videos at once is demanding on most devices; if playback stutters, re-encoding the source files to roughly 720p makes it stable.

■ Privacy
Video files, playback actions, and usage data are never sent to external servers. Everything runs on-device. The app only accesses videos you explicitly pick via Android's standard file picker, so no broad storage permission is requested.

Privacy policy: https://morphyca.com/products/simple-sm-multiplayer/privacy/

■ Pricing
24-hour free trial. After that, a one-time purchase of ¥250 (or local equivalent) from Settings unlocks the app permanently. Not a subscription, no recurring charges.

Reinstalling on the same Google account restores your purchase automatically. Manual restore is also available via Settings → "Restore purchase".

■ Simplist series
Simple Multi Player is part of the Simplist series — a small family of focused Android utilities by Morphyca (ad blocker, volume tool, alarm, lock, memo). Each app does one thing and asks for the minimum permissions to do it.

■ Contact
Morphyca
Contact: info@morphyca.com
Terms of service: https://morphyca.com/terms/
```

Rough keyword counts (ASO target ~6-15 per main keyword):
- video / videos: ~12 combined
- player: 4
- multi: 5
- sync / synchronize: 3
- compare / comparison: 4
- loop: 3

## Notes for the en-US Custom Store Listing

- Drop the `特定商取引法` link — Japanese Specified Commercial Transactions
  Act, not relevant to non-JP markets.
- Keep "¥250" as the literal price string but mention "local equivalent"
  since Play handles localized formatting in-app via
  `BillingManager.formattedPrice()`.
- Privacy policy URL points at the same `morphyca.com` Japanese template;
  reads fine in English. A dedicated en-US privacy page can be added later
  if non-JP traffic warrants it.
- Category: **Video Players & Editors**.
- Content rating: Everyone (no violent, suggestive, or user-generated content).
