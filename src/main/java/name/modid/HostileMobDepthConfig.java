package name.modid;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class HostileMobDepthConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
		.getConfigDir()
		.resolve("overcharged-hostile-depth.json");
	private static final ResourceLocation HEALTH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"depth_spawn_health"
	);
	private static final ResourceLocation DAMAGE_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"depth_spawn_damage"
	);
	private static final List<DepthSection> DEFAULT_SECTIONS = List.of(
		new DepthSection("deep", -64, 0, 2.5D, 1.75D, 1.75D),
		new DepthSection("middle", 1, 37, 1.75D, 1.25D, 1.25D),
		new DepthSection("shallow", 38, 63, 1.5D, 1.0D, 1.0D)
	);
	private static List<DepthSection> sections = DEFAULT_SECTIONS;
	private static boolean initialized;

	private HostileMobDepthConfig() {
	}

	public static void initialize() {
		if (initialized) {
			return;
		}
		if (Files.exists(CONFIG_PATH)) {
			load();
			writeConfig();
		} else {
			writeConfig();
		}
		initialized = true;
	}

	public static void apply(Mob mob) {
		if (mob.getType().getCategory() != MobCategory.MONSTER
			|| mob instanceof EnderApparitionEntity
			|| mob instanceof DripstoneLurkerEntity) {
			return;
		}
		DepthSection section = findSection(mob.blockPosition().getY());
		if (section == null) {
			return;
		}
		applyMultiplier(mob.getAttribute(Attributes.MAX_HEALTH), HEALTH_MODIFIER_ID, section.healthMultiplier());
		applyMultiplier(mob.getAttribute(Attributes.ATTACK_DAMAGE), DAMAGE_MODIFIER_ID, section.damageMultiplier());
		((DepthScaledMob) mob).overcharged$setExperienceMultiplier(section.experienceMultiplier());
		mob.setHealth(mob.getMaxHealth());
	}

	private static DepthSection findSection(int y) {
		for (DepthSection section : sections) {
			if (y >= section.minY() && y <= section.maxY()) {
				return section;
			}
		}
		return null;
	}

	private static void applyMultiplier(AttributeInstance attribute, ResourceLocation modifierId, double multiplier) {
		if (attribute == null) {
			return;
		}
		attribute.removeModifier(modifierId);
		if (multiplier != 1.0D) {
			attribute.addPermanentModifier(new AttributeModifier(
				modifierId,
				multiplier - 1.0D,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			));
		}
	}

	private static void load() {
		try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			sections = List.of(
				readSection(root, "deep", DEFAULT_SECTIONS.get(0)),
				readSection(root, "middle", DEFAULT_SECTIONS.get(1)),
				readSection(root, "shallow", DEFAULT_SECTIONS.get(2))
			);
		} catch (Exception exception) {
			Overcharged.LOGGER.warn("Could not load hostile mob depth config; using defaults.", exception);
			sections = DEFAULT_SECTIONS;
			writeConfig();
		}
	}

	private static DepthSection readSection(JsonObject root, String name, DepthSection defaults) {
		if (!root.has(name) || !root.get(name).isJsonObject()) {
			return defaults;
		}
		JsonObject json = root.getAsJsonObject(name);
		int minY = readInt(json, "min_y", defaults.minY());
		int maxY = Math.max(minY, readInt(json, "max_y", defaults.maxY()));
		double damageMultiplier = Math.max(0.0D, readDouble(json, "damage_multiplier", defaults.damageMultiplier()));
		double healthMultiplier = Math.max(0.0D, readDouble(json, "health_multiplier", defaults.healthMultiplier()));
		double experienceMultiplier = Math.max(0.0D, readDouble(json, "experience_multiplier", defaults.experienceMultiplier()));
		return new DepthSection(name, minY, maxY, damageMultiplier, healthMultiplier, experienceMultiplier);
	}

	private static int readInt(JsonObject json, String key, int fallback) {
		return json.has(key) && json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isNumber()
			? json.get(key).getAsInt()
			: fallback;
	}

	private static double readDouble(JsonObject json, String key, double fallback) {
		return json.has(key) && json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isNumber()
			? json.get(key).getAsDouble()
			: fallback;
	}

	private static void writeConfig() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			JsonObject root = new JsonObject();
			for (DepthSection section : sections) {
				JsonObject json = new JsonObject();
				json.addProperty("min_y", section.minY());
				json.addProperty("max_y", section.maxY());
				json.addProperty("damage_multiplier", section.damageMultiplier());
				json.addProperty("health_multiplier", section.healthMultiplier());
				json.addProperty("experience_multiplier", section.experienceMultiplier());
				root.add(section.name(), json);
			}
			try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
				GSON.toJson(root, writer);
			}
		} catch (IOException exception) {
			Overcharged.LOGGER.error("Could not write hostile mob depth config.", exception);
		}
	}

	private record DepthSection(
		String name,
		int minY,
		int maxY,
		double damageMultiplier,
		double healthMultiplier,
		double experienceMultiplier
	) {
	}
}
