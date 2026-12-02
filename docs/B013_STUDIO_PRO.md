# B013 — development preview, not stable

- Recent search field has a visible Recent control and empty state. Only searches made since history tracking began are available; no old gallery restored.
- Find all scenes searches sequentially, up to 12 scenes, up to two queries and two providers per scene per round. Retains up to eight metadata-ranked candidates per scene in the current Studio screen. Cancellation retains completed candidates; no automatic selection or download.
- Project-level source, orientation and quality are persisted with backward-compatible defaults. Selected thumbnails persisted for Wikimedia/Pixabay. Storyboard shows selected clip and license. Existing selections not overwritten by batch search.
- Action-missing and editorial metadata penalties; no video content recognition or external AI. Pexels remains unchanged. Candidates are temporary; saved selections persist.
- Library delete uses compact symbol with accessibility label; transfer status typography reduced. No signing or storage changes.
- B012 mobile report: 13 passed by user report, recent five reported missing, project operations not fully verified. Verify five new searches, dedup, clear, restart, old project decode, batch cancellation, selected persistence and provider failures. CI and device testing pending.
