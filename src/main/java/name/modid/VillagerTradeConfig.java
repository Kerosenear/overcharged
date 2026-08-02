package name.modid;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class VillagerTradeConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
		.getConfigDir()
		.resolve("overcharged-villager-trades.json");
	private static final Map<ResourceLocation, List<TradeDefinition>> TRADES = new LinkedHashMap<>();

	private VillagerTradeConfig() {
	}

	public static void initialize() {
		if (Files.exists(CONFIG_PATH)) {
			load();
		} else {
			createDefaults();
			write();
		}
	}

	public static MerchantOffers createOffers(VillagerProfession profession, RandomSource random) {
		MerchantOffers offers = new MerchantOffers();
		List<TradeDefinition> definitions = TRADES.get(BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession));
		if (definitions == null || definitions.isEmpty()) {
			return offers;
		}
		int offerCount = 5 + random.nextInt(7);
		List<TradeDefinition> remainingDefinitions = new ArrayList<>(definitions);
		for (int index = 0; index < offerCount; index++) {
			if (remainingDefinitions.isEmpty()) {
				remainingDefinitions.addAll(definitions);
			}
			TradeDefinition definition = remainingDefinitions.remove(random.nextInt(remainingDefinitions.size()));
			MerchantOffer offer = definition.createOffer(random);
			if (offer != null) {
				offers.add(offer);
			}
		}
		return offers;
	}

	private static void load() {
		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			JsonObject professions = root.has("professions") && root.get("professions").isJsonObject()
				? root.getAsJsonObject("professions")
				: new JsonObject();
			for (Map.Entry<String, JsonElement> entry : professions.entrySet()) {
				ResourceLocation professionId = ResourceLocation.tryParse(entry.getKey());
				if (professionId == null || !entry.getValue().isJsonArray()) {
					continue;
				}
				List<TradeDefinition> trades = new ArrayList<>();
				for (JsonElement value : entry.getValue().getAsJsonArray()) {
					if (!value.isJsonObject()) {
						continue;
					}
					TradeDefinition trade = readTrade(value.getAsJsonObject());
					if (trade != null) {
						trades.add(trade);
					}
				}
				TRADES.put(professionId, trades);
			}
		} catch (Exception exception) {
			Overcharged.LOGGER.error("Could not load villager trade config; using starter trades.", exception);
			TRADES.clear();
			createDefaults();
			write();
		}
	}

	private static TradeDefinition readTrade(JsonObject json) {
		ItemAmount buy = readItemAmount(json.get("buy"));
		ItemAmount sell = readItemAmount(json.get("sell"));
		if (buy == null || sell == null) {
			return null;
		}
		List<ItemAmount> buyOptions = new ArrayList<>();
		buyOptions.add(buy);
		if (json.has("buy_alternatives") && json.get("buy_alternatives").isJsonArray()) {
			for (JsonElement alternative : json.getAsJsonArray("buy_alternatives")) {
				ItemAmount alternativePrice = readItemAmount(alternative);
				if (alternativePrice != null) {
					buyOptions.add(alternativePrice);
				}
			}
		}
		return new TradeDefinition(List.copyOf(buyOptions), readItemAmount(json.get("buy_second")), sell);
	}

	private static ItemAmount readItemAmount(JsonElement element) {
		if (element == null || !element.isJsonObject()) {
			return null;
		}
		JsonObject json = element.getAsJsonObject();
		if (!json.has("item") || !json.get("item").isJsonPrimitive()) {
			return null;
		}
		ResourceLocation itemId = ResourceLocation.tryParse(json.get("item").getAsString());
		if (itemId == null) {
			return null;
		}
		Item item = BuiltInRegistries.ITEM.get(itemId);
		if (item == Items.AIR) {
			return null;
		}
		int count = json.has("count") && json.get("count").isJsonPrimitive()
			? Math.max(1, json.get("count").getAsInt())
			: 1;
		return new ItemAmount(item, count);
	}

	private static void createDefaults() {
		put("minecraft:armorer", trade("minecraft:iron_ingot", 4, "minecraft:emerald", 1));
		put("minecraft:butcher", trade("minecraft:beef", 10, "minecraft:emerald", 1));
		put("minecraft:cartographer", trade("minecraft:paper", 12, "minecraft:emerald", 1));
		put("minecraft:cleric", trade("minecraft:rotten_flesh", 16, "minecraft:emerald", 1));
		put("minecraft:farmer", trade("minecraft:wheat", 20, "minecraft:emerald", 1));
		put("minecraft:fisherman", trade("minecraft:cod", 12, "minecraft:emerald", 1));
		put("minecraft:fletcher", trade("minecraft:stick", 24, "minecraft:emerald", 1));
		put("minecraft:leatherworker", trade("minecraft:leather", 6, "minecraft:emerald", 1));
		put("minecraft:librarian", trade("minecraft:paper", 20, "minecraft:emerald", 1));
		put("minecraft:mason", trade("minecraft:stone", 20, "minecraft:emerald", 1));
		put("minecraft:shepherd", trade("minecraft:white_wool", 18, "minecraft:emerald", 1));
		put("minecraft:toolsmith", trade("minecraft:iron_ingot", 4, "minecraft:emerald", 1));
		put("minecraft:weaponsmith", trade("minecraft:iron_ingot", 4, "minecraft:emerald", 1));
	}

	private static void put(String professionId, TradeDefinition... trades) {
		TRADES.put(ResourceLocation.parse(professionId), List.of(trades));
	}

	private static TradeDefinition trade(String buyItem, int buyCount, String sellItem, int sellCount) {
		return new TradeDefinition(
			List.of(new ItemAmount(BuiltInRegistries.ITEM.get(ResourceLocation.parse(buyItem)), buyCount)),
			null,
			new ItemAmount(BuiltInRegistries.ITEM.get(ResourceLocation.parse(sellItem)), sellCount)
		);
	}

	private static void write() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			JsonObject root = new JsonObject();
			root.addProperty("_comment", "Every listed trade is offered once per villager and is permanently exhausted after one use.");
			JsonObject professions = new JsonObject();
			for (Map.Entry<ResourceLocation, List<TradeDefinition>> entry : TRADES.entrySet()) {
				JsonArray trades = new JsonArray();
				for (TradeDefinition trade : entry.getValue()) {
					trades.add(writeTrade(trade));
				}
				professions.add(entry.getKey().toString(), trades);
			}
			root.add("professions", professions);
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException exception) {
			Overcharged.LOGGER.error("Could not write villager trade config.", exception);
		}
	}

	private static JsonObject writeTrade(TradeDefinition trade) {
		JsonObject json = new JsonObject();
		json.add("buy", writeItemAmount(trade.buyOptions().getFirst()));
		if (trade.buyOptions().size() > 1) {
			JsonArray alternatives = new JsonArray();
			for (int index = 1; index < trade.buyOptions().size(); index++) {
				alternatives.add(writeItemAmount(trade.buyOptions().get(index)));
			}
			json.add("buy_alternatives", alternatives);
		}
		if (trade.buySecond() != null) {
			json.add("buy_second", writeItemAmount(trade.buySecond()));
		}
		json.add("sell", writeItemAmount(trade.sell()));
		return json;
	}

	private static JsonObject writeItemAmount(ItemAmount amount) {
		JsonObject json = new JsonObject();
		json.addProperty("item", BuiltInRegistries.ITEM.getKey(amount.item()).toString());
		json.addProperty("count", amount.count());
		return json;
	}

	private record ItemAmount(Item item, int count) {
	}

	private record TradeDefinition(List<ItemAmount> buyOptions, ItemAmount buySecond, ItemAmount sell) {
		private MerchantOffer createOffer(RandomSource random) {
			ItemAmount buy = buyOptions.get(random.nextInt(buyOptions.size()));
			ItemCost firstCost = new ItemCost(buy.item(), buy.count());
			ItemStack result = new ItemStack(sell.item(), sell.count());
			return buySecond == null
				? new MerchantOffer(firstCost, result, 1, 0, 0.0F)
				: new MerchantOffer(
					firstCost,
					Optional.of(new ItemCost(buySecond.item(), buySecond.count())),
					result,
					1,
					0,
					0,
					0.0F
				);
		}
	}
}
