# Padel bot: design

A Telegram bot that runs padel tournaments in Americano and Mexicano formats.

## Terms and limits
- 4–16 players; names are unique ignoring case, 1–30 characters long.
- 1–4 courts. Courts actually used: `C = min(chosen, players / 4)`.
- One active tournament per chat. Only its organizer (whoever started it with /start) controls it.
- Players are just names; they don't need a Telegram account.

## Score
There are no draws. N is entered in the range 5–63.
- `RACE_TO` — "first to N points": the winner has exactly N, the loser 0..N-1.
- `TOTAL` — "N points in total": N is odd, the two pairs' points add up to N.

A player gets as many points as their pair scored.

## Resting
Resting gives no points in either format.
- Mexicano: places are ranked by the average per match, so resting is neither a gift nor a penalty.
- Americano: places are ranked by the total. A full schedule gives everyone the same number of matches.

## Standings
During the tournament only completed rounds (all scores entered) count.
- Americano: points, then wins, then point difference (all descending), then the order in which players were entered.
- Mexicano: the same, but each value is divided by the number of matches the player played. Fractions are compared exactly (cross-multiplication in `long`), without `double` and without rounding. Players without matches go last, in entry order.

The average is shown with one decimal place, rounding half up: `14.0` (`14,0` in Russian and Spanish). Without matches: `—`.

### Standings view
One line per player, name and points in bold, the point difference in parentheses (points won minus points lost in played matches):
```
📊 Standings

🥇 Alexander · 63 (+12)
🥈 Konstantin Petrov · 58 (+4)
🥉 Ivan · 41 (−5)
4. Misha · 38 (−11)

In parentheses: point difference
```
In Mexicano the average (in bold) replaces the total; the parentheses hold points, number of matches and point difference:
```
📊 Standings

🥇 Ivan · 14.0 (56 in 4, +12)
🥈 Sasha · 13.0 (65 in 5, +4)
🥉 Petr · 9.5 (38 in 4, −8)
4. Misha · — (not played yet)

In parentheses: points, matches and point difference
```
Formatting is passed as `Screen.styles` (Telegram entities), without HTML or Markdown.

### Results picture
When the tournament ends, the bot sends a PNG as a new message: header, podium, table. `padel.card.ResultsCard` draws it with Java2D; fonts are in the resources. If the picture cannot be drawn or sent, text results are shown instead. Without completed rounds there is no picture. In Mexicano the average per match replaces the total.

## Americano
The whole schedule is built at the start. n players, C courts.
- The number of rounds R is the smallest such that `4*C*R >= n*(n-1)` and `4*C*R` is divisible by n.
- Everyone partners with everyone at least once, and everyone plays the same number of matches.
- If `n == 4*C` or `n == 4*C + 1`, every pair meets exactly once.

### Algorithm (verified for n = 4..16, C = 1..4)
1. The round-robin (circle) method gives "classes": sets of disjoint pairs (partners). For even n there are n-1 classes of n/2 pairs, for odd n there are n classes of (n-1)/2 pairs.
2. Matches per player: `d = 4*C*R/n`.
   - Even n: take d classes, repeating the round-robin ones from the start.
   - Odd n: take all n classes plus `d-(n-1)` extra matches per player. For j = 0..(d-(n-1))/2-1 add pairs `(i, (i+k-1) mod n)` for every i, where `k = j mod ((n-1)/2) + 2`. Put each pair into the smallest of the R classes that has neither of its players.
3. Pad with empty classes up to R.
4. Balance: while class sizes differ by more than 1, take the largest class A and the smallest class B, find a connected component of A ∪ B (pairs are connected if they share a player) with one more pair from A than from B, and swap the membership of its pairs. In the end every class has exactly 2*C pairs.
5. A class is a round. Combine the round's pairs into matches so that opponents repeat as rarely as possible.
6. Order the rounds greedily: the next one is the one that keeps the spread of matches played smallest.
7. Shuffle the players with the given `Random` before building.

## Mexicano
- Rounds are created one at a time; the tournament runs until "Finish".
- `n - 4*C` players rest: first those who rested less, then those who rested longest ago (never rested counts as longest ago), then at random.
- Round 1: the playing players are shuffled. After that they go in standings order, but players who haven't played yet are placed in the middle: after the first `k / 2` of the `k` players who have played, among themselves in entry order.
- Groups of four: places 1–4 on court 1, 5–8 on court 2 and so on. Within a group, 1+4 play against 2+3.

## User flow
0. First `/start` in a chat → language choice (see "Languages").
1. `/start` → `[Americano] [Mexicano]`, second row `[🌐 Language]`.
2. Scoring → `[First to N points] [N points in total]`.
3. N: "first to" — `[16] [21] [24] [Other]`; "in total" — `[15] [21] [25] [31] [Other]`. "Other" means typing the number.
4. Courts → `[1] [2] [3] [4]`.
5. Players as text: one name or a list, one per line. While there are no players, the screen shows an input example. The screen shows the list and `[❌ Remove player]`. `[▶️ Start]` appears from 4 players.
6. Round: number ("of R" in Americano), courts with pairs and scores, resting players. Buttons: `[✏️ Court K]`, `[📊 Standings]`, `[🏁 Finish tournament]`, `[📜 Played]`, `[📅 Upcoming]` (see "Round lists").
7. Score:
   - `TOTAL`: choose the first pair's points 0..N, the second pair's are computed;
   - `RACE_TO`: choose the first pair's points 0..N. Less than N — the second pair won with N, the score is saved at once. Exactly N — the first pair won, choose the second pair's points 0..N-1.
   The current round's score is corrected with the court button. Scores of completed rounds are corrected from "Played" (see "Correcting scores") while the tournament is running.
8. All scores entered → `[➡️ Next round]` appears. After the last Americano round `[🏆 Results]` replaces it, and `[🏁 Finish tournament]` is hidden because it would do the same.
9. Finishing early asks for confirmation. If the last round is not fully entered:
   - Mexicano: its scored matches count, unscored ones are dropped (ranking is by average, so this is fair);
   - Americano: the round is dropped entirely (ranking is by total), and the confirmation lists the entered scores that will be lost.
   Then the final standings and `[🎾 New tournament]`.

### Round lists
General: the title and "Round N" lines are bold, rounds are separated by an empty line. "Court K: " is written only if the tournament uses more than one court (`min(chosen, players / 4) > 1`). A round is never split between pages. A page has at most 3500 characters, 90 styles and 8 rounds; pages are filled in order with as much as fits. With more than one page the title shows "(2 of 3)" and the list has `[⬅️ Earlier] [Later ➡️]` (no extra button at the edges). The last row is `[↩️ Back to round]`.

**Played** (both formats). The button is shown once at least one round is complete. The list has only completed rounds, scores in bold. It opens on the last page.
```
📜 Played rounds

Round 1
Court 1: Ivan + Petr — Sasha + Misha, 11:10
Court 2: Anna + Oleg — Vera + Yura, 8:13
```
When the tournament ends (in any way), the same list is sent as plain messages without buttons, one per page, before the results picture, so the picture and `[🎾 New tournament]` stay at the bottom. No completed rounds — no message. A sending error doesn't prevent showing the results.

**Upcoming** (Americano only). The button is shown while the schedule has rounds not yet started. It opens on the first page.
```
📅 Upcoming rounds

Round 4
Court 1: Ivan + Petr — Sasha + Misha
Resting: Anna, Oleg
```
**Choosing a round.** If the tournament has resting players, the list has buttons `[▶️ 4] [▶️ 5]` for the rounds on the page and the hint "To play a round next, press its number."
- The current round is fully entered: the chosen round starts at once, as with "Next round".
- The current round has no scores: the chosen round takes its place and the current one becomes next. This allows changing the first round and undoing a wrong choice. Hint: "To play a round instead of the current one, press its number."
- Some scores are entered: no buttons, hint "You can pick a round once all scores of the current one are entered."

The chosen round moves to its new place, the others keep their order, schedule numbers stay consecutive from 1. The rounds' line-ups don't change, so a full tournament still gives everyone the same number of matches. The button carries the current round number, the chosen round number and a checksum of the chosen line-up, so a double press can't choose a different round.

**Correcting scores** (both formats, only while the tournament is running). The "Played" page screen has an empty line and the hint "To correct a score, press the round number." under the text, and buttons `[✏️ 1] [✏️ 2]` for the page's rounds, 4 per row, under the page buttons. The messages sent at the end of the tournament have neither.
- A round number is pressed. If the tournament uses one court, the score entry for that court opens at once. Otherwise a round screen: bold "Round N", matches with "Court K: " and scores, an empty line, "Choose a court.", buttons `[✏️ Court 1] [✏️ Court 2]` in a row and `[↩️ Back to list]`.
- In Mexicano the round screen (and the score entry screen with one court) says "Pairs for later rounds are already set and won't change." unless it is the last started round.
- Score entry is the same as in step 7, but `[↩️ Back]` leads to the round screen (to the list with one court).
- The score is saved → the "Played" page containing the round is shown with the popup "Score corrected". Standings and everything after use the new score. Line-ups of rounds already created don't change.
- Correction buttons are stale if the tournament is finished or the round is not complete (not in the played list). Pressing the same score button twice saves the same score.

`/start` during an active tournament asks the organizer for confirmation. Presses by anyone else get "The tournament is run by its organizer".
Stale buttons (another round or stage) change nothing.

## Languages
Russian, English, Spanish. The language is stored per chat (`ChatSession.language`), not per user: a group message is shared.

- In a chat without a session `/start` shows "Выберите язык / Choose language / Elige idioma" with `[🇷🇺 Русский] [🇬🇧 English] [🇪🇸 Español]`, stage `CHOOSE_LANGUAGE`. After the choice — the format screen.
- After that `/start`, "New tournament" and a confirmed restart keep the language and show the format screen right away. `[🌐 Language]` on the format screen opens the choice again.
- Sessions saved before languages existed (no `language` field) are Russian; they aren't asked.
- The language can't change during a tournament.
- Logs and messages from `Main` and `Config` are in English.

### Texts
- Package `padel.i18n`: enum `Language` (`RU`, `EN`, `ES`) and `Texts`. Texts are in `src/main/resources/i18n/messages_<code>.properties`, UTF-8.
- `Texts.of(Language)`; `get(key, args...)` substitutes `{0}`, `{1}` by plain replacement. Don't use `MessageFormat`: it breaks apostrophes and formats numbers. A substituted value is not parsed again, so a player named `{1}` stays as is. A missing key or argument is an exception.
- `plural(key, n)`: Russian uses `.one`, `.few`, `.many`; English and Spanish use `.one` for 1, `.many` otherwise.
- A sentence is one whole key, not glued pieces: word order differs between languages.
- Button names inside sentences ("▶️ Start") are taken from the button's key.
- Decimal separator of the average: comma in Russian and Spanish, point in English.

### Glossary
| Русский | English | Español |
|---|---|---|
| Американо / Мексикано | Americano / Mexicano | Americano / Mexicano |
| корт | court | pista |
| раунд | round | ronda |
| пара | pair | pareja |
| счёт | score | marcador |
| очки | points | puntos |
| матч | match | partido |
| отдыхают | Resting | Descansan |
| таблица | Standings | Clasificación |
| итоги | Results | Resultados |
| турнир | tournament | torneo |
| создатель | organizer | organizador |
| до N очков | First to N points | A N puntos |
| в сумме N очков | N points in total | N puntos en total |
| мячи (разница) | Diff | Dif. |
| победы | Wins | Victorias |
| за матч | Per match | Por partido |

English: short phrases in the imperative. Spanish: Spain variant, informal "tú", proper `¿` and `¡`.

## Architecture
Java 25, Gradle Wrapper 9.9.4, base package `padel`.

| Package | Contents | Depends on |
|---|---|---|
| `padel.domain` | immutable records, standings | JDK only |
| `padel.i18n` | languages and texts | JDK only |
| `padel.engine` | schedulers, `TournamentService` | domain, i18n |
| `padel.storage` | `SessionRepository`, SQLite | domain, session |
| `padel.card` | results picture | domain, i18n |
| `padel.session` | `ChatSession`, dialog stages | domain, i18n |
| `padel.bot` | screens, handlers, `BotGateway` interface | everything except Telegram |
| `padel.telegram` | the only place with Telegram classes | bot |

- The database is a SQLite file; no server or Docker needed.
- Randomness is passed in as `java.util.Random` so tests are deterministic.
- Tests: JUnit 5 (Jupiter) and AssertJ, no network. SQLite in tests is a file in `@TempDir`.
- Settings: `PADEL_BOT_TOKEN` (required), `PADEL_BOT_DB_PATH` (default `data/padel.db`). Never log the token.
