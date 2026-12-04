# Central artwork pilot

Engine 0.3.1 owns remote artwork resolution in the pilot. UI only renders local files, with IO-dispatched resolution and cover-keyed state. Existing remote filenames and imported local covers are retained. Backups embed available cached files. Connectivity check is only on misses; no automatic reconnect worker. Legacy build uses existing downloader. Old Coil-only cache is not migrated. No measured scrolling improvement yet. This includes the unmerged PR 48 intent, so do not merge PR 48 independently without reconciling changes.
