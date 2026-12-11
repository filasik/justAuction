<div align="center">

<img src="assets/banner.png" alt="JustAuction: bezpečná aukční síň pro Paper">

# JustAuction

**Bezpečná a rychlá aukční síň pro Paper.**
Pevné ceny, aukce s příhozy, přehledné GUI a nákupy, které nemohou zduplikovat předmět ani ztratit peníze.

[English](README.md) · Čeština

</div>

---

<p align="center"><a href="https://skerik.me/plugins"><img src="assets/justfamily.png" width="128" alt="just plugins family"></a></p>

> Součást sbírky **[just plugins family](https://skerik.me/plugins)**: plugin pro Paper z rodiny JustLogin, JustAuction, JustPolls, JustLogs a AI Friend. Všechny pluginy najdete na [skerik.me/plugins](https://skerik.me/plugins). Pozvánka na [Discord](https://discord.gg/yh3H6g3kX7).

## Co umí

- Časované aukce s příhozy, volitelným okamžitým nákupem a ochranou proti last-second příhozům
- Náhled obsahu Shulker Boxů a Bundlů pravým klikem před nákupem (včetně zanořených kontejnerů) a hledání i uvnitř kontejnerů
- Stránkované GUI historie obchodů (`/ja history`) s reálnými itemy a souhrn offline prodejů/výher/přehození po přihlášení
- Filtr typu nabídky (Vše / Pevná cena / Aukce) a volitelné nativní Paper Dialogy (`gui.dialogs: false` ve výchozím stavu) pro hledání, vlastní příhoz a prodej s volbou počtu
- Pojistka proti prodeji v Creative režimu (`listing.allow-creative: false`, výjimka `justauction.bypass.creative`)
- Volitelná veřejná oznámení v chatu (nová nabídka, prodej, příhoz, výsledek aukce)
- Eventy pro vývojáře a PlaceholderAPI
- Stavový automat nákupu: dva kupci nikdy nevyhrají současně
- Všechna práce s databází běží asynchronně, server nikdy nečeká
- Po pádu serveru se rozpracované nákupy dokončí nebo vrátí
- Funguje s ekonomikou přes Vault (EssentialsX, CMI, ...)
- SQLite hned po instalaci, MariaDB/MySQL volitelně
- Všechny zprávy lze upravit (MiniMessage), v balíčku angličtina a čeština

## Ukázky

| Aukční síň (GUI) | Náhled Shulker Boxu a vnořeného Bundlu |
|---|---|
| ![Aukční síň GUI](assets/screenshots/browse-gui.png) | ![Náhled Shulker Boxu](assets/screenshots/shulker-preview.png) |

| Paper Sell Dialog s posuvníkem počtu (`gui.dialogs: true`) | Potvrzení a veřejné oznámení |
|---|---|
| ![Paper Sell Dialog](assets/screenshots/sell-dialog-slider.png) | ![Potvrzení a broadcast](assets/screenshots/chat-broadcast.png) |

## Rychlý start

1. Nainstaluj **Vault** (nebo VaultUnlocked) a ekonomický plugin.
2. Dej `JustAuction-1.2.0.jar` do `plugins/` a spusť server. První start potřebuje internet (stažení ovladačů databáze).
3. Drž předmět a zadej `/ja sell 500`. Ostatní otevřou trh příkazem `/ja`.
4. Jazyk zpráv se mění v `config.yml`: `locale: cs`.

**Požadavky:** Paper 26.4, Java 25, Vault ekonomika. U CMI musí být nainstalovaný jeho Vault most (CMI Injector), samotná ekonomika CMI se u Vaultu neregistruje.

## Příkazy

`/ja` (aliasy `/auction` a `/ah` jdou změnit v `command.aliases`)

`/ja sell [cena]` · `/ja auction [start] [okamžitý nákup]` · `/ja bid <id> <částka>` · `/ja buyout <id>` · `/ja mylistings` · `/ja claim` · `/ja search <text>` · `/ja history` · `/ja reload` · `/ja admin remove <id>`

Oprávnění: `justauction.use`, `justauction.sell`, `justauction.auction`, `justauction.broadcast.receive` (všichni), `justauction.admin` (op), `justauction.limit.<n>` (max. počet nabídek), `justauction.bypass.limit`, `justauction.bypass.creative`.

Folia zatím není podporována (pro 26.4 neexistuje build). MySQL je ověřené (testy i živý server); u MySQL 8+ se samopodepsaným certifikátem nastav `storage.mariadb.ssl-mode: trust`. Samotný MariaDB server zatím ověřený není.

Aukce: `/ja auction 100 500` zahájí aukci s vyvolávací cenou 100 a okamžitým nákupem za 500. Příhoz se hráči strhne hned, při přehození se mu vrátí. Příhoz v posledních `anti-snipe-seconds` aukci prodlouží. Po konci dostane vítěz předmět a prodejce příhoz minus poplatek. Aukci s příhozy nelze zrušit.

Oznámení do chatu se zapínají po jednom v sekci `broadcast` v `config.yml` (vše je ve výchozím stavu vypnuto). Statistiky bStats jdou vypnout přes `metrics: false`.

Plugin je zdarma. Chcete-li, můžete projekt dobrovolně podpořit (bez výhod ve hře): [PayPal](https://www.paypal.com/donate/?hosted_button_id=94D2D46EHKU5S).

Licence [MIT](LICENSE).
