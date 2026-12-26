# Environment Variables

[← Back to README](../README.md)

MCPass is configured at runtime through its settings, not through
environment variables. Environment variables come into play only when
**building/publishing** the library modules to GitHub Packages and when
**consuming** those packages from another project.

> [!NOTE]
> **Building MCPass reads the MCLibs and MCEconomy packages.** They come from the
> GitHub Packages registries of `MCEngine/mclibs` and `MCClauneck/mceconomy`.
> GitHub Packages asks for a login even for a public package, so export
> `GITHUB_ACTOR` and `GITHUB_TOKEN` (a token with `read:packages`) before
> `./gradlew build`; in GitHub Actions the workflow token is used. The build logic,
> `io.github.mcengine.build-logic`, comes from the Gradle Plugin Portal and needs
> no login.

> All example values below are placeholders. Replace them with your own
> credentials and never commit real tokens.

**Contents**

1. [Publishing to GitHub Packages](#1-publishing-to-github-packages)
2. [Consuming the published packages](#2-consuming-the-published-packages)
3. [Runtime configuration](#3-runtime-configuration)

---

## 1. Publishing to GitHub Packages

The `api`, `common`, `tools`, and `bukkit` modules publish to the GitHub Packages
Maven registry for `MCBelith/mcpass` as `io.github.mcbelith:mcpass-api`,
`mcpass-common`, `mcpass-tools`, and `mcpass-bukkit`. The publishing block, which the MCEngine
convention plugin supplies, reads two environment variables:

| Variable | Required | Description |
|---|---|---|
| `GITHUB_ACTOR` | yes | The GitHub username (or CI actor) performing the publish. |
| `GITHUB_TOKEN` | yes | A token with the `write:packages` scope. In GitHub Actions the automatically provided `GITHUB_TOKEN` is used. |

```bash
export GITHUB_ACTOR=your_github_username
export GITHUB_TOKEN=your_github_token

./gradlew publish
```

Releases are not published by hand. Merging a pull request from a
`release/{version}` branch into `master` runs the **Publish** workflow, which tests,
publishes these modules, and tags `v{version}`; the **Release** workflow then
attaches `MCPass-{version}.jar` with `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`
as the notes. Both call the shared workflows in
[MCEngine/actions](https://github.com/MCEngine/actions).

---

## 2. Consuming the published packages

This section applies to **another project consuming MCPass**, not to building
MCPass itself. GitHub Packages **always requires authentication**, even to read,
so provide a GitHub username and a Personal Access Token (classic) with the
`read:packages` scope:

| Variable | Required | Description |
|---|---|---|
| `GITHUB_ACTOR` | yes | The GitHub username reading the packages. |
| `GITHUB_TOKEN` | yes | A Personal Access Token with the `read:packages` scope. |

```bash
export GITHUB_ACTOR=your_github_username
export GITHUB_TOKEN=your_github_token
```

Gradle reads them for the MCPass registry:

```groovy
repositories {
    maven {
        url = "https://maven.pkg.github.com/MCBelith/mcpass"
        credentials {
            username = System.getenv("GITHUB_ACTOR")
            password = System.getenv("GITHUB_TOKEN")
        }
    }
}
```

Alternatively, store them outside the project in
`~/.gradle/gradle.properties` as `gpr.user` / `gpr.key`.

---

## 3. Runtime configuration

The plugin has no runtime environment variables.

MCPass has no `config.yml`. MCLibs keeps the settings of every plugin in one database, and all servers that
share this database have the same settings. Without any setup, MCPass runs on the defaults below.

There are two ways to change a setting:

* **Ask the AI:** `/mcpass chat` or `/mcpass ask <text>`, such as "a pass needs 200 points to succeed". This needs MCAgents and
  MCAgentsChat, and the node `mcpass.settings`, which operators have. The AI never gets a password, token or key:
  you type it in the chat when you are asked, and it goes straight into the database, encrypted.
* **By command:** `/mclibs settings set MCPass <setting> <value>`, in the game or in the console, for operators. `/mclibs settings get
  MCPass` shows every setting. A password, token or key is set with `/mclibs settings secret MCPass <setting>`: you type it
  after the command, when you are asked. This needs MCLibs 0.10.0 or newer, which ignores a `config.yml` in the folder of a plugin.

A change counts after a restart. [Settings of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/settings.md)
explains how servers share settings, the key file, and settings of one server only.

When MCLibs uses a shared database that MCPass supports, MCPass keeps its data there too. Set `database.type` only when MCPass should use
another one.

The settings:

- **Pass rules** — `pass.success_points` (default `100`): the points an ended
  pass must reach to be labelled *Succeeded* rather than *Expired*.
- **GUI** — `GUI.in_memory_count_down` (default `5`): minutes an editor item page
  is kept in memory after the last operator viewing it changes page or closes the
  menu. Only the open page is loaded; its countdown starts when no one is viewing
  it and resets whenever it is reopened.

  ```yaml
  GUI:
    in_memory_count_down: 5
  ```
- **Storage backend** — `database.type` and its per backend connection section
  (`sqlite`, `mysql`, `postgresql`, `mongodb`), or `central`.
- **Central server** — when `database.type: central`, the `central_server`
  section holds the deployment URL, a key, and the timeout. The URL is https, or http
  only to this machine; MCPass does not start with another one and says so in the log. The server is
  [`MCEngine/server-axum`](https://github.com/MCEngine/server-axum) 1.0.0 or
  newer; an older one does not know MCPass, so MCPass logs that `GET
  /api/mcpass/definitions` failed with status 404 and tries again every ten
  seconds. Use an issued key (`mcc_...`) as token, one per game server, with
  only the scope `mcpass`: it signs every request. The master key
  (`MCCENTRAL_SERVER_API_KEY`) also works, but opens the data of every plugin:

  ```yaml
  database:
    type: central
  central_server:
    url: "https://server.com"
    token: "mcc_..."
    timeout_seconds: 10
  ```

- **Custom textures** — pass head textures are no setting. They live in the database (`mcpass_id.head_texture`) as a Base64
  profile-property value and are set in-game with
  `/mcpass texture <passId> <base64>`. A pass without a texture renders as a plain
  Player Head. See [the editor guide](editor.md).

### Example MySQL configuration

```yaml
database:
  type: mysql
  mysql:
    host: "db.internal"
    port: 3306
    database: "mcpass"
    username: "your_mysql_user"
    password: "your_mysql_password"
    ssl: true
```

`ssl` exists for `mysql` and `postgresql`. With `false`, the default, the connection is
encrypted when the database server can. With `true`, MCPass also refuses a server without a
valid certificate for the host.
