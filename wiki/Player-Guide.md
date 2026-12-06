# Player Guide

This page is written for players. Feel free to link it from your server's rules or help pages.

## Selling an item

1. Hold the item (or stack) in your main hand.
2. Run `/ja sell <price>`, for example `/ja sell 500` or `/ja sell 2.5k`.
3. If the server enables Paper Dialogs (`gui.dialogs: true`), you can also run bare `/ja sell` (or `/ja auction`) or click the **Sell held item** emerald in `/ja` to open a native form with an amount slider for selling part of a stack.

![Paper Sell Dialog with Amount Slider](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/sell-dialog-slider.png)

The confirmation tells you the listing id, how long it runs and how much you will receive after the sales fee. If the server charges a listing fee, it is taken when you list and returned if listing fails.

A listing can be refused when the price is outside the server's limits, you are in Creative mode (blocked by default), the item is on the blacklist (also items hidden inside a shulker box or bundle), you have reached your listing limit, or you cannot afford the listing fee. In each case the item stays in your hand.

When somebody buys your item, the money (minus the sales fee) goes straight to your balance. If you were offline, a compact join summary tells you how much you earned when you next log in.

## Buying

Open the market with `/ja` (or `/ah`, `/auction`). It shows 45 listings per page (the title shows the current page). The bottom row has:

![Auction House GUI](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/browse-gui.png)

| Button | What it does |
| :--- | :--- |
| Arrows | Previous / next page |
| Hopper | Change sorting: newest, ending soon, cheapest, most expensive (auctions sort by their current bid) |
| Comparator | Filter by listing type: All, Fixed price, or Auctions (shown when auctions are enabled) |
| Chest | Your own listings |
| Paper / Emerald | Current page & total listings (`gui.dialogs: false`), or **Sell held item** (`gui.dialogs: true`: left-click fixed price, right-click auction) |
| Ender chest | Your claims (the button shows how many items are waiting) |
| Book | Your transaction history (`/ja history`) |
| Compass / barrier | Search (`gui.dialogs: true`: click to open the search dialog, right-click to clear; `false`: click the barrier to clear an active search) |

Click a fixed-price item to open the confirmation screen, then confirm to buy. The money is taken, the seller is paid, and the item is delivered to your inventory. If your inventory is full, it waits in your claims.

### Inspecting Shulker Boxes and Bundles

Right-click any Shulker Box or Bundle in `/ja` or `/ja mylistings` (or click the item in the Confirm, Bid or History menus) to inspect its contents read-only before buying. You can also click nested containers (such as a Bundle inside a Shulker Box) to inspect deeper.

![Shulker Box and Nested Bundle Preview](https://raw.githubusercontent.com/filasik/justAuction/main/assets/screenshots/shulker-preview.png)

To search, run `/ja search <text>` (or click the compass when dialogs are enabled). It matches item names, material names, enchantments **and container contents**, for example `/ja search sharpness` or `/ja search diamond`.

## Auctions

Items marked as auctions are bid on instead of bought. See [Auctions](Auctions) for the full rules. In short: click the item to bid the minimum, enter a custom bid (via the Custom Bid dialog when `gui.dialogs: true` or `/ja bid <id> <amount>`), or buy it out. Your bid is taken when you place it, and you get it back automatically if somebody outbids you.

## Your listings

`/ja mylistings` (or the chest button) shows everything you have on sale. Left-click a listing to cancel it; the item goes to your claims. Right-click a Shulker Box or Bundle to inspect it without cancelling. An auction that already has bids cannot be cancelled.

Listings that are not sold in time expire, and the item also goes to your claims. You get a chat message if you are online.

## Claims

Claims are where items wait for you: things you bought while your inventory was full, auctions you won while offline, and your own expired or cancelled listings. You are reminded when you join if anything is waiting (along with a compact summary of offline sales, won auctions and outbids).

- `/ja claim` puts everything that fits straight into your inventory.
- `/ja claims` (or the ender chest button) opens a menu where you can take items one by one or collect all.

> Unclaimed items are deleted after a number of days set by the server (7 by default). Collect them in time.

## History

`/ja history` (or the book button in `/ja`) opens a paginated GUI showing your completed sales and purchases with full item snapshots (including enchantments and container preview), filterable by **All / Sold / Bought**.
