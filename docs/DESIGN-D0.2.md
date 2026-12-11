# Design checkpoint D0.2 — Automotive main interface

Code baseline: Core 0.9.6, e75bfd7511ac63f71b3c394e2b4f078d5107b2d6. Kotlin/Android SDK unchanged. APK 0.9.6 confirmed built: https://github.com/LPYURA2/Tycoon-2.0/actions/runs/48887681690/artifacts/16574193501 . Installation and execution not verified. This is a design-only checkpoint, not 0.9.7 code.

Editable design source: https://www.figma.com/design/KRUaiy0lVt0pJMOPmTV0SK . Keep the approved office unchanged. Roboto, restrained light background, flat controls, teal accent. Main screens full-screen; pause and important events are centered overlays. Office: budget, fans, date (day/month/year), headline, sales graph, six navigation items, one pause button. No speed controls. Start in January 1980 proposed for both games; preserve historical availability, not fixed winners. All example values are illustrative.

## Screen inventory (1440 x 810)
01 Office 1:156
02 Main menu 1:359
03 Research 1:522
04 Car configurator 14:63
05 Projects 14:177
06 Factories 14:279
07 Market/contracts 14:319
08 Body selection 23:4
09 Own body/proportions 23:53
10 New company 23:118
11 Company 31:3
12 Competitors 31:47
13 Competitor profile 31:94
14 News/industry publications 31:128
15 Technology history 31:160
16 Important random event 31:197
17 Pause 31:424
18 Settings 31:651
19 Body/wings and doors 31:689

All nine new states visually reviewed. Modal background dates corrected. No new generated artwork/credits in this checkpoint. Earlier vehicle sprites are static; no 3D model or working configurator yet. Tabs, buttons, graphs and settings are mockups, not working UI. The main navigation is covered at the design level; remaining constructors, subpages and device-game designs not finished. No APK integration yet.

## Body construction
Base architecture → overall dimensions/wheelbase/overhangs → frame and geometry → wings, doors, roof, glazing, arches → exterior details → materials/finish → calculated results. Save own reusable named body. Geometry must visibly change and affect mass, aerodynamics, cabin space, safety, price and platform fit. No mandatory repeated redesign. Further screens for own platforms, engines, transmissions, interiors and body substeps needed.

## Competitors
Owner requests fictional analogues of recognizable real manufacturers, not a single Northstar. Working examples: Мэрдесен (German premium), Саб (Swedish engineering/safety), Тойкан (Japanese mass-market), Дата (affordable), Баварен, Волькен, Форден, Реноль, Ферран. Names, spelling, regions and specializations are draft; ambiguous names require owner review later. Original logos/art, independent historical trajectories. Start with existing companies, actual budgets, products, factories, technology and strategies. Adaptation, partnerships, failure possible. Public profiles must not disclose private research/budget. No hard-coded historical winner.

## Random events
Candidate event families: macroeconomy, fuel and materials, regulations, plant downtime, staffing, reviews, collaboration. Event probabilities depend on world conditions/era/company exposure; avoid spam, arbitrary punishment and player-centric bias. Use deterministic seeded randomness with persisted state, stable event IDs and exactly-once application. Apply changes to simulation first, then publish factual news. Important events pause; ordinary events only ticker/history. Contract terms remain unchanged unless explicit renegotiation/terms allow it. Example steel price event +8% on new purchases, not existing contracts; percentage is illustrative. Choices must be meaningful, no mandatory choice for informational events. Record event parameters, affected entities, dates, outcomes; save/load must preserve pending notices and not reroll. Tests: same seed and actions reproduce results; no duplicate effects after load; valid era, actual effects; player and AI both affected; existing agreements honored; no false news.

## Next
Finish major remaining automotive subviews and constructors and technology-game interface in same design language; then port approved Figma screens into actual Kotlin Android Views/XML, using live game state, real sales history/fans (not fake metrics), natural calendar, accessible targets and adaptive layouts. Integrate body model, era catalog, multi-company simulation, random events and saved news. Do not pretend mockup controls work. Retain all previous mechanics and tests. Build both APK, verify installation, screenshots and end-to-end gameplay; report remaining gaps. The user requires every development reply to include full archive, current state, continuation point and new-chat message.
