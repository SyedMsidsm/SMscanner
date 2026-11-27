# 01 Scan flow

Design for SMscanner, used in blocks 2–6 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

The whole scan flow from tapping Scan to a finished, searchable document, compared screen by screen with OKEN: the decisions, the flow diagrams, each screen (OKEN vs SMscanner), the five camera modes, what happens in the background after Done, and what happens when things go wrong.

- [`index.html`](index.html): the design page (open it in a browser, or read it as text).
- [`scan-flow.png`](scan-flow.png): a picture of the whole page.
- Original (private to the owner): https://claude.ai/artifact/5rz1VgssovM375c9dRd56J

The question at the end of the page (where OKEN's Continue goes after cropping) is still open: SPEC section 15, Q1, settled in Block 4.

<img src="scan-flow.png" alt="The scan flow design page" width="420">
