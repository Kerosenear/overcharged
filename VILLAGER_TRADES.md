# Villager trade configuration

The mod generates `config/overcharged-villager-trades.json` on first launch.
Each villager receives a random set of 5–11 trades from its profession list.
Every offer becomes permanently unavailable after one use. Keep at least 11
entries per profession if every offer should be different.

```json
"minecraft:librarian": [
  {
    "buy": { "item": "minecraft:paper", "count": 20 },
    "buy_alternatives": [
      { "item": "minecraft:book", "count": 5 }
    ],
    "sell": { "item": "minecraft:emerald", "count": 1 }
  },
  {
    "buy": { "item": "minecraft:book", "count": 1 },
    "buy_second": { "item": "minecraft:emerald", "count": 3 },
    "sell": { "item": "minecraft:enchanted_book", "count": 1 }
  }
]
```

Use any valid item ID in `item`. `buy_alternatives` selects one alternative
first price when the villager is created. Remove a trade object to disable it,
or add a new object to create another offer. Restart the world/server after editing.
Changes affect villagers created after the restart; existing villagers retain
their offers and their already-used trade state.
