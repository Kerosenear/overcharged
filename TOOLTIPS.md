# Descriptions of items

To add a description to an item, add a line to both language files:

- `src/main/resources/assets/overcharged/lang/uk_ua.json`
- `src/main/resources/assets/overcharged/lang/en_us.json`

Use the item's registry ID in this format:

```json
"tooltip.overcharged.merchant_charter": "Потрібна для торгівлі з жителями"
```

The description is shown in gray below the item name. It also works with vanilla items:

```json
"tooltip.minecraft.furnace": "Плавить предмети у чотири рази швидше"
```

For several lines, add numbered keys after the first line:

```json
"tooltip.overcharged.personal_pearl": "Телепортує пов'язаного ендермена",
"tooltip.overcharged.personal_pearl.1": "Має 80% шанс повернутися після кидка"
```

After changing a language file, run `./gradlew.bat build` to create an updated mod jar.

## Food balance

The first run creates `config/overcharged-foods.json` with an entry for every food item. Each entry controls the actual mechanic and tooltip:

```json
"minecraft:golden_apple": {
  "duration_minutes": 20,
  "health_per_second": 0.12,
  "effects": [
    "Дає тимчасове поглинання та регенерацію"
  ]
}
```

`base_regeneration_hp_per_second` at the top of the file controls the player's passive regeneration without active food.
