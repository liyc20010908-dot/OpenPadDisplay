# Contributing

Start with the [build guide](docs/BUILD.md). Keep changes focused, include a test or a repeatable manual check, and document any new permission, listener or protocol field. Preserve independent 5.x and 6.x app identities.

For performance reports, state the host and tablet models, OS versions, chosen route, resolution, test duration and the source of each metric. Report display presentation separately from decoder throughput. Avoid using a static desktop as a motion benchmark.

Before a pull request, inspect the staged diff, remove personal data and run the host tests and QR integration test. Never attach live QR images, keys or unredacted logs. See [security reporting](SECURITY.md) for sensitive issues.
