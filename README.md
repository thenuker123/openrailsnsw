# 🚆 OpenRailsNSW

[![Version](https://img.shields.io/badge/version-0.6.1--alpha-orange?style=flat-square)](https://github.com/tx-bers/OpenRailsNSW)
[![Status](https://img.shields.io/badge/status-alpha-orange?style=flat-square)](#project-status)
[![GitHub stars](https://img.shields.io/github/stars/tx-bers/OpenRailsNSW?style=flat-square&logo=github)](https://github.com/tx-bers/OpenRailsNSW/stargazers)
[![Forks](https://img.shields.io/github/forks/tx-bers/OpenRailsNSW?style=flat-square&logo=github)](https://github.com/tx-bers/OpenRailsNSW/forks)
[![Website](https://img.shields.io/badge/website-live-2ea44f?style=flat-square&logo=googlechrome&logoColor=white)](https://krsrv.tail416182.ts.net/)
[![Website visitors](https://img.shields.io/endpoint?url=https%3A%2F%2Fkrsrv.tail416182.ts.net%2Fapi%2Fstats%2Fbadge&style=flat-square)](https://krsrv.tail416182.ts.net/)
[![Last commit](https://img.shields.io/github/last-commit/tx-bers/OpenRailsNSW?style=flat-square&logo=git)](https://github.com/tx-bers/OpenRailsNSW/commits/main)
[![Python](https://img.shields.io/badge/python-3.10%2B-3776AB?style=flat-square&logo=python&logoColor=white)](#technology)

**An independent live Sydney rail network tracking project.**

OpenRailsNSW is a railway tracking platform with a live web map and a native Android app for Sydney Trains vehicle positions.

🌐 **Live website:** https://krsrv.tail416182.ts.net/

![OpenRailsNSW live map](docs/screenshot.jpg)

## Features

- Live Sydney Trains vehicle positions
- Interactive map using OpenStreetMap
- Vehicle information and tracking
- Train set and carriage information where available
- Multi-select fleet filter with live running counts
- Station pages: upcoming trains with delays and platforms, service alerts, platforms, accessibility and lines
- Rare-train spotting: Empty, rare, heritage, scrap transfers and more show on the map and upcoming platforms
- Station search and map markers
- Heritage and rare-event ticker with AI-summarised popups and source links
- Review-before-publish event submissions from Telegram `/heritage`
- Dark/light themes, accent colours and banner preferences saved per device
- Settings page with bring-your-own AI provider and UX theme choices
- Public API for accessing vehicle data, events and site statistics
- Native Android app with a MapLibre map, searchable train list and service details ([Android setup](OpenRailsNSW/README.md))

support? want to help? come to our discord: https://discord.gg/NsRDu8BF

## Project status

**Alpha 0.6.1** — early but usable. The live map, station pages, alerts and
rare-train spotting all work. Heritage and rare-event banners with AI summaries
are included, with a settings page, bring-your-own AI keys and Telegram-only
event moderation. Expect rough edges and breaking changes while the project is
in alpha.

## Changelog

Latest release: **0.6.1-alpha** (9 December 2026)

- Compact line-coloured run-number markers replace the oversized train boxes
- Markers collapse to small coloured dots at city-wide zoom levels
- Train popups show run number, route, destination, class and live details
- Mobile popups sit below the search bar and fit screens down to 320px
- `/api/vehicles` now exposes run numbers and route colours

See [CHANGELOG.md](CHANGELOG.md) for the full release history.


# ToDo list for ORNSW

## KEYS
- ☑️ = done
- ❔️ = unsure
- ❌️ = canceled/delayed
- 🔶️ = semi working
- ❎️ = to be added

### 
- ☑️Add tracking api for base map
	- using tfnsw api or other third party to display trains on the map.
- 🔶️Station info
	- More station info will be added like the amenities at the station, 
- ☑️Fleets
	- Main fleets were added, unknown runs will attempt to pull from other sources.
- ☑️Car count
	- show how many carriages are available on the vehicle/consist
- ☑️Rare trains notification
	- either by push notification, or a banner at the top of the screen
	- done: heritage and rare events scroll in a top banner and open a summary popup.
- 🔶️Pull rare trains from various sources
	- Rare trains will be pulled from various sources (discord, facebook, etc.)
	- started: links can be submitted from Telegram and summarised by AI.
- ❎️Add selection for "favourite train sets" in a banner
	- You can choose your favourite sets(example xpt) it will then show a push notification or similar to when it is running/runs past your book marked stations or spots
- ❔️Add freight trains
	- add freight trains from either facebook groups or other third party sources, may be unreliable.
- ❎️Add maintenance center areas
	- Main areas where trains get maintained/stored will glow on the map, can be toggled 
- ❎️Add level crossings
	- Add most level crossings on the network, you can press a level crossing and it will show approximate time a train will pass.
- ❔️Add Predicted routes for some runs (example from fmc to enfield to Sydenham and exiting)
	- Using gpx tracks or similar, a line will be generated in areas where tracking might not be available(entering and exiting freight networks, this may be un reliable)
- ❔️Add different map styles
	- Add different map styles for osm.
- 🔶️Mobile app
	- A native Android MVP is available in [`OpenRailsNSW/`](OpenRailsNSW/README.md); contributions and testing on real devices are welcome.
- ❎️Train speeds
	- train speeds will be added by tfnsw trackers, or using math between pings.
- 🔶️Predicted times
	- trains that dont show time passing stations will use math to display an approximate time it passes stations, level crossings or custom spots
- ❎️custom markers around rail corridors
	- add a way to add custom spots (view points or others), it will show on the map and you can configure it (photos, coordinates, passing times, directions, and you can choose to upload it to the server for others to see.
- 🔶️Track work info
	- pull info from tfnsw feeds. It may be unreliable.
- ❎️Aproxximate from stations /  in stations or depots
	- trains you are on will show times when it passes areas like fmc, what side, and other info.
- ❔️Tracking time out counter, reasons
	- some trains might not ping for more than 2 minutes, (example, pull what train it is, like a steam train collecting water, it will then try pull from a source, if not then ai will try to generate, you may need to input your own api key for this.)
- ☑️Ui theming
	- add custom themes to the app (material 3, liquid glass, custom themes or colors,
	- started: dark/light themes, four accent colours and reduced-motion options. The UX theme picker lists Standard plus CityRail and Material 3 as coming soon.
- ❎️Run history
	- show up to about a week of history, with a playback time line for some trains. Show  up to a week of trains passing a station
- ☑️Add heritage events
	- show up coming heritage events in a banner, and include times available inside of the stations.
	- done: scrolling banner, AI summary popup with a More info link, and Telegram submissions.
 - ❔️add cloud sync
 	- add a method for cloud sync (google account, email register). this can be used for syncing fav sets, fav locations, themes, other settings.
  - 
[  ] 



### Known limitations

- The timetable may take a few seconds to load when the service starts
- Some non-revenue trips have no realtime tracking updates and may not appear.
- For now, some rails, or trains may not track. Because its either private, no tracking onboard or in the rail area

## Technology

- Python
- Flask
- Gunicorn
- SQLite (visitor analytics and heritage events)
- JavaScript
- Leaflet
- OpenStreetMap
- Transport for NSW GTFS Realtime
- Ollama, with optional Gemini/Groq/OpenRouter fallback, for event summaries

## API

OpenRailsNSW provides several endpoints:

| Endpoint | Description |
|---|---|
| `/api/vehicles` | Live vehicle positions |
| `/api/status` | Feed status and current version |
| `/api/stations` | List of stations |
| `/api/stations/<id>` | Station info, upcoming trains and alerts |
| `/api/stats` | Website visitors, views and today's totals |
| `/api/stats/badge` | shields.io badge data for the visitor counter |
| `/api/events` | Published heritage and rare events for the banner |
| `/api/events/admin` | Draft, published and archived events (admin token) |
| `/api/key/test` | Check a Transport for NSW API key without storing it |
| `/api/ai/test` | Test a visitor-supplied AI provider key and model |
| `/api/info` | Project information |

See [API.md](API.md) for documentation.

## Settings and AI keys

The settings page (`/settings`) stores preferences per browser: dark/light/auto theme, accent
colour, ticker options, reduced motion and the UX theme choice. Standard is active; CityRail
and Material 3 are visible as **Coming soon** buttons.

Visitors can also connect their own AI provider (OpenAI, Gemini, OpenRouter or a custom
OpenAI-compatible endpoint) with a model and API key. The key stays in browser storage and is
only sent to the server for an optional connection test. It is never written to the database
or logs. Event summaries on the server still use the keys in `.env`.

## Heritage events

Published events drive a scrolling banner at the top of the map. Clicking an event opens a
summary popup over a blurred backdrop with a **More info** link to the original article.

Event moderation is **Telegram-only**; no admin controls or tokens are exposed on the website.
The admin API also refuses requests that arrive through the public Funnel, so it can only be
used from the server itself. The existing bot has a `/heritage` command (or the Heritage event
menu button). Send a link, review the AI draft, then tap Publish or Discard. The bot is a
separate service from the web app and can be run on its own.

Event summaries use a local Ollama model first, then Gemini, Groq or OpenRouter when keys
are configured. Drafts are stored in `data/events.db`; nothing appears on the map until it
is published.

Server settings for this feature:

| Variable | Purpose |
|---|---|
| `EVENTS_ADMIN_TOKEN` | Long random token for admin and submission endpoints |
| `EVENTS_DB` | Optional path to the events database |
| `OLLAMA_URL`, `OLLAMA_MODEL` | Local summariser |
| `GEMINI_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY` | Optional cloud fallbacks |

The Telegram bot also needs `OPENRAILS_URL` and `OPENRAILS_ADMIN_TOKEN` in its own `.env`.


## Contributing

Contributions are welcome!

1. Fork this repository.
2. Create a new branch.
3. Make your changes.
4. Submit a Pull Request.

See [CONTRIBUTING.md](CONTRIBUTING.md) for details.

## Project Documentation

- [API Documentation](API.md)
- [Changelog](CHANGELOG.md)
- [Contribution Guidelines](CONTRIBUTING.md)
- [AI Project Information](llms.txt)

## Data Source

Live railway information is sourced from Transport for NSW GTFS Realtime services.

OpenRailsNSW is an independent project and is not affiliated with Transport for NSW.

## Licence

Check the repository's licence file for permitted use and redistribution.



<sup><sub>yes this is vibe coded lmao</sub></sup>



