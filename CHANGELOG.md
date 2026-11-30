# Combined RCD changelog

## 19 November 2026 — PulseGames 0.11.3

Author: **AurorasChaos (on behalf of Player Ready)**.

- Grinch Hunt: native red tree beacon alarms with safe cloned-world restoration;
  surface-aware fading particle soles; configurable footprint spacing/lifetimes,
  quieter rate-limited alarms and role/objective hints. Major balance rules retained.
- Present Panic: named toy/paper/team-bow recipe cards, order slip, inventory
  swatches and completion lore; dimmed named station icons with personal next-step
  particles, arrow/distance, tutorial and `/play help`. Wrong choices preserve cargo;
  guided delivery waits for a complete recipe; stolen gifts need the new team's bow.
- Separate runtime flags default off with UUID canaries. One authorised release
  targets MinigamesTest only; actual test/deployment receipts are in the ops record.

## 17 November 2026 — PulseGames 0.11.2 / PulseNetwork 0.2.8

Author: **AurorasChaos (on behalf of Player Ready)**.

- Integrates Christmas games #101, minigames round #103 and test safeguarding #102 into the primary-branch release candidate. #103 supersedes the original Christmas implementation: preserve its Present Panic scoring/wrapping, Citizens movement restoration, equal workshop routes, visible Grinch tags and complete setup marker requirements.
- Adds Present Panic and Grinch Hunt, seasonal preview/calendar and rewards, authored game guides on Java and Bedrock, and kart content/physics/showcase work behind the existing default-off gates.
- Combines the independent Paper/Velocity safeguarding guards, protected staff journals and review/report tools. Aurora agreed **90-day chat-log retention** on 17 November 2026; configuration and policy notes now record the agreement.
- RCD targets only minigamestest (PulseGames + PulseAddon) and survivaltest (PulseAddon). The independent PulseNetwork adapters are built/tested here but remain undeployed; PulseAddon supplies backend protection on those compatible servers. No shared proxy change is authorised.
- Existing seasonal, broad-feature, bots and kart trial defaults remain closed. Deployment receipts and remaining Java/Bedrock acceptance are recorded in the RCD STATUS file.
