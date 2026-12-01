# ADR-0014: Website tests with jsdom

Status: accepted · Date: week 14

## Context
The website grew (filters, pagination, pop-up forms, keyboard shortcuts, receipts). Java tests cover the REST API, but nothing checked that the pages actually call it correctly and show the results.

## Options
- (A) Manual testing before each demo.
- (B) A real-browser tool (Selenium, Playwright) in CI: realistic, but needs a browser download and a running backend.
- (C) jsdom: the real `index.html` and `app.js` run in a simulated browser in Node, against an in-memory stand-in API with the same JSON shapes.

## Decision
C. It runs in seconds, needs only `npm install`, and checks every user flow (about 75 checks). The stand-in API is kept small and mirrors `docs/API.md`; the real API is covered separately by `ApiServerTest`.

## Consequences
- CI runs `web-tests` after `mvn verify`.
- Layout (CSS) is not checked by jsdom; screenshots in `docs/screenshots` are reviewed by eye.
- When an endpoint changes shape, the stand-in in `web-tests/ui.test.js` must change too.
