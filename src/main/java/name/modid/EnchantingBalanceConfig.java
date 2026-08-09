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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class EnchantingBalanceConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("overcharged-enchanting.json");
	private static final EnchantmentSettings DEFAULT_SETTINGS = new EnchantmentSettings(3, List.of(0, 5, 10));
	private static EnchantmentSettings defaultSettings = DEFAULT_SETTINGS;
	private static final Map<ResourceLocation, EnchantmentSettings> ITEM_SETTINGS = new TreeMap<>((left, right) -> left.toString().compareTo(right.toString()));
	private static boolean initialized;

	private EnchantingBalanceConfig() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		if (Files.exists(CONFIG_PATH)) {
			load();
		} else {
			write();
		}
		initialized = true;
	}

	public static int getMaxEnchantments(ItemStack stack) {
		return getSettings(stack).maxEnchantments();
	}

	public static int getRequiredLevel(ItemStack stack, int slotIndex) {
		List<Integer> requirements = getSettings(stack).levelRequirements();
		if (requirements.isEmpty()) {
			return 0;
		}
		return requirements.get(Math.min(Math.max(slotIndex, 0), requirements.size() - 1));
	}

	public static boolean appliesTo(ItemStack stack) {
		return isGear(stack) || ITEM_SETTINGS.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	private static EnchantmentSettings getSettings(ItemStack stack) {
		return ITEM_SETTINGS.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), defaultSettings);
	}

	private static boolean isGear(ItemStack stack) {
		return stack.getItem().isEnchantable(stack) && !stack.is(Items.BOOK) && !stack.is(Items.ENCHANTED_BOOK);
	}

	private static void load() {
		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			defaultSettings = readSettings(root.getAsJsonObject("default"), DEFAULT_SETTINGS);
			JsonObject items = root.has("items") && root.get("items").isJsonObject()
				? root.getAsJsonObject("items")
				: new JsonObject();
			for (Map.Entry<String, JsonElement> entry : items.entrySet()) {
				if (!entry.getValue().isJsonObject()) {
					continue;
				}
				ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
				if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
					ITEM_SETTINGS.put(id, readSettings(entry.getValue().getAsJsonObject(), defaultSettings));
				}
			}
		} catch (Exception exception) {
			Overcharged.LOGGER.warn("Could not load enchanting balance config; using defaults.", exception);
			defaultSettings = DEFAULT_SETTINGS;
			ITEM_SETTINGS.clear();
			write();
		}
	}

	private static EnchantmentSettings readSettings(JsonObject json, EnchantmentSettings fallback) {
		if (json == null) {
			return fallback;
		}
		int maxEnchantments = json.has("max_enchantments") && json.get("max_enchantments").isJsonPrimitive()
			? Math.max(1, json.get("max_enchantments").getAsInt())
			: fallback.maxEnchantments();
		List<Integer> requirements = new ArrayList<>();
		if (json.has("level_requirements") && json.get("level_requirements").isJsonArray()) {
			for (JsonElement element : json.getAsJsonArray("level_requirements")) {
				if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
					requirements.add(Math.max(0, element.getAsInt()));
				}
			}
		}
		if (requirements.isEmpty()) {
			requirements = fallback.levelRequirements();
		}
		return new EnchantmentSettings(maxEnchantments, requirements);
	}

	private static void write() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			JsonObject root = new JsonObject();
			root.add("default", writeSettings(defaultSettings));
			JsonObject items = new JsonObject();
			ITEM_SETTINGS.forEach((id, settings) -> items.add(id.toString(), writeSettings(settings)));
			root.add("items", items);
			JsonObject exampleItems = new JsonObject();
			exampleItems.add("minecraft:diamond_sword", writeSettings(new EnchantmentSettings(2, List.of(0, 8))));
			root.add("item_examples", exampleItems);
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException exception) {
			Overcharged.LOGGER.error("Could not write enchanting balance config.", exception);
		}
	}

	private static JsonObject writeSettings(EnchantmentSettings settings) {
		JsonObject json = new JsonObject();
		json.addProperty("max_enchantments", settings.maxEnchantments());
		JsonArray requirements = new JsonArray();
		for (int requirement : settings.levelRequirements()) {
			requirements.add(requirement);
		}
		json.add("level_requirements", requirements);
		return json;
	}

	public record EnchantmentSettings(int maxEnchantments, List<Integer> levelRequirements) {
		public EnchantmentSettings {
			maxEnchantments = Math.max(1, maxEnchantments);
			levelRequirements = List.copyOf(levelRequirements);
		}
	}
}
