# Padel Tournament Bot

<img src="docs/avatar/avatar.png" alt="Bot avatar" width="160" align="right">

A Telegram bot that runs padel tournaments right in a chat: Americano and Mexicano formats, "first to N points" and "N points in total" scoring, live standings and a results picture at the end. The bot speaks Russian, English and Spanish.

Java 25, Gradle Wrapper, a single SQLite file as the database.

## Features

- **Americano**: the whole schedule is built at the start, everyone partners with everyone and plays the same number of matches.
- **Mexicano**: rounds are built one by one from the current standings; resting players are rotated fairly and the ranking uses the average per match.
- 4–16 players, 1–4 courts, players are just names (no Telegram account needed).
- Score entry with buttons, standings at any time, lists of played and upcoming rounds, choosing which Americano round to play next, correcting scores of past rounds.
- Results picture (podium and table) when the tournament ends.
- Only the organizer (the one who sent `/start`) controls the tournament; it works in private chats and groups.

The rules and the user flow are described in [docs/DESIGN.md](docs/DESIGN.md).

## Create a bot in BotFather

1. Open [@BotFather](https://t.me/BotFather) in Telegram.
2. Send `/newbot`.
3. Choose a name and a unique username (it must end with `bot`).
4. BotFather replies with a token like `123456789:AAE...`. This is `PADEL_BOT_TOKEN`; keep it secret.

`/token` in BotFather issues a new token, `/setprivacy` controls group privacy (see "Groups").

## Configuration

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `PADEL_BOT_TOKEN` | yes | — | token from BotFather; without it the bot exits with code 1 |
| `PADEL_BOT_DB_PATH` | no | `data/padel.db` | path to the SQLite file; the folder is created automatically |

The token never goes to logs or error messages.

## Run

```bash
export PADEL_BOT_TOKEN="123456789:AAE..."
./gradlew run
```

Or as an executable jar:

```bash
./gradlew executableJar
PADEL_BOT_TOKEN="123456789:AAE..." java -jar build/padel-bot.jar
```

`build/padel-bot.jar` is a single file with all dependencies; it only needs Java 25 to run, so you can copy it to any machine. `./gradlew build` builds it too.

If the configuration is wrong (for example, the token is empty), the bot prints the reason to stderr and exits with code 1.

## Tests

```bash
./gradlew test     # tests only
./gradlew build    # tests, coverage thresholds (JaCoCo) and the jar
```

Tests don't use the network; SQLite runs on a temporary file.

## Run as a systemd service

The service runs as a regular user. The token lives in a separate file readable only by root, not in the unit file.

1. Build the jar and copy it:

   ```bash
   ./gradlew executableJar
   sudo mkdir -p /opt/padel-bot /etc/padel-bot
   sudo cp build/padel-bot.jar /opt/padel-bot/padel-bot.jar
   sudo install -d -o $USER /var/lib/padel-bot
   ```

2. Create `/etc/padel-bot/bot.env`:

   ```bash
   PADEL_BOT_TOKEN=123456789:AAE...
   PADEL_BOT_DB_PATH=/var/lib/padel-bot/padel.db
   ```

   and close it for everyone but root:

   ```bash
   sudo chown root:root /etc/padel-bot/bot.env
   sudo chmod 600 /etc/padel-bot/bot.env
   ```

3. Find the Java home for the unit file (`/bin/java` is appended to it):

   ```bash
   dirname $(dirname $(readlink -f $(which java)))
   ```

4. Create `/etc/systemd/system/padel-bot.service`:

   ```ini
   [Unit]
   Description=Padel tournament bot (Telegram)
   After=network-online.target
   Wants=network-online.target

   [Service]
   Type=simple
   User=<your user>
   EnvironmentFile=/etc/padel-bot/bot.env
   ExecStart=<java home from step 3>/bin/java -jar /opt/padel-bot/padel-bot.jar
   SuccessExitStatus=143
   Restart=on-failure
   RestartSec=5

   [Install]
   WantedBy=multi-user.target
   ```

5. Start it:

   ```bash
   sudo systemctl daemon-reload
   sudo systemctl enable --now padel-bot
   ```

Useful commands:

```bash
systemctl status padel-bot        # is it running
journalctl -u padel-bot -f        # logs
sudo systemctl restart padel-bot  # restart
```

Don't run a second copy of the bot with the same token while the service is running: two instances interfere with each other.

### Update

Stop the service first: replacing the jar under a running bot can break it. Tournaments in progress are stored in the database and survive the restart.

```bash
./gradlew build
sudo systemctl stop padel-bot
sudo cp build/padel-bot.jar /opt/padel-bot/padel-bot.jar
sudo systemctl start padel-bot
```

## Groups

In groups BotFather's privacy mode is on by default: the bot sees only commands and replies to its own messages. So either

- send player names **as a reply to the bot's message**, or
- turn privacy mode off: `/setprivacy` → choose the bot → `Disable`. Only the organizer can still control the tournament.

Private chats are not affected.

## Contributing

Issues, forks and pull requests are welcome. Please read [AGENTS.md](AGENTS.md) for the project rules; they apply to human contributors and coding agents alike.

## License

[MIT](LICENSE). The bundled Liberation Sans fonts are under the SIL Open Font License, see `src/main/resources/fonts/LICENSE.txt`.
