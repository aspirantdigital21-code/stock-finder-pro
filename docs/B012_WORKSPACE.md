# B012 — workspace and media management
- Explore retains live in-memory session across navigation; fresh session is empty. Only last five distinct submitted keywords are persisted, exposed on field focus. No previous snapshot restore UI or new snapshot writes.
- Studio starts blank on a new ViewModel; old draft is migrated into manually opened projects. Up to 50 autosaved projects; rename via title, duplicate, new, open, delete with confirmation. Current script and selections survive tab changes. Candidate search is transient.
- Library: confirmed deletion of one private rendition, credits and record; exported copies and other renditions are untouched. Studio selections refer to source metadata and are not deleted.
- Transfers: status filters, hide/restore completed history (file and record retained), discard inactive incomplete jobs under worker lock. Existing 40-record cap remains; hidden entries still count. No new permissions or signing changes.
- Existing B011 matching and provider policies unchanged.
- Device tests: fresh launch, tab switching, old project migration, recent dedup, delete completed file, cancellation race, hide and restore transfer, export playback regression. CI is not device acceptance.
