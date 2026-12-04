# Compatibility gate

Authenticated CI now runs all JVM tests, including the portable archive compatibility suite. Tests cover legacy JSON v1/v2, ZIP schema 1, schema 2 deduplication and reconstruction, wrong app/schema, truncated ZIP, and missing/mismatched/unreferenced assets. Synthetic image bytes test archive transport only, not Android bitmap decoding. No physical device or live restore testing is claimed. Production builds retain their existing JSON path.
