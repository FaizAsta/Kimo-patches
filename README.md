# Kimo

Morphe patches for Instagram: ads, suggested content, ghost mode and DM.

## Add to Morphe Manager

[![Add to Morphe](docs/images/add-to-morphe.svg)](https://morphe.software/add-source?github=FaizAsta%2FKimo-patches)

Open the button above on the Android device where Morphe Manager is installed.

To add it by hand, paste this repository URL into Morphe Manager's add source field:

```
https://github.com/FaizAsta/Kimo-patches
```

Morphe Manager reads `patches-bundle.json` from the root of the `main` branch. That file is written by the
Release workflow, so the source can only be added after the first release has run (see below).

## Releasing

Pushing to `main` (or running the **Release** workflow by hand) publishes a release when there is a
`feat:`, `fix:`, `bump:` or `perf:` commit since the last one. A successful release:

- uploads `patches-<version>.mpp` to the GitHub release,
- commits `patches-bundle.json` to `main`, which is the file Morphe Manager looks for.

Signing is optional. Add these under **Settings → Secrets and variables → Actions** to sign the bundle:
`GPG_PRIVATE_KEY` (secret), `GPG_PASSPHRASE` (secret) and `GPG_FINGERPRINT` (variable).

## Build

```sh
./gradlew build
```

The patch bundle is written to `patches/build/libs/`.

## Patches

> **The list below is generated.** It is rebuilt from `patches-list.json` on every release, so
> anything between the `PATCHES_START` and `PATCHES_END` markers is overwritten. Don't edit it by hand.
>
> **Adding a new patch?** Give it a `name` and a `description` in its `patch(...)` block and it is
> added to this list automatically when the release runs. Patches without a `name` are internal
> helpers and are not listed. To refresh the list before a release:
>
> ```sh
> ./gradlew generatePatchesList
> python3 .github/scripts/generate_patches_readme.py FaizAsta/Kimo-patches main patches-list.json README.md
> ```

<!-- PATCHES_START -->
> `main`&nbsp;&nbsp;•&nbsp;&nbsp;19 patches total
<details open>
<summary>📦 Instagram&nbsp;&nbsp;•&nbsp;&nbsp;19 patches</summary>
<br>

**🎯 Supported versions:**

| 456.0.0.53.78 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [120 fps](#120-fps) | Runs the app at your screen's highest refresh rate, up to 120 Hz, for smoother scrolling and animations. |  |
| [Add settings](#add-settings) | Adds settings to control preferences are patching |  |
| [Disable Meta AI](#disable-meta-ai) | Disables Meta AI everywhere: search, chats, comments, Reels, sharing and AI creation tools. |  |
| [Disable ads](#disable-ads) |  |  |
| [Disable disappearing messages swipe](#disable-disappearing-messages-swipe) | Prevents swiping up in a chat from enabling disappearing messages |  |
| [Disable screenshot detection](#disable-screenshot-detection) | Disables screenshots detection in DM |  |
| [Disable typing status](#disable-typing-status) |  |  |
| [Hidden chats](#hidden-chats) | Adds an option to the chat menu that moves the chat to a private inbox, opened from Kimo settings. |  |
| [Hide suggested content](#hide-suggested-content) | Hides suggested stories, reels, threads (Suggested posts will still be shown). |  |
| [Inbox lock](#inbox-lock) | Asks for your fingerprint, face or screen lock before the inbox is shown. |  |
| [Make ephemeral media permanent](#make-ephemeral-media-permanent) | Changes unexpired view once, view twice media to permanent view. |  |
| [Mark as read after reply](#mark-as-read-after-reply) | Adds an option to mark chats as read after replying while viewing DMs anonymously. |  |
| [Mark chat as read manually](#mark-chat-as-read-manually) | Adds option to mark a thread aka message as read manually |  |
| [Pause Reels watch history](#pause-reels-watch-history) |  |  |
| [Save deleted messages](#save-deleted-messages) | Captures incoming DMs locally as they arrive from the server and marks them when the sender deletes them. |  |
| [Send keyboard GIFs](#send-keyboard-gifs) | Sends GIFs picked in the keyboard's GIF picker as animated images in DMs |  |
| [View DMs anonymously](#view-dms-anonymously) |  |  |
| [View live anonymously](#view-live-anonymously) |  |  |
| [View stories anonymously](#view-stories-anonymously) |  |  |

</details>

<!-- PATCHES_END -->
