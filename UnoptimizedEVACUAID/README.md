# EVACUAID research prototype

The eager/unoptimized baseline candidate retains labeled local SOS, alert and
contact simulations, plus online map routing with unavailable-state handling.
It is not an operational emergency service or a validated disaster-response system.

- [Complete file-by-file code change ledger](docs/BASELINE_CHANGELOG.md)
- [Historical handoff and validation](docs/HANDOFF.md)
- [Build and benchmark execution guide](docs/BENCHMARK_GUIDE.md)
- [Research corrections and pending decisions](docs/RESEARCH_ALIGNMENT.md)
- [Initial investigation and plan](docs/IMPLEMENTATION_PLAN.md)
- [Machine-readable local validation](docs/evidence/local-validation.json)

Five devices/five trials remain provisional. This reconstructed eager candidate
is not a verified historical baseline. An equivalent optimized condition and
the primary map endpoint remain unresolved. Essential network/cache disk I/O
remains safely off the UI thread. Do not begin formal data collection or claim
improvements without matching build, device and endpoint verification.
