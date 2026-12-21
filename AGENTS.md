# AGENTS.md

Rules for anyone changing this project: human contributors and coding agents alike.

## Before you start
- Read [docs/DESIGN.md](docs/DESIGN.md). It is the source of truth for tournament rules, the user flow and the architecture. The code has no comments, so the rules live there.
- If your change alters behaviour, update `docs/DESIGN.md` in the same pull request.

## Build and test
- Java 25, Gradle Wrapper only: use `./gradlew`, never a system Gradle.
- `./gradlew build` must pass before a pull request. It runs the tests, checks coverage (JaCoCo: at least 90% lines and 80% branches) and builds `build/padel-bot.jar`.
- Tests use JUnit 5 and AssertJ and never touch the network. SQLite in tests is a file in `@TempDir`.
- Randomness is passed in as `java.util.Random`; use a fixed seed in tests.

## Code
- Keep the package boundaries from the architecture table in `docs/DESIGN.md`. Telegram classes are allowed only in `padel.telegram` and `Main`.
- Domain objects are immutable records; services return new objects instead of changing old ones.
- No comments in code. Names should explain what the code does; the reasoning goes to `docs/DESIGN.md`.
- Don't weaken or delete existing tests to make a change pass. Add tests for new behaviour, including stale buttons and wrong input.
- Keep callback data within Telegram's 64-byte limit.

## Texts and languages
- Every user-visible text is a key in `src/main/resources/i18n/messages_{ru,en,es}.properties`. Add each new key to all three files.
- One sentence is one key; don't glue sentences from pieces.
- Logs, exception messages and other non-user texts are in English and don't use the properties files.
- Follow the glossary in `docs/DESIGN.md`. Spanish is the Spain variant with informal "tú".

## Secrets
- Never commit tokens, `.env` files or databases (`*.db`). The bot token comes only from `PADEL_BOT_TOKEN`.
- Never log the token or put it in error messages.

## Pull requests
- One topic per pull request, with a short description of what changed for the user.
- Commit messages and documentation are in English.
