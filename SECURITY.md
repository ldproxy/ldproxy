# Security Policy

## Reporting a vulnerability

Please report suspected vulnerabilities **privately**, not as a public issue or discussion, so that operators can update before the issue becomes known.

Use **Security** → **Report a vulnerability** in this repository, or go directly to <https://github.com/ldproxy/ldproxy/security/advisories/new>. Only you and the maintainers can see the report; a GitHub account is required.

Helpful details:

* affected version (release, Docker image tag or commit) and how ldproxy is deployed (Docker, distribution archive);
* a description of the vulnerability and its impact;
* steps, a request or a configuration that reproduces it;
* a suggested fix, if you have one.

We will acknowledge the report, assess it and agree on the next steps with you: the fix, the release and the date of disclosure. Please do not publish details before then.

## Scope

* **This repository:** the ldproxy modules, the distribution and the Docker image `iide/ldproxy`. Security fixes are made for the current release line.
* **xtraplatform:** [ldproxy/xtraplatform](https://github.com/ldproxy/xtraplatform) and [ldproxy/xtraplatform-spatial](https://github.com/ldproxy/xtraplatform-spatial) are reported the same way in their own repositories; if you are unsure where an issue belongs, report it here.
* **Third-party components** such as Java, PostgreSQL/PostGIS or libraries from Maven Central and npm: please report to the respective project. If such an issue affects ldproxy in a way that needs a change here, report that here too.

## Notes for operators

* Keep ldproxy up to date; fixes are announced in the [changelog](CHANGELOG.md) and as GitHub security advisories.
