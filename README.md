# Homework Quest — Discord Reports

A Java console app for tracking homework. Reports are saved locally, and can also be posted to a Discord channel using a webhook.

## Run it

Use Java 17 or newer:

```sh
javac Main.java
java Main
```

Progress is saved in `homework_data.csv`; reports are appended to `homework_results.txt`. Both files stay on your computer and are ignored by Git.

## Send reports to Discord

1. Create a webhook for the Discord channel where you want reports to appear.
2. Set the webhook URL in the `DISCORD_WEBHOOK_URL` environment variable before starting the app.

macOS/Linux:

```sh
export DISCORD_WEBHOOK_URL="https://discord.com/api/webhooks/..."
java Main
```

Windows PowerShell:

```powershell
$env:DISCORD_WEBHOOK_URL = "https://discord.com/api/webhooks/..."
java Main
```

When configured, the app sends each saved report to that channel (initial setup, `save`, `quit`, and completed homework). Long reports are split into multiple Discord messages. Without the variable, reports are only saved locally.

Treat the webhook URL like a password: anyone who has it can post to that channel. Do not commit it to this repository or share it publicly. If a webhook URL is exposed, delete or regenerate it in Discord.
