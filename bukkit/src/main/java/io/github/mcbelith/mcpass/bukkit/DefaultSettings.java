package io.github.mcbelith.mcpass.bukkit;

/** Every setting of this plugin with its default. The database of MCLibs holds what differs. */
public final class DefaultSettings {

    /** YAML with a comment above each setting, which the AI reads. */
    public static final String YAML = """
        # --- Pass rules ---
        pass:
          # Points an ended pass must reach to be labelled "Succeeded" (otherwise it is
          # labelled "Expired" in the Ended Passes menu).
          success_points: 100

        # What players are told in the chat. A change counts without a restart.
        alerts:
          # true or false: they were given a pass or keys of a pass.
          pass_received: true
          # true or false: they were given points.
          points_received: true

        # --- Rewards ---
        rewards:
          # What a reward costs when neither the reward nor its pass has a cost of its own. Several parts are divided by
          # spaces: points:1000, currency:star:5, item:iron_ingot:22, and things to do such as kill:zombie:10,
          # mine:iron_ore:50, place:stone:20, collect:emerald:300, craft:bread:16, fish:any:5, eat:apple:3,
          # walk_chunks:250 and play_minutes:60. free is nothing. Used from the next start.
          default_cost: "points:1000"

        # --- GUI ---
        GUI:
          # Minutes an editor item page is kept in memory after the last operator
          # viewing it changes page or closes the menu. Only the page an operator has
          # open is loaded into memory; once no one is viewing a page its countdown
          # starts, and reopening the page resets the countdown.
          in_memory_count_down: 5

        # --- Data storage ---
        # Pass data storage backend.
        # type: sqlite (default, zero configuration local file), mysql, postgresql,
        # mongodb, or central (the MCEngine central server configured below).
        # Every pass row is keyed by an account (account_type + account_uuid): the
        # player account (player + the player UUID).
        database:
          type: sqlite
          sqlite:
            # File name inside the plugin data folder
            file: "mcpass.db"
          mysql:
            host: "localhost"
            port: 3306
            database: "mcpass"
            username: "root"
            password: "password"
            # The connection is encrypted when the server can. true also refuses a server
            # without a valid certificate for the host.
            ssl: false
          postgresql:
            host: "localhost"
            port: 5432
            database: "mcpass"
            username: "postgres"
            password: "password"
            # The connection is encrypted when the server can. true also refuses a server
            # without a valid certificate for the host.
            ssl: false
          mongodb:
            uri: "mongodb://localhost:27017"
            database: "mcpass"

        # Central server owning all pass data, used when database.type is "central".
        # Every game server on the network points at the same MCEngine/server-axum
        # deployment, version 1.17.0 or newer.
        central_server:
          # Base URL of the central server (no trailing slash). https, or http only to this machine.
          url: "https://server.com"
          # A key of the central server. Recommended: an issued key (mcc_...), one per game server, with
          # only the scope mcpass. It signs every request. The master key (MCCENTRAL_SERVER_API_KEY)
          # also works, but opens the data of every plugin.
          token: ""
          # HTTP request timeout in seconds
          timeout_seconds: 10
        """;

    private DefaultSettings() {
    }
}
