# Opening screen

Design for SMscanner, used in block 0 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

> The logo animation loops on the canvas; the picture shows one moment of it. See the storyboard board for the frames and SPEC 3.4 for the timings.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/RZp8YM7aDT3hZrE7sFtmgE

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | Opening animation (loops here) | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | Frame by frame | [Storyboard.png](boards/Storyboard.png) | [Storyboard.html](boards/Storyboard.html) |
| 3 | Welcome 1 · Scan any page | [Welcome.png](boards/Welcome.png) | [Welcome.html](boards/Welcome.html) |
| 4 | Welcome 2 · Reads the words | [Welcome2.png](boards/Welcome2.png) | [Welcome2.html](boards/Welcome2.html) |
| 5 | Welcome 3 · Kept on your phone | [Welcome3.png](boards/Welcome3.png) | [Welcome3.html](boards/Welcome3.html) |

### Opening animation (loops here)

<img src="boards/Main.png" alt="Opening animation (loops here)" width="300">

### Frame by frame

<img src="boards/Storyboard.png" alt="Frame by frame" width="380">

### Welcome 1 · Scan any page

<img src="boards/Welcome.png" alt="Welcome 1 · Scan any page" width="300">

### Welcome 2 · Reads the words

<img src="boards/Welcome2.png" alt="Welcome 2 · Reads the words" width="300">

### Welcome 3 · Kept on your phone

<img src="boards/Welcome3.png" alt="Welcome 3 · Kept on your phone" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Opening screen · logo animation

### Section: First-run welcome

#### How the opening works

• Every start: SMscanner black. The white corners close in (0.2 to 0.6 s), a green scan line sweeps down and turns the top of SM green (0.6 to 1.4 s), then the name fades in (1.4 to 1.8 s). Home opens as soon as the app is ready; the animation never keeps you waiting.
• On Android 12 and later this runs on the system start-up screen, which allows an animated icon of about 1 second, so the corners and the sweep fit there; the name fades in on SMscanner's own first frame.
• If the phone's Remove animations setting is on, the finished logo shows straight away.
• The canvas plays it on a loop so you can watch it; the app plays it once.

#### First-run welcome

• Shown once, after the opening animation, the first time SMscanner is opened. SKIP goes straight to Home; the pages can be seen again from Settings › About.
• Swipe or tap NEXT to move between the three pages; the dots show where you are.
• Page 3: "Tell me when a new version is out" is ticked by default. GET STARTED then asks Android for notification permission (Android 13 and later). If you say no, SMscanner shows a small update banner on Home instead.
• The camera permission is not asked here. It is asked the first time you tap the camera button.
