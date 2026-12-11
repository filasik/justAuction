<div align="center">

<img src="https://raw.githubusercontent.com/filasik/justAuction/main/assets/banner.png" alt="JustAuction" width="720">

# JustAuction Wiki

**A safe, fast auction house for Paper.**

</div>

JustAuction gives your server a GUI marketplace with **fixed-price listings** and **timed auctions with bidding**. Every sale goes through one guarded state machine, so an item can never be duplicated and money can never vanish, even if the server crashes in the middle of a purchase.

| | |
| :--- | :--- |
| **Platform** | Paper `26.4` (Paper only) |
| **Java** | 25 |
| **Economy** | Vault or VaultUnlocked, plus an economy plugin that registers with it |
| **Storage** | SQLite (default) or MariaDB / MySQL |
| **Languages** | English, Czech (every message is editable) |
| **License** | MIT |
| **Source / issues** | [github.com/filasik/justAuction](https://github.com/filasik/justAuction) |

## Where to start

| I want to... | Read |
| :--- | :--- |
| Install JustAuction on my server | [Installation](Installation) |
| Understand what every option does | [Configuration](Configuration) |
| See every command and permission | [Commands and Permissions](Commands-and-Permissions) |
| Tell my players how to buy and sell | [Player Guide](Player-Guide) |
| Learn how bidding, buyouts and anti-sniping work | [Auctions](Auctions) |
| Announce sales in chat | [Public Announcements](Public-Announcements) |
| Use MySQL / MariaDB or share data between servers | [Storage and Database](Storage-and-Database) |
| Translate or restyle the messages | [Messages and Localization](Messages-and-Localization) |
| Know what happens when something goes wrong | [Safety and Recovery](Safety-and-Recovery) |
| Hook into JustAuction from my own plugin | [Developer API](Developer-API) |
| Fix a problem | [Troubleshooting](Troubleshooting) and [FAQ](FAQ) |
| Build it myself | [Building and Contributing](Building-and-Contributing) |

## Highlights

- **Auctions.** Timed auctions with bids, an optional buyout price and anti-sniping, next to fixed-price listings.
- **Container preview & deep search.** Right-click Shulker Boxes and Bundles to inspect contents safely (including nested containers); search matches items inside containers too.
- **Paginated history & offline summary.** Browse completed sales and purchases with real item snapshots in `/ja history`, and get an aggregated join summary of offline sales, won auctions and outbids.
- **Optional Paper Dialog UI.** Classic chest menus by default, or enable `gui.dialogs: true` for Paper's native Dialog screens (in-GUI search, custom bids and selling with an amount slider).
- **Dupe-proof by design.** Reserving a listing is a single guarded database update; two buyers can never both win.
- **Never blocks the server.** All database work runs off the main thread.
- **Crash-safe.** Every money step is journaled. Interrupted purchases are finished or reverted on the next start, and failed payments are refunded.
- **Nothing gets lost.** Bought, expired and cancelled items go through claim storage, so a full inventory never eats an item.
- **Works with your economy.** Anything that registers with Vault or VaultUnlocked (EssentialsX, CMI via its Vault bridge, ...).
- **Low maintenance.** Drop-in jar, SQLite by default, config auto-updates, update notices from GitHub.
- **Fully yours.** Every message is MiniMessage and editable.
- **For developers.** Cancellable API events and PlaceholderAPI placeholders.

## Screenshots

| Auction House GUI | Shulker & Nested Bundle Preview |
| :---: | :---: |
| ![Auction House GUI](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/browse-gui.png) | ![Shulker Box and Nested Bundle Preview](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/shulker-preview.png) |

| Paper Sell Dialog (`gui.dialogs: true`) | Listing Confirmation & Broadcast |
| :---: | :---: |
| ![Paper Sell Dialog with Amount Slider](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/sell-dialog-slider.png) | ![Listing Confirmation and Broadcast](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/chat-broadcast.png) |

## Quick start

1. Install **Vault** (or **VaultUnlocked**) and an economy plugin.
2. Put `JustAuction-<version>.jar` in `plugins/` and start the server.
3. Hold an item and run `/ja sell 500`. Everyone else opens the market with `/ja`.

> The first start downloads the database drivers from Maven Central, so the server needs internet access once.
