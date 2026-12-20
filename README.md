<p align="center">
  <img src="docs/icon.png" width="160" alt="Chaos Bell icon: a black chaos star with a bell in its center ring">
</p>

<h1 align="center">Chaos Bell</h1>
<p align="center"><code>Ch40s B311</code></p>
<p align="center">
  <a href="https://github.com/Aunt13psychot1c/Chaos-Bell/actions/workflows/build-my-apk.yml">
![Virtual cash only](https://img.shields.io/badge/CASH-VIRTUAL_ONLY-24c98d?style=for-the-badge)
![Now with vision](https://img.shields.io/badge/CHAOS_BELL-NOW_WITH_VISION-1e90ff?style=for-the-badge)
![Bell Of The Ball](https://img.shields.io/badge/Bell-of-the-ball-Ffffff?style=for-the-badge)

&labelColor=ffffff) 
<img src="https://github.com/Aunt13psychot1c/Chaos-Bell/actions/workflows/build-my-apk.yml/badge.svg" alt="Build My APK"></a>
</p>
<p align="center"><b>AI in a box for Android. Type a command anywhere you type, and Bell answers.</b></p>
<p align="center">📖 <b><a href="MANUAL.md">Read the step-by-step manual</a></b> · ⬇️ <b><a href="https://github.com/Aunt13psychot1c/Chaos-Bell/releases/latest">Download the latest APK</a></b></p>

---

## What she is

Chaos Bell is a small AI assistant that lives inside your phone's text boxes. Texts, Discord, notes, browser, wherever. Type your words, add a command like `?fix` or `?talk` on the end, and Bell rewrites it or answers it right there in place.

No keyboard to switch to. No app to open. Just type and ring the bell. 🔔

## Commands

**Answer commands** (Bell talks back instead of rewriting)

| Command | What it does |
|---|---|
| `?talk` | Answers your question or does the task, straight up |
| `?huh` | Explains the text like you're smart but new to the topic, ending with a STILL FUZZY section |
| `?search` | Searches the web first, then answers |
| `?look` | Same as `?search` |

**Rewrite commands** (yours to edit or delete)

| Command | What it does |
|---|---|
| `?fix` | Fixes grammar, spelling, punctuation |
| `?improve` | Better clarity and flow |
| `?shorten` | Says it in fewer words |
| `?expand` | Adds detail without making stuff up |
| `?formal` / `?casual` | Changes the tone |
| `?emoji` | Sprinkles in emoji |
| `?human` | Makes it sound like a person wrote it |
| `?reply` | Writes a reply to the message |

**Built-in tricks**

| Command | What it does |
|---|---|
| `?chaos` | Surprise me. One random effect, taken all the way |
| `?undo` | Puts back whatever was there before |
| `?translate:xx` | Translates, like `?translate:es` or `?translate:fr` |
| `?copy` `?cut` `?paste` `?replace` | Clipboard moves |

You can make your own commands too, and change the `?` to another symbol if you like.

**Translate cheat sheet.** Swap the `xx` in `?translate:xx` for a two-letter language code:

| Code | Language | Code | Language |
|---|---|---|---|
| `es` | Spanish | `vi` | Vietnamese |
| `fr` | French | `ar` | Arabic |
| `it` | Italian | `ru` | Russian |
| `de` | German | `uk` | Ukrainian |
| `pt` | Portuguese | `hi` | Hindi |
| `ja` | Japanese | `zh` | Chinese |
| `ko` | Korean | `en` | English |

Example: type `hey, thanks for listening!?translate:vi` and Bell swaps it into Vietnamese.

**Just for fun.** Bell takes any 2 to 5 letter code, so you can get weird with it:

- 💻 Code: `js` JavaScript, `ts` TypeScript, `py` Python 🐍, `go` Go, `rs` Rust 🦀, `rb` Ruby, `php` PHP, `cpp` C/C++, `sql` databases, `html` a web page. (`cs` is a coin flip between C# and Czech 😂)
- 🌍 Fun human ones: `tlh` Klingon 🖖, `la` Latin, `eo` Esperanto, `haw` Hawaiian 🌺, `cy` Welsh 🐉, `ga` Irish ☘️, `yi` Yiddish, `sw` Swahili

Results on the fun ones depend on your AI model, so expect some chaos.

## What makes her Bell

- **Claude gets her own slot.** Add an Anthropic key and Bell talks to Claude directly. Gemini, Groq, and any OpenAI-compatible service work too.
- **Web search on every provider.** `?search` and `?look` always check the web first.
- **A small memory.** Write an "About you" note in Settings, and Bell remembers your last few exchanges for an hour so a follow-up makes sense.
- **Pick her colors.** Choose your own color layout from swatches.
- **Pause button.** One tap on the Dashboard and Bell ignores every command until you resume. Your keys stay put.
- **Each provider keeps its own keys,** sorted into their own drawers.
- **No analytics.** Your keys are stored encrypted on your phone.

## Get her on your phone

No computer, no zip files. Just your phone.

**1. Download**
Open **[the latest release](https://github.com/Aunt13psychot1c/Chaos-Bell/releases/latest)** and tap the file that ends in **.apk**.

**2. Install**
Open the downloaded file. Android will say your browser isn't allowed to install apps yet. Tap **Settings**, switch on **Allow from this source**, go back, and tap **Install**.
If Play Protect pops up a warning, tap **More details**, then **Install anyway**. Bell isn't from the Play Store yet, so Google just doesn't know her.

**3. Let her work (the restricted-setting unlock)**
Bell uses Android's accessibility service to see the command you type. Android locks that switch for any app that didn't come from a store, and it **hides the unlock until you've been told no once**. So the order matters:
- Go to **Settings > Accessibility > Installed apps** and tap **Chaos Bell** (she'll look greyed out). You'll get a pop-up: **"Restricted setting"** or, on Samsung, **"App was denied access."** Tap **OK** / **Close**. This "no" is what unlocks the next step.
- Now go to **Settings > Apps > Chaos Bell**, tap the **⋮** in the top corner, then **Allow restricted settings**, and confirm with your PIN or fingerprint.
- Go back to **Settings > Accessibility > Installed apps > Chaos Bell** and switch her on.

You only do this once. Updates keep the permission.

**4. Give her a brain (your own API key)**
Bell doesn't come with AI built in. You plug in your own key, so it's your account and your usage. See **[Get your own AI key](#get-your-own-ai-key)** below.

**5. Ring the bell**
Type something anywhere, add `?fix` or `?talk` on the end, and watch. 🔔

**Updating later:** grab the newest .apk from the same Releases page and install it right over the old one. Your keys, commands, and settings stay put.

## Get your own AI key

Pick one provider. You can add more later.

| Provider | Cost | Good for |
|---|---|---|
| ⚡ **Groq** | Free tier | Fast, easiest place to start |
| 🔵 **Google Gemini** | Free tier | Solid all-rounder |
| 🟣 **Claude (Anthropic)** | Paid | The smartest answers |
| 🧩 **Custom** | Varies | Any OpenAI-compatible service (Fireworks, OpenRouter, your own server) |

Bell's Keys screen has a **Get your API key ↗** link that jumps straight to the right page for the provider you picked.

### Groq, step by step

1. Make an account at **[console.groq.com](https://console.groq.com)** and log in.
2. Go to **[API Keys](https://console.groq.com/keys)**, tap **Create API Key**, name it something like *Chaos Bell*, and **copy it right away**. Groq only shows it once.
3. In Bell, go to **Settings > Model Provider** and pick **Groq**.
4. On the **API Keys** screen, paste your key and tap **Add Key**. Bell tests it before saving.
5. Back in **Settings > Model**, pick **openai/gpt-oss-120b** (the default).

### "Your API key doesn't have access to this model"

Groq lets a project limit which models it can use. If your project has a list and Bell's model isn't on it, Bell gets turned away. To fix it:

1. In the Groq console, tap the **project name** at the top (next to *Personal*), then **Manage Projects**.
2. Find the project your key lives in and tap **View** under *Rate Limits*.
3. Under **Allowed Models**, tap **Edit**.
4. Tick **openai/gpt-oss-120b** (and any others you want), then **Save**.

Try your command again and she'll ring. 🔔

## Building from source

```bash
git clone https://github.com/aunt13psychot1c/chaos-bell.git
cd chaos-bell
./gradlew assemblePreview
# APK lands in app/build/outputs/apk/preview/
```

Needs JDK 21 and the Android SDK. The `preview` build is signed with a throwaway debug key and installs as a separate "Chaos Bell Preview" app, handy for testing. Real releases come from the **Release Chaos Bell** workflow.

## Credits

Chaos Bell is built on [SwiftSlate](https://github.com/Musheer360/SwiftSlate) by Musheer Alam. Huge thanks to him for the foundation she grew out of. 🌹

Made by **Aunt13Psychot1c**, Queen of Chaos.

## Support

If Bell makes your life easier, [🍕 buy me a pizza](https://buymeacoffee.com/aunt13psychot1c). It keeps the chaos running and the app free.

## License

MIT. See [LICENSE](LICENSE).
