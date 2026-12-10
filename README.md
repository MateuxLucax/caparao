<h1 align="center">Caparaó</h1>

<p align="center">
  <img src="https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
</p>

<p align="center"><b>Brew better coffee with the scale you already have.</b></p>

Caparaó turns the [Timemore Dot](https://www.timemore.com) into a brewing guide. It walks you through espresso, filter
and French press by weight and time, remembers what each coffee needs, and tells you what to change after you taste
the cup. No account and no ads; your brews stay on your phone unless you connect your own server.

<p align="center">
  <b>Android 12+ · Wear OS 3+ · English and Brazilian Portuguese</b><br>
  On Google Play and as signed APKs in <a href="../../releases">Releases</a> · <a href="PRIVACY.md">Privacy policy</a>
</p>

## Dial in every coffee

A new bag rarely brews like the last one. Caparaó keeps the grind, water temperature and dose that work for each
coffee in each recipe, and moves them one step at a time from what you tasted.

<table>
<tr>
<td width="25%" align="center" valign="top"><img src="assets/demo/coffee-step.png" width="200" alt="Coffee step of a filter brew: the picked bag shows its tasting notes and its adjusted grind and dose beside the recipe's values"><br><b>Pick the coffee</b><br>Its grind, temperature and dose come with it. One tap brews as the recipe says instead.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/rating.png" width="200" alt="How was it? screen with the taste choice, the bag's tasting notes and the star rating"><br><b>Rate when you taste it</b><br>Sour, balanced or bitter, which of the bag's notes showed up, and a rating. A quiet reminder asks a few minutes after the brew.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/suggestion.png" width="200" alt="Suggestion screen proposing a coarser grind, with the brew time against the target, the taste and the notes found as reasons"><br><b>Get one clear change</b><br>Grind or temperature, one step, with the reason. Save it for that coffee or leave it.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/coffee-detail.png" width="200" alt="Coffee detail with the coffee left as a liquid level, the average rating, the notes found and its adjustments per recipe"><br><b>See how it is going</b><br>What is left and how long it lasts, the average rating, how often each note showed up, and its adjustments.</td>
</tr>
</table>

## Brew with a guide

Each method has its own colour, from the brew screens to the home-screen widgets. The live brew fills the screen like
the cup does: your curve rises in the liquid while the recipe's plan waits above it.

<table>
<tr>
<td width="25%" align="center" valign="top"><img src="assets/demo/home-live.png" width="200" alt="Home in Manual mode with the live weight, the timer and the curve rising in the liquid"><br><b>Live scale</b><br>Weight, timer and flow in real time, with tare and timer controls. Save what you brewed by hand as a brew.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/guide-pour.png" width="200" alt="Guided filter pour with the target weight, the pace behind the plan and the curve over the planned one"><br><b>Guided pours</b><br>Bloom, pours and waits by weight and time. Your curve rises over the recipe's plan, with ahead or behind feedback and alerts.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/espresso-live.png" width="200" alt="Espresso extracting with its yield, ratio, timer and target time"><br><b>Automatic espresso</b><br>Tares on the cup, starts on the first drop and stops when the flow does.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/french-press.png" width="200" alt="French press steeping with the countdown to the press and the pour curve"><br><b>French press</b><br>Water, steep timer and the press reminder, with a guided finish.</td>
</tr>
</table>

## Keep what works

<table>
<tr>
<td width="25%" align="center" valign="top"><img src="assets/demo/recipe-editor.png" width="200" alt="Recipe editor with dose, ratio, grind, temperature, ideal time and a timeline of the steps"><br><b>Your recipes</b><br>Built-in espresso, V60, Melitta and French press recipes, and your own, with a timeline of the steps.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/adjustment.png" width="200" alt="Adjustment screen for one coffee and recipe, with grind, temperature and dose steppers and the history of changes"><br><b>Every change, explained</b><br>What each coffee changes in a recipe, and where each change came from.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/brews.png" width="200" alt="Brews list with a brew to rate on top and rated brews showing coffee, recipe, grind, taste and stars"><br><b>Every brew</b><br>What is waiting for a rating first, then coffee, recipe, grind, taste and stars. Filter by coffee.</td>
<td width="25%" align="center" valign="top"><img src="assets/demo/data.png" width="200" alt="Saved filter brew with its curve over the recipe's plan, the target time and the time, ratio, dose and flow"><br><b>Curves</b><br>Every brew's curve over the recipe's plan, with time, ratio, dose and flow.</td>
</tr>
</table>

## And also

- **On your wrist:** the Wear OS app mirrors the scale and the current pour, with the step, the pace, tare and timer
  buttons, a vibration on each step and a finish alert.
- **Coffee shelf:** track bags by country, region, farm, variety, process, roast date, weight and tasting notes. Read a
  bag label on your phone, reuse details as you type, or open another bag with the coffee's recipe adjustments. See
  how much coffee is left and how many days it may last. Log coffee used even when you brew outside the app.
- **Tweaks while you prepare:** change the espresso dose, grind and temperature before the shot, for this brew only.
- **Analytics:** estimated caffeine now and through bedtime, and the week's coffee use against the last.
- **Home-screen widgets:** the last brew with a shortcut to brew it again, caffeine now and at bedtime, and brews per
  day over the last 7 days.
- **Scale battery:** the Dot's battery percentage sits in the top bar while it is connected, and turns red at 20%.
- **Offline first:** no account and no server. The rating reminder is a local notification.
- **Your data, your server:** optionally, each brew goes to any server that follows the
  [exporter's upload contract](https://github.com/MateuxLucax/timemore-dot-prometheus-exporter/blob/main/testdata/contract/README.md),
  such as [timemore-dot-prometheus-exporter](https://github.com/MateuxLucax/timemore-dot-prometheus-exporter), and from
  there to Prometheus and Grafana. Coffees, adjustments, taste and tasting notes never leave the phone.
- **Label reading:** Coffee bag photos and text are processed on-device and deleted after reading; neither is sent to Google. The text model is delivered through Google Play services, which may send diagnostics about performance and use; see [ML Kit privacy terms](https://developers.google.com/ml-kit/terms).

The screens above are emulator captures with a scripted scale standing in for the Dot.

## Troubleshooting

| What you see | What to do |
|---|---|
| "Scale not found" | Turn the Dot on and bring it closer. It connects to one phone at a time: close the Timemore app or another phone using it. |
| "Scale won't pair" | The Dot remembers one phone. Hold its button (under the scale) until the light blinks fast, then tap Retry. |
| "Nearby devices not allowed" | App settings → Permissions → Nearby devices → Allow. |
| The espresso doesn't start | Put the cup down and leave it still for a second: the app tares, then waits for the first drops. If nothing happens after a few seconds, tap "Tare now". |
| The espresso doesn't end | It ends about 4 s after the weight stops rising. Tap Stop to end it yourself. |
| Brews stay "Only on this phone" | Brews tab shows the last upload error and its fix. Test the server in Settings. |
| Server on your home network times out | Android 17 needs the local network permission: allow it when the app asks, or in App settings → Permissions → Nearby devices. |
| "Wrong token" | The token in Settings must match the server's `AUTH_TOKEN`. |

The connection screen has **Copy debug log** for bug reports; it never contains the scale's address or name.

## Architecture

```mermaid
flowchart LR
    dot["Timemore Dot<br/>BLE"] -->|"weight, flow, timer"| app["Caparaó<br/>phone app"]
    app -->|"tare, timer, battery"| dot
    app <-->|"Data Layer"| watch["Wear OS<br/>companion"]
    app --> room[("Room<br/>brews, curves, recipes")]
    room -.->|"optional: POST /api/v1/brews"| srv["your server<br/>(exporter)"]
    srv -.-> prom[("Prometheus")] -.-> graf["Grafana"]
```

- **Kotlin, Jetpack Compose and Material 3 Expressive**, with Roboto Flex and Material You colors in light and dark, one
  ViewModel per screen and manual dependency injection.
- **Layers, one way:** `model ← data ← brew ← sync ← ui`, enforced by a test.
  - `data`: the Dot's BLE protocol (frame decoder, CRC, handshake, reconnect with backoff), Room storage, the upload client.
  - `brew`: pure brew logic fed with timed readings: espresso and filter detectors, flow smoothing, French press
    finish tracking and recipe step tracking.
  - `sync`: WorkManager uploads with retries and readable errors.
  - `ui`: onboarding, home, guided brew, recipes, brews and settings.
- **Modules:** `app` (phone), `wear` (watch) and `wearlink` (shared watch snapshot), plus two plain Kotlin modules:
  `model` (shared types) and `brew` (the brew logic, whose tests run without Android).
- **Tested against real data:** detectors replay sessions recorded from a real Dot; screens are covered by Robolectric
  tests; `scripts/e2e.sh` runs the app against the pinned exporter on an emulator.
- **Checks:** `scripts/check.sh quick` runs the `model` and `brew` tests and the app tests that need no Robolectric in
  about 6 s; `scripts/check.sh` runs everything, with unit tests in parallel forks. Lint warnings fail the build, and
  the debt that predates this rule is listed in each module's `lint-baseline.xml`. In CI, a dependency that fails to
  download is retried once after a minute, and the log says when a repository is rate limiting. Dependencies come from
  Google's Maven Central mirror first, with Maven Central as the fallback. Workflows are linted with actionlint and
  zizmor.
- **Screens:** `scripts/screens.sh record` renders 27 key states in English light and pt-BR dark, plus 6 on a 320 dp
  pt-BR dark screen, and `scripts/screens.sh compare` checks them against the last record. CI records them on every
  push to `main`; on a pull request that touches the app, it compares them against `main` and comments with the
  screens that changed. A pull request that changes UI code, layouts, drawables or strings links that comment as
  `CI screens: <link>`, or attaches screenshots marked pt-BR and dark.
  `-PscreenTests.slowQueryMs=30` reruns the screen tests against a slow database.

Decisions and pending work live in the [issues](https://github.com/MateuxLucax/caparao/issues). New issues start
from a template with testable acceptance checkboxes. Pull requests over 400 production lines fail the size check
unless labeled `large-ok`, and a weekly workflow publishes delivery metrics in the pinned
[Delivery metrics](https://github.com/MateuxLucax/caparao/issues/734) issue. Closed issues must carry
acceptance checkboxes, and Dependabot pull requests get their dependency verification entries added when every new
signature comes from a key already trusted.

Releases go through a release pull request into `release`. Its Audit table checks every pull request merged since the
last release against its issue's acceptance, screens, migrations, README and both locales, and the release validation
fails while a gap is open. Close a gap in the issue, or label the pull request `audit-ok` with a comment giving the
reason. Only the signing and Play upload jobs run in the `release` environment, which holds their secrets.

## App copy

Every string ships in English and Brazilian Portuguese, side by side.

- Speak to the person without a subject: "Turn on Bluetooth", not "We need Bluetooth" or "The app needs Bluetooth".
- Use sentence case, short labels and familiar coffee words: dose, ratio, grind, bloom, steep.
- Name permissions as Android does: Nearby devices / Dispositivos por perto, Notifications / Notificações.
- Say where data is stored once, where it matters, such as the server setting. Don't repeat the reassurance.
- Sending is one brew going to the server; syncing is the state of all of them.
- An error says what happened and what comes next: "Server error. Sending again later."
- Skip hints that repeat what the screen already shows, such as "tap to change".
- Write pt-BR as a Brazilian would say it, not word for word from English.

## License

Proprietary, all rights reserved. See [LICENSE](LICENSE).
