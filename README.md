# JapApp

**One phone, two languages, zero awkward pointing at menus.**

**[Download JapApp.apk](https://github.com/Mattbatt84/JapApp/raw/main/JapApp.apk)** — signed release v2.5, ready to sideload. The APK also sits right at the top of this repo (`JapApp.apk`) so you don't have to go digging through menus or build anything.

JapApp turns an Android phone into a two-way interpreter you can drop on a table or bar between two people: **English or Nederlands ↔ 日本語** (plus **Aussie mode** for broad, colourful Australian English and a laugh). One half of the screen faces each person — the top half is flipped upside down so whoever is sitting across from you can read their side right-way-up. Talk normally. JapApp works out who is speaking, turns it into text, translates it, and says it back out loud in the other language, automatically.

No button mashing between sentences. No typing. Just talk.

## Get the app in about 30 seconds

1. Tap **[JapApp.apk](https://github.com/Mattbatt84/JapApp/raw/main/JapApp.apk)** (or open `JapApp.apk` from the repo's front page).
2. On your phone, allow installs from your browser or file manager if Android asks, then open the downloaded APK and install it.
3. Open JapApp → tap **Start Conversation** → add your Mistral API key when prompted (paste, type, or point the camera at it and tap **Scan key**).
4. Put the phone on the table, tap **Start Conversation**, and try not to argue about who pays.

**Heads-up on the vibe coding:** this entire thing was vibe-coded — left, right and centre. Every screen, every tweak and the occasional "let's try that and see what happens" was built through an AI-assisted back-and-forth. Use it at your own peril. That said, from what we've seen it works perfectly fine in real use — two people, one phone, English in one side and 日本語 out the other. Treat it like a fun, genuinely useful personal project rather than mission-critical software, and if something goes sideways you can always close the app and start a fresh conversation.

---

## What it feels like

- **Start Conversation** once, then speak naturally in English or Japanese.
- Each person gets their own side of the screen with big, clear text, a flag, and a live "what's happening now" status.
- The speaker sees a live waveform while they talk; the other side sees a friendly thinking indicator while it translates.
- When the translation is ready, it appears on the other half and is spoken aloud in a natural voice.
- **Tap to speak bubbles** sit in each half — tap yours to say "this one's mine" and lock the next sentence to your language. Handy in a noisy bar, or when auto-detection guesses wrong.
- The translation stays on screen so both people can check it, replay it, and keep the conversation moving.

## Nederlands ↔ 日本語 (Dutch, direct)

For Dutch friends in the group, swap the upright side from **English** to **Nederlands** using the second selector on the home screen. Pick **日本語** on the rotated side and you've got a direct **Nederlands ↔ 日本語** interpreter — no English stopover in the middle:

- Dutch goes in: “Waar is het toilet?” → direct Japanese out: “トイレはどこですか？” — displayed on the top half and spoken in the Japanese voice.
- Japanese goes in → direct Dutch out on the bottom half, spoken by **Lotte** (Mistral's working Dutch preset) or the phone's own `nl-NL` device voice.
- **Want a male Dutch voice?** Mistral's listed Willem (`voice_3160`) and Wouter Flemish (`voice_3157`) presets are rejected by the TTS API and just fall back to Lotte, so they've been removed from the picker. Use Mistral **voice cloning** to create a male Dutch voice from a short recording, then paste the cloned voice ID into **Settings → Audio → Custom Dutch voice ID**. It overrides Lotte and is used for Dutch speech (if the ID is wrong you'll see the error rather than a surprise female voice).
- All speech recognition now uses Mistral's file transcription endpoint (54 languages, including Dutch and Japanese) for accuracy; the old realtime stream is bypassed.
- The Dutch half gets its own flag, orange/brown colours, Dutch statuses (“Spreek gewoon”, “Luisteren…”, “Denken…”, “Vertalen…”, “Spreken…”, “Gepauzeerd”) and a “Tik om te praten” tap bubble.
- Translation is a single direct Mistral request between Dutch and Japanese; there's no English bridge. Fast/Natural modes, Japanese polite/casual style, and the cost meter all work the same.
- The home screen has two little selectors: **English / Nederlands** for the upright side, and **日本語 / Aussie** for the rotated side. Any combination works (English ↔ 日本語, Nederlands ↔ 日本語, English ↔ Aussie, Nederlands ↔ Aussie).

## Aussie mode (the joke one)

On the home screen there's a selector: **日本語** or **Aussie**. Flick it to Aussie and the whole app changes gear:

- The main-page graphics swap from the Mt Fuji / pagoda / cherry-blossom scene to an **Aussie outback sunset** — Uluru, eucalyptus trees, a kangaroo silhouette and the Southern Cross — and the subtitle becomes `English ↔ Aussie`.
- The top rotated half becomes the **Aussie** side: Australian flag, green-and-gold colours, and statuses like “G'day — have a yarn”, “Havin' a squiz…”, “Chuckin' it through the translator…” and “Paused, ya legend”.
- Speak plain English and it translates into **broad, colourful Australian slang** — “G'day”, “mate”, “cunt”, “bloody”, “no worries”, “servo”, “arvo”, “bottle-o”, “chuck a U-ey”, “ya legend” — then says it back. Swearing is part of the joke; it's colourful by design, so don't put it on the big screen at your nan's birthday unless she's into that.
- Tap the **Tap to yarn** bubble on the Aussie side to pin the next sentence as Aussie, and it translates back into plain English.

Aussie and plain English use the same speech recogniser, so auto-detection can't tell who's who: by default speech in Aussie mode is treated as **English → Aussie**, and the bubble switches that side to **Aussie → English** for the sentence. It uses an English Mistral voice by default (pick **Device voice** for the phone's `en-AU` voice if it has one). The mistral costs are identical to Japanese mode.

## Everything inside

- **Two-language conversation screen** — split 50/50, top half rotated for the person opposite, big readable text, speaker flags, clear status messages for listening, thinking, translating, speaking, paused and reconnecting.
- **Selectable languages on both sides** — English or Nederlands on the upright half, 日本語 or Aussie on the rotated half. Each language has its own flag, colours, statuses, tap bubble, translation style and voice; Nederlands ↔ 日本語 is translated directly.
- **Automatic language detection** — English, Nederlands and Japanese are picked up on the fly (the selected pair is shortlisted for recognition). Tap-to-speak bubbles force a language whenever you want to be sure, including the Aussie side when both halves use English.
- **Accurate transcription** — every pair now uses Mistral's file transcription endpoint (54 languages, including Japanese and Dutch) after the sentence ends, prioritising accuracy over instant streaming. It adds a second or two of latency but stops common-phrase mis-hearings.
- **Accurate & fast translation** — **Fast** (Mistral Small) is the default again for quick replies with the strict "translate exactly this transcript, never substitute a common phrase" instruction; **Natural** (Mistral Large with reasoning/context) is still selectable for tricky sentences. Polite or casual Japanese is available too. Silence wait defaults to 400 ms.
- **Testing back-translation** — Settings → Translation → **Testing: back-translation on 日本語 side** adds a small testing line on the Japanese half showing what its Japanese text means back in English/Nederlands. Off by default; uses one extra Fast Mistral request per English/Dutch line when enabled.
- **Cleaner microphone by default** — uses Android's raw `VOICE_RECOGNITION` source with echo/noise processing off by default, longer 500 ms pre-roll and a lower VAD threshold so far-field Japanese/Dutch sentences aren't clipped; the old echo/noise switches remain in Settings if you need them.
- **Real voice playback** — translated phrases are spoken automatically with a choice of English and Japanese voices, adjustable speed and volume. If Mistral speech is unavailable, the phone's built-in voice takes over.
- **Conversation history** — replay or copy any earlier line from the session, or clear it when you're done. History is temporary and lives only for that conversation.
- **Tap-to-speak bubbles** — a clear, tappable mic bubble on each half that interrupts playback, listens straight away, and pins the language for that sentence.
- **Cost tracking** — see what the current chat has cost, what the last chat cost, and today's running total. Figures are worked out from the actual usage Mistral reports at current list prices, and the daily total is saved on the device.
- **No typing needed for setup** — add your Mistral API key by pasting it, typing it, **scanning the key text with the camera** (on-device OCR), or **scanning a QR code with a live in-app viewfinder** (point the camera at the QR, it grabs it automatically). If a phone already has the key saved, Settings → **Show QR** displays it as a QR so another phone can scan it instead of typing it again.
- **Tune it to the room** — mic sensitivity, optional noise suppression / echo cancellation (both off by default for accuracy), silence wait time, voices, speeds, volume, text size, dark/light theme, screen brightness, keep-screen-awake, swap which language gets the rotated half, and history visibility.
- **Connection and diagnostics at a glance** — internet and translation-service status on the home screen, plus latency figures, token/audio usage, provider info, error messages, a 3-second microphone test, and English/Japanese voice tests.
- **Works offline-ish where it can** — the API key is stored encrypted on the phone, device text-to-speech is a built-in fallback, and OCR runs on-device. The actual speech recognition and translation use Mistral, so you do need a connection for a conversation.

## Why Mistral? (and how stupidly cheap it is)

JapApp doesn't use a subscription service or its own servers. It brings your own **Mistral API key** and talks straight to Mistral for the two-way magic:

- **Speech → text:** Mistral Voxtral listens to whoever is speaking and hands back the words, live.
- **Translation:** a Mistral chat model turns the sentence into natural English or Japanese, with a fast mode and a more thoughtful natural mode.
- **Text → speech:** Mistral Voxtral reads the translation aloud in a proper voice; the phone's built-in voice is only the backup.

That's the whole reason it needs a key: **two-way communication** — listening, translating and speaking back. Without a key you can still open the app and poke around, but it won't translate anything.

**Where to get a key:** [console.mistral.ai](https://console.mistral.ai) → API Keys. Creating a key is free. Paste it into Settings (or the prompt when you tap Start Conversation), or let the camera scan it. It's checked with Mistral before saving and then stored encrypted on your phone.

**What it costs:** Mistral is pay-as-you-go and the rates are next to nothing. These are the rates JapApp uses to estimate costs (current list prices, December 2026):

| What it does | Mistral service | Price |
|---|---|---|
| Live speech to text | Voxtral Mini Transcribe Realtime 3 | $0.008 per minute of audio |
| Speech to text fallback | Voxtral Mini Transcribe 3 | $0.0035 per minute |
| Fast translation | Mistral Small 4 | $0.15 per million input tokens, $0.60 per million output tokens |
| Natural translation | Mistral Large 4 | $0.70 per million input tokens, $2.10 per million output tokens |
| Speaks the translation | Voxtral Mini TTS 3 | $13 per million characters |

In real terms, a short exchange costs a fraction of a penny — a whole ten-turn chat is typically around a penny or two, and even a long session is pocket change. You can check official rates at [mistral.ai/pricing](https://mistral.ai/pricing) and the docs at [docs.mistral.ai](https://docs.mistral.ai).

JapApp keeps a running cost meter for **this conversation**, **last conversation** and **today's total**, worked out from the actual audio seconds, tokens and characters Mistral reports. It's a very good running estimate rather than an official bill — Mistral's billing endpoint is Enterprise-only, so the real invoice lives in your Mistral console. Clear the app's storage and the encrypted key/local totals go away; revoke a key any time from the Mistral console.

## How it works, in plain English

1. **Listen.** While the conversation is running, JapApp keeps an ear on the microphone, ignores silence, and notices when someone starts and stops talking.
2. **Understand.** The sentence is streamed to Mistral's realtime speech-to-text service. The text comes back as it is spoken, and JapApp works out whether it is English or Japanese (or uses the side you tapped).
3. **Translate.** The finished sentence is sent to a Mistral language model with a simple brief: translate naturally for a real conversation, not word-for-word. Fast mode keeps it snappy; Natural mode keeps a little recent context. For Japanese you can ask for polite or casual tone.
4. **Speak.** The translation is displayed on the other person's half and read aloud through Mistral's text-to-speech. While the phone is talking, listening pauses so it doesn't hear itself, then starts again as soon as playback ends.
5. **Keep going.** Each turn is added to the in-session history, the current and daily cost totals are updated, and JapApp goes straight back to listening. If the internet blips, it pauses, says "Reconnecting…", and picks up again when the connection returns.

A few more human details:

- **Two people, one screen.** Japanese is on the rotated top half by default so the person opposite reads it upright; English is on the bottom. There's a swap button if you'd rather flip it.
- **Clear state, always.** Each half tells its own story: *Listening…*, *Thinking…*, *Translating…*, *Speaking…*, *Paused*, *Reconnecting…* — in the language of that half.
- **Your key stays yours.** The app does not ship with an API key. You add it once in Settings (or when you first tap Start Conversation). It is checked with Mistral before saving, then stored encrypted on the phone with Android Keystore. It never appears in logs or in full on screen.
- **Costs are honest-ish.** Mistral's billing dashboard is Enterprise-only, so JapApp totals the actual audio seconds, tokens, and characters each request reports and turns that into a cost at current list prices. Treat it as a very good running estimate, not a bank statement.

## What it's built with

Native Android, Kotlin, and Jetpack Compose — no web wrapper, no clutter. The phone talks to Mistral for speech-to-text, translation, and speech; Google ML Kit reads API keys from photos on-device; Android's own text-to-speech is the safety net for playback.

Under the hood that means: a continuous microphone with echo/noise handling, a voice-activity detector so silence doesn't get sent off for translation, a streaming WebSocket for live transcription, a small chat request for translation, text-to-speech with automatic fallback, a network watcher that retries gracefully, and a handful of unit tests for the pure logic. If you really want the wiring diagrams and file-by-file detail, it's all in [`docs/`](docs/).

## Getting started

**What you need**

- An Android phone on **Android 9 through Android 16**.
- A **Mistral API key** (from the Mistral console).
- An internet connection for conversations.

**Pick your languages**

On the home screen choose the upright side (**English** or **Nederlands**) and the rotated side (**日本語** or **Aussie**). Both choices are remembered.

**Add your key**

Open JapApp → **Settings** → **Mistral API key** → **Add / scan key**. Type or paste the key, tap **Scan key** to photograph the text on another screen, or tap **Scan QR** to open the **live QR scanner** — allow camera access, point at a QR code containing a key, and it fills the field as soon as it reads it. Check the wrapped key and character count, tap **Verify & save**, and you're in. You can also just tap **Start Conversation** — if no key is saved yet, JapApp asks for one first.

Got the key on one phone already? Settings → **Show QR** on that phone displays the saved key as a QR for another phone to scan with **Scan QR**. The QR contains the raw key, so only show it to your own phones and never post or screenshot it publicly. If you'd rather not install anything from here, ignore the build steps below and just grab **[JapApp.apk](https://github.com/Mattbatt84/JapApp/raw/main/JapApp.apk)**.

**Build it yourself**

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

For the signed, minified release build, use `.\gradlew.bat :app:assembleRelease`; the APK lands in `app\build\outputs\apk\release\app-release.apk`. You'll need JDK 17 and the Android SDK, with `sdk.dir` set in `local.properties`.

## Handy things to know

- **Switch languages on the home screen** — English or Nederlands on the upright side, 日本語 or Aussie on the rotated side. The choices are saved.
- **Tap the bubble on either half** to jump in while the other person's translation is still playing; it stops the playback and listens immediately. The tapped side shows the live listening waveform/status; the other half immediately switches to a distinct muted-mic **standby** animation (e.g. “Wachten op 日本語…”, “Waiting for Nederlands…”) so it's obvious only one side is listening, then moves to thinking while the sentence is processed. On English ↔ 日本語 and Nederlands ↔ 日本語 the recogniser still auto-detects whoever actually speaks next, so tapping one bubble can never force the other person's speech through the wrong language. On Aussie modes the bubble also pins the Aussie direction because English and Aussie share the same recogniser code.
- **Pause / End lives in the small centre pill** between the two halves, alongside history, swap, and (when auto-detect is off) a manual EN/NL/日/AU toggle for the selected pair.
- **The History button** shows the whole conversation with replay and copy buttons, plus the cost of this conversation and today's total.
- **Settings → Tests** lets you check the microphone and both voices before you're relying on it in public.
- **Settings → Show QR** is the quick way to move your Mistral key to another phone in the group: show the QR on the phone that has the key, scan it with **Scan QR** on the new phone, verify and save. QR generation and scanning are fully offline; the raw key is inside the QR, so keep it between your own devices.
- **Past conversations aren't stored.** Close the conversation and the history is gone; only your settings, daily cost totals, and encrypted key stay on the phone.
- **Aussie mode is for laughs and marketing.** The translator is deliberately loose, slang-heavy and sweary. In Aussie mode, plain speech defaults to English → Aussie; tap the Aussie side to go the other way. Japanese mode behaves exactly as before.
- **Dutch voices** — Nederlands uses Mistral's working Dutch preset **Lotte (`voice_3145`)** by default, or the phone's `nl-NL` device voice. Mistral's older Willem/Wouter male presets are no longer accepted; use a cloned voice ID in the optional Custom Dutch voice ID field for a male voice. Device voice may need Android's Dutch voice data installed. Live Dutch speech recognition uses file transcription (no realtime error).

## Limits and housekeeping

- Conversations need a working Mistral connection. When the network drops, JapApp shows *Reconnecting…* and retries; it does not pretend to translate offline.
- OCR is best with a straight-on, glare-free photo of the key. It can mix up similar-looking characters, so check the field and character count before saving — Mistral verification catches anything wrong anyway.
- **Scan QR opens a live camera viewfinder** (CameraX preview + ZXing decode, all on-device) and needs camera permission; if you deny it, the dialog offers an **Allow camera** button. Hold the QR inside the white frame until the key fills the field. No photo is taken or saved.
- The interface is portrait-only and tuned for a phone sitting between two people.
- Cost figures use published list prices as of December 2026 and are an estimate.
- Mistral handles speech recognition, translation, and the main voices; the phone's built-in voice is only a fallback if Mistral speech is unavailable.

## Licence

MIT — see [LICENSE](LICENSE). Copyright (c) 2026 Mattbatt84.
