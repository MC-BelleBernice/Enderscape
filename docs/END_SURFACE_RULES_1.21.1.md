# End surface rules — Fabric 3.0.7 vs NeoForge 1.21.1

## Fabric 3.0.7 (MC 26.4)

- Registry: `minecraft:material_rule` (`worldgen/material_rule/end.json`)
- Lithostitched **2.0.8**: `lithostitched:set_material_rule` prepends `enderscape:end` onto `minecraft:end`
- `new_terrain` `noise_settings/end.json` uses `"material_rule": "minecraft:end"` (no `surface_rule`)

## NeoForge 1.21.1 (Lithostitched 1.5.2)

- Vanilla has no `material_rule` on `noise_settings`; use **`surface_rule`** only.
- Lithostitched **1.5.2** has no `set_material_rule`. Equivalent:
  - Surface rule pack entries: `data/<ns>/lithostitched/surface_rule/<id>.json`
  - Modifier: `lithostitched:add_surface_rule` with `levels`, `surface_rule`, optional `injection_type` (`prepend` | `append`, default `prepend`)

### Wired in this port

| Path | Role |
| --- | --- |
| `data/enderscape/lithostitched/surface_rule/end.json` | Enderscape biome surface logic (adapted from Fabric `material_rule/end`) |
| `data/enderscape/lithostitched/worldgen_modifier/material_rules/end.json` | Prepends that rule on `minecraft:the_end` |
| `resourcepacks/new_terrain/.../noise_settings/end.json` | Custom noise router; base `surface_rule` stays end stone (vanilla 1.21.1 end also uses flat end stone) |

### JSON adaptations from Fabric material rules

- Block states: `Name` / `Properties` (not `id`)
- `minecraft:on_floor` material condition → `minecraft:not` + `minecraft:hole` (surface-rule equivalent)
- `biome_is` string → single-element array

### Blockers / follow-ups

- Upgrading to Lithostitched 2.x (when available for NeoForge 1.21.1) could restore `set_material_rule` + `material_rule` noise_settings parity with 26.4.
- In-game worldgen smoke test not run in this task (no Minecraft launch).