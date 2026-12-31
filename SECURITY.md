# Security policy

## Reporting a vulnerability

Report vulnerabilities privately through **GitHub Private Security Advisories**:
https://github.com/flint-proxy/libconcord-android/security/advisories/new

If you cannot access GitHub, contact **awdonkin@gmail.com** with subject prefix
`[libconcord-android security]` to arrange an alternative channel.

## Response SLA

- Acknowledgement of receipt: **within 72 hours**.
- Triage and severity classification: within 7 days.
- Fix or detailed mitigation plan: within 30 days for high/critical, 90 days for medium/low.

## Scope

This repository ships a JNI bridge to the
[Concord](https://github.com/flint-proxy/concord) core. The bridge (`src/main/`)
and the build and release pipeline are in scope. Report issues inside the core
to [flint-proxy/concord](https://github.com/flint-proxy/concord/security), or to
[concord-net/concord](https://github.com/concord-net/concord) if the original
has them too.

## Supported versions

Only the latest release is supported.

## Release signing

Each release `.aar` has a build attestation of this repository's `release.yml`
and two detached signatures: a hybrid Ed25519 + ML-DSA-65 (FIPS 204) one
(`.aar.sig`, `oviron-signing-hybrid.pub`) and an OpenPGP RSA-4096 one
(`.aar.asc`, `oviron-signing.pub.asc`, fingerprint
`1139 C91B 6525 883E 6783 DCF0 4A94 DA48 8A4C 5033`). The README shows
[how to verify them](README.md#whats-in-each-release).
