# 03 Crop

Design for SMscanner, used in block 4 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/SbrLYuJNGhZCFgvCEXhvjj

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Opened because the edges were unclear | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Dragging a corner, magnifier | [Dragging.png](boards/Dragging.png) | [Dragging.html](boards/Dragging.html) |
| 3 | 3 · Auto Crop off, whole photo | [AutoCropOff.png](boards/AutoCropOff.png) | [AutoCropOff.html](boards/AutoCropOff.html) |
| 4 | 4 · No page found | [NoPage.png](boards/NoPage.png) | [NoPage.html](boards/NoPage.html) |
| 5 | 5 · Corners crossed | [Crossed.png](boards/Crossed.png) | [Crossed.html](boards/Crossed.html) |
| 6 | 6 · Back pressed | [Discard.png](boards/Discard.png) | [Discard.html](boards/Discard.html) |

### 1 · Opened because the edges were unclear

<img src="boards/Main.png" alt="1 · Opened because the edges were unclear" width="300">

### 2 · Dragging a corner, magnifier

<img src="boards/Dragging.png" alt="2 · Dragging a corner, magnifier" width="300">

### 3 · Auto Crop off, whole photo

<img src="boards/AutoCropOff.png" alt="3 · Auto Crop off, whole photo" width="300">

### 4 · No page found

<img src="boards/NoPage.png" alt="4 · No page found" width="300">

### 5 · Corners crossed

<img src="boards/Crossed.png" alt="5 · Corners crossed" width="300">

### 6 · Back pressed

<img src="boards/Discard.png" alt="6 · Back pressed" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Adjusting the crop

### Section: When something is wrong

#### How the crop screen works

• Opens after a photo only when the app is unsure of the page edges (default). Settings can make it open after every photo, as in OKEN, or never.
• The top message says why it opened. It fades after 3 s.
• 8 handles: 4 corners and the middle of each edge. A corner moves on its own; an edge handle moves that whole edge and keeps it parallel.
• While you drag, a magnifier shows the area under your finger at 2.6× with a crosshair, on the side of the screen away from your finger.
• Handles snap to a detected page edge when they come within about 12 px, and can't leave the photo.
• Auto Crop on: the detected corners. Off: the whole photo. Turning it back on returns to the detected corners.
• Retake: deletes this photo and goes back to the camera.
• Continue: keeps this crop and goes back to the camera for the next page. With "After every photo" it opens Review instead, as in OKEN (to be confirmed on your phone).
• The original photo is always kept, so the crop can be changed later in Review, even made bigger.

#### When something is wrong

• No page found: the corners start at the photo's corners and the message says so. You drag them onto the page, or keep the whole photo.
• Corners crossing: the outline and handles turn red and Continue is disabled until the shape is fixed.
• Back: asks "Discard this photo?" so a photo is never lost by accident. Pages already taken stay in the scan.

#### Same as OKEN

No title bar, the photo across the full width, 8 round handles on a green outline, the helper line with the crop-tool icon, and Auto Crop · Retake · Continue in one row.

SMscanner adds
• The reason the screen opened, at the top.
• The magnifier and snapping while you drag.
• Red outline and a disabled Continue when corners cross.
• A Discard check on Back.

Own look
Icons, colours and wording are SMscanner's own.
