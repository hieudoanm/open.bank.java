# packages/apps — @open.bank.java/workspace applications

Client applications for the full-stack banking demo — Java/Spring Boot
microservices, PostgreSQL, Kafka transfer processing.

## Platforms

| Path                          | App                                                                             | Status |
| ----------------------------- | ------------------------------------------------------------------------------- | ------ |
| [`cross/tauri`](cross/tauri/) | React/Vite banking frontend and its Tauri desktop shell; nginx-served in Docker | active |

Future platforms slot in as sibling directories — `apps/mobile/…`,
`apps/desktop/<toolkit>/` — without touching shared client behaviour.

## Conventions

- Shared logic lives outside the apps layer where practical — clients are thin
  shells that wire UI events to the gateway API, never reimplement domain
  behaviour.
- Desktop packaging artifacts (`.app` bundles, DMGs, installers) are built
  per-app and published through the repo's release automation.
- Branding comes from the canonical sources in
  [`assets/branding/`](../../assets/branding/) — never hand-edit generated icons
  or hand-draw replacements.
- No telemetry or analytics in any client.

## See also

- [`docs/04-architecture.md`](../../docs/04-architecture.md) — how apps,
  services and the landing site fit together
- [`packages/landing/`](../landing/) — the product landing site
