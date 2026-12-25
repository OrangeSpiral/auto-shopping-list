# Krepšelis — automated shopping list

An Android app that collects this week's **IKI** and **MAXIMA** deals (Lithuania) and shows only the ones that matter to you. You tell it what you like with 👍 and 👎, so you no longer have to scroll through two store apps every week.

The app itself is in Lithuanian; the tab names are given below in brackets.

## Features

- **For you** (Tau): deals from both stores ranked for you, grouped by category. Only what you chose is here: products you gave 👍, categories you marked Like, and your "always show" keywords. A liked product does not bring in similar ones.
- **Learns from you**: 👍 puts a product on your list, 👎 stops suggesting it. In "All deals" and "To rate", products like the ones you gave 👍 move up and those like 👎 move down. Ratings belong to the product, so they still count when it returns with a different discount.
- **All deals** (Visos): every current deal, also the ones you disliked or hid, with your rating on each. Handy for things you buy once a year. Grouped by category, with search for words that begin exactly as typed (`pienas` finds "Pienas", not "pieniškos bandelės"; `pri` does not find "Sprite") and a store filter.
- **To rate** (Įvertinti): deals you have not given 👍 or 👎 yet, so you can go through new ones quickly. A rated deal leaves the list. Hold a deal to select several (or a whole category) and dislike or like them in one go, with undo.
- **My list** (Sąrašas): deals you liked, grouped by store, with tick boxes for use in the shop. You can also type in your own items (bread, eggs…); while typing you see matching deals of this week. A red label on an item shows how many deals you liked match it, and a tap takes you to them.
- **Price history**: each time deals are downloaded, their prices are saved, separately for every pack size and store. A line on a deal tells you when it is the lowest price in three months or was cheaper before; tap a deal to see its earlier discount prices and the price per litre or kilo. It starts empty and only knows weeks in which the app was opened. For deals that show only a percentage ("Elementams DURACELL −50%") the discount itself is followed the same way, without saying anything about the price. Deals with one price for several sizes, or with neither a price nor a percentage, are not followed.
- **IKI Pigintuvas**: deals with an extra discount for those who turn it on in the IKI app are a group of their own at the top of "All deals". A label shows the price with Pigintuvas next to the normal deal price, also on your list. These prices are kept out of the price history.
- **Updates when you open it**: IKI publishes new deals on Mondays and MAXIMA on Tuesdays. Each time you open the app it shows for a moment that it is checking for new deals and downloads the latest offers. Nothing runs in the background and there are no notifications.
- **Private**: no account or server. Your choices are stored only on the phone.

## How it works

| Store  | Source | What is read |
|--------|--------|--------------|
| IKI    | `https://iki.lt/wp-json/iki-app/v1/promos` (public JSON feed) | title, description, price, old price, % off, category, image, valid dates, Pigintuvas price |
| MAXIMA | `https://www.maxima.lt/pasiulymai` (public offers page) | offer cards: title, price, old price, % off or bundle, unit price, category, image, end date |

Both stores' categories are mapped onto one shared list (dairy & eggs, cosmetics & hygiene, flowers & plants, …).

Ranking (`prefs/Ranker.kt`) adds up:

- +3 for a category you marked **Like** (categories marked **Hide** are only in "All deals")
- +5 when an "always show" keyword matches (a "never show" keyword keeps the deal out of suggestions)
- learned category weight (−3…+3) and learned word weights (−6…+6), updated by 👍/👎
- up to +2.5 for the size of the discount

The score only sets the order. **For you** holds liked products, deals in liked categories and deals matching an "always show" keyword. For keywords and learning, words are compared by stem with Lithuanian endings removed, so `pienas`, `pieno` and `pieniškas` match.

## Project layout

```
app/src/main/java/com/autoshoplist/
├── data/            Deal model, categories, cache, repository
│   └── source/      IKI and MAXIMA parsers, HTTP
├── prefs/           Preferences, text stemming, ranking & learning
└── ui/              Jetpack Compose screens
```

## Build and install

Requirements: JDK 17+ and the Android SDK (platform 37).

```bash
./gradlew testDebugUnitTest     # unit tests
./gradlew assembleRelease       # app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

To also check that both live websites still parse:

```bash
LIVE_TESTS=1 ./gradlew testDebugUnitTest --tests '*LiveSourcesTest*'
```

The release build is signed with the local debug key so it can be installed directly. Use your own signing config before distributing it.

## Notes

- Krepšelis is not affiliated with IKI or MAXIMA. It only reads their public offer pages, and only when the app is opened.
- If a store changes its website, the parser for that store has to be updated. The live test shows when that happens.

## License

MIT, see [LICENSE](LICENSE). The bundled Plus Jakarta Sans font is under the [SIL Open Font License](app/src/main/assets/PlusJakartaSans-OFL.txt).
