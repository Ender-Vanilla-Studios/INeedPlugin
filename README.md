# INeedPlugin

Watches the plugins your server depends on. If a required plugin is missing or
crashes, the plugin posts a message to a Discord webhook and (in `strict` mode)
shuts the server down, so nobody can walk into an unprotected server.

One jar for both platforms: **Bukkit / Spigot / Paper** and **Velocity**.

## Requirements

- Java 8 or newer (the plugin is compiled for Java 8 bytecode)
- [MirikAPI](https://github.com/Mirik9724/MirikAPI) **must be installed** - the plugin
  uses it for the cross-platform YAML config, it is a hard dependency
- Minecraft 1.8.8 - 1.21.x on Bukkit, any version supported by Velocity 3.x / 4.x

## Install

1. Drop `INeedPlugin-<version>-all.jar` into the `plugins/` folder.
2. Start the server once - `config.yml` is created next to the plugin.
3. Fill in `required-plugins` and `discord.webhook-url`.
4. Restart the server.

## Config

Both platforms use the same `config.yml` (Bukkit: `plugins/INeedPlugin/config.yml`,
Velocity: `plugins/ineedplugin/config.yml`).

```yaml
required-plugins:
  - AuthMeReloaded
  - Vault

mode: strict              # strict = shutdown the server, soft = only notify
check-interval-seconds: 30
shutdown-delay-seconds: 5
shutdown-without-webhook: false
test-message-on-start: false

messages:
  title: 'INeedPlugin: required plugin is not available'
  body: |
    Platform: %platform%
    ...

discord:
  webhook-url: 'https://discord.com/api/webhooks/...'
```

### Config keys

| Key | Default | Description |
|---|---|---|
| `required-plugins` | `[]` | Plugin names that must be running. Use the names from `/plugins`. |
| `mode` | `strict` | `strict` - Discord message + shutdown. `soft` - Discord message only. |
| `check-interval-seconds` | `30` | How often the plugin list is checked. The first check always runs right after all plugins are enabled. |
| `shutdown-delay-seconds` | `5` | Maximum delay before the server is stopped (`strict` only). |
| `shutdown-without-webhook` | `false` | Stop the server even if no webhook is configured. Off by default: without a webhook nobody would know why the server went down. |
| `test-message-on-start` | `false` | Send a test message to Discord on startup to verify delivery. |
| `messages.title` | - | Title of the Discord embed. |
| `messages.body` | - | Body of the Discord embed. |
| `discord.webhook-url` | `''` | Discord webhook. Also accepted as `webhook-url`, `discord-webhook-url`, `webhook`, or the `INNEEDPLUGIN_WEBHOOK_URL` environment variable. |

### Placeholders

| Placeholder | Value |
|---|---|
| `%platform%` | `Bukkit` or `Velocity` |
| `%version%` | Server / proxy version |
| `%java%` | Java version |
| `%plugins%` | Number of installed plugins |
| `%enabled%` | Number of enabled plugins |
| `%required%` | Number of required plugins |
| `%problems%` | Broken plugins, one per line, with the reason |
| `%missing%` | Required plugins that are not installed |
| `%disabled%` | Required plugins that are installed but disabled |
| `%action%` | What the plugin is going to do (depends on `mode`) |
| `%time%` | Timestamp of the check |

## How a plugin is classified

| Situation | Result |
|---|---|
| Required plugin is not installed | Problem - Discord message, server is stopped in `strict` mode |
| Required plugin was running and then crashed or was disabled | Problem - Discord message, server is stopped in `strict` mode |
| Required plugin was already disabled when the server started | Skipped - it was a deliberate choice, only a warning in the console |
| Mass disable of many plugins (`/reload`, server stop) | Not treated as a crash |

## Security

- The webhook URL is a secret: it never appears in the console log or in messages.
- The Discord message contains only the platform, versions, plugin counters and the
  names of the broken plugins - no IP, no player names, no access data.

## Build

```bash
./gradlew build
```

The result is `build/libs/INeedPlugin-<version>-all.jar`.
```
