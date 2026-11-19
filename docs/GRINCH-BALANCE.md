# Grinch Hunt balance settings — PulseGames 0.11.4

Attribution: AurorasChaos (on behalf of Player Ready).

Arena `settings` retain legacy defaults when absent. Edit the Grinch arena YAML then
`/admin games reload`; existing rounds keep their arena object and new rounds use the
reloaded one. A jar update from 0.11.3 needs one warned full restart.

```yaml
settings:
  time-limit: 240
  timeout-held-min: 3
  carry-limit: 2
  bank-target: 10
  catch-radius: 2.5
  catch-hold-seconds: 2.5
```

Defaults remain 300 seconds, held 1, carry 3, bank 15, 2.2 blocks and 3 seconds.
Three hits still tags; continuous sneak-hold requires line of sight, the same target,
and configured range. Bots, sidebar, instructions, progress and end summary use the
same settings. Late-game bell/reveal threshold remains two-thirds of the bank target.
Three presents/tree is unchanged (20 trees / 60 presents on the deployed map).
Bank 10 maintains five full deliveries at carry 2. The timeout minimum is total
carried by active Grinches: solo carry 2 cannot reach held 3, so solo must bank 10;
at 12+ players two Grinches can meet held 3 together. Seasonal trial access unchanged.
