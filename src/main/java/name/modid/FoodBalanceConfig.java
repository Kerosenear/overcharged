package name.modid;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FoodBalanceConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
		.getConfigDir()
		.resolve("overcharged-foods.json");
	private static final float DEFAULT_BASE_REGENERATION = 0.20F;
	private static final Map<ResourceLocation, FoodSettings> SETTINGS = new HashMap<>();
	private static float baseRegeneration = DEFAULT_BASE_REGENERATION;
	private static boolean initialized;

	private FoodBalanceConfig() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		Map<ResourceLocation, FoodSettings> defaults = createDefaults();
		if (Files.exists(CONFIG_PATH)) {
			load(defaults);
		} else {
			SETTINGS.putAll(defaults);
			writeConfig();
		}
		initialized = true;
	}

	public static FoodSettings getSettings(ItemStack stack, FoodProperties fallbackProperties) {
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		FoodSettings settings = SETTINGS.get(itemId);
		return settings != null ? settings : defaultSettings(fallbackProperties);
	}

	public static FoodSettings getSettings(ItemStack stack) {
		FoodProperties properties = stack.get(DataComponents.FOOD);
		return properties == null ? null : getSettings(stack, properties);
	}

	public static float getBaseRegeneration() {
		return baseRegeneration;
	}

	public static String formatDuration(FoodSettings settings) {
		float minutes = settings.durationMinutes();
		return minutes == Math.round(minutes)
			? Math.round(minutes) + "m"
			: String.format(java.util.Locale.ROOT, "%.1fm", minutes);
	}

	private static Map<ResourceLocation, FoodSettings> createDefaults() {
		Map<ResourceLocation, FoodSettings> defaults = new HashMap<>();
		for (Item item : BuiltInRegistries.ITEM) {
			FoodProperties properties = item.getDefaultInstance().get(DataComponents.FOOD);
			if (properties != null) {
				defaults.put(BuiltInRegistries.ITEM.getKey(item), defaultSettings(properties));
			}
		}
		defaults.put(
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "overvorld_chorus_fruit"),
			new FoodSettings(1.0F, 0.10F, List.of())
		);
		return defaults;
	}

	private static FoodSettings defaultSettings(FoodProperties properties) {
		float healthPerSecond = Math.round((0.03F + properties.nutrition() * 0.01F) * 100.0F) / 100.0F;
		return new FoodSettings(
			FoodSlotRules.durationMinutes(properties),
			healthPerSecond,
			List.of()
		);
	}

	private static void load(Map<ResourceLocation, FoodSettings> defaults) {
		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			baseRegeneration = Math.max(
				0.0F,
				readFloat(root, "base_regeneration_hp_per_second", DEFAULT_BASE_REGENERATION)
			);
			JsonObject foods = root.has("foods") && root.get("foods").isJsonObject()
				? root.getAsJsonObject("foods")
				: new JsonObject();
			boolean missingEntry = false;
			for (Map.Entry<ResourceLocation, FoodSettings> entry : defaults.entrySet()) {
				JsonElement configured = foods.get(entry.getKey().toString());
				missingEntry |= configured == null || !configured.isJsonObject();
				SETTINGS.put(entry.getKey(), configured != null && configured.isJsonObject()
					? readSettings(configured.getAsJsonObject(), entry.getValue())
					: entry.getValue());
			}
			if (missingEntry) {
				writeConfig();
			}
		} catch (Exception exception) {
			Overcharged.LOGGER.warn("Could not load food balance config; using generated defaults.", exception);
			SETTINGS.clear();
			SETTINGS.putAll(defaults);
			baseRegeneration = DEFAULT_BASE_REGENERATION;
			writeConfig();
		}
	}

	private static FoodSettings readSettings(JsonObject json, FoodSettings defaults) {
		float duration = Math.max(0.1F, readFloat(json, "duration_minutes", defaults.durationMinutes()));
		float regeneration = Math.max(0.0F, readFloat(json, "health_per_second", defaults.healthPerSecond()));
		List<String> effects = new ArrayList<>();
		if (json.has("effects") && json.get("effects").isJsonArray()) {
			for (JsonElement effect : json.getAsJsonArray("effects")) {
				if (effect.isJsonPrimitive() && effect.getAsJsonPrimitive().isString()) {
					effects.add(effect.getAsString());
				}
			}
		}
		return new FoodSettings(duration, regeneration, effects);
	}

	private static float readFloat(JsonObject json, String key, float fallback) {
		return json.has(key) && json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isNumber()
			? json.get(key).getAsFloat()
			: fallback;
	}

	private static void writeConfig() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			JsonObject root = new JsonObject();
			root.addProperty("base_regeneration_hp_per_second", baseRegeneration);
			JsonObject foods = new JsonObject();
			SETTINGS.entrySet().stream()
				.sorted(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString)))
				.forEach(entry -> foods.add(entry.getKey().toString(), writeSettings(entry.getValue())));
			root.add("foods", foods);
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException exception) {
			Overcharged.LOGGER.error("Could not write food balance config.", exception);
		}
	}

	private static JsonObject writeSettings(FoodSettings settings) {
		JsonObject json = new JsonObject();
		json.addProperty("duration_minutes", settings.durationMinutes());
		json.addProperty("health_per_second", settings.healthPerSecond());
		JsonArray effects = new JsonArray();
		for (String effect : settings.effects()) {
			effects.add(effect);
		}
		json.add("effects", effects);
		return json;
	}

	public record FoodSettings(float durationMinutes, float healthPerSecond, List<String> effects) {
		public FoodSettings {
			effects = List.copyOf(effects);
		}

		public int durationTicks() {
			return Math.round(durationMinutes * 1200.0F);
		}
	}
}
