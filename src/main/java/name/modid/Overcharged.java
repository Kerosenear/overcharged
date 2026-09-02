package name.modid;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.data.worldgen.placement.MiscOverworldPlacements;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.CryingObsidianBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.levelgen.Heightmap;
import name.modid.mixin.AbstractArrowPierceAccessor;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ThreadLocalRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Overcharged implements ModInitializer {
	public static final String MOD_ID = "overcharged";
	private static final int ENCROACHING_DARKNESS_DELAY_TICKS = 100;
	private static final int ENCROACHING_DARKNESS_NIGHT_BRIGHTNESS = 4;
	private static final Map<UUID, Integer> DARKNESS_TICKS = new HashMap<>();
	private static final Set<Item> HANDHELD_DYNAMIC_LIGHT_ITEMS = Set.of(
		Items.BLAZE_POWDER,
		Items.BLAZE_ROD,
		Items.FIRE_CHARGE,
		Items.GLOW_BERRIES,
		Items.GLOW_INK_SAC,
		Items.GLOWSTONE_DUST,
		Items.LAVA_BUCKET,
		Items.NETHER_STAR,
		Items.PRISMARINE_CRYSTALS,
		Items.SPECTRAL_ARROW
	);
	public static final Item OVERCHARGED_ENDER_PEARL = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overcharged_ender_pearl"),
		new OverchargedEnderpearlItem(new Item.Properties().stacksTo(100))
	);
	public static final Item GREAT_BOW = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "great_bow"),
		new GreatBowItem(new Item.Properties().durability(384))
	);
	public static final Item BLAZE_FISHING_ROD = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "blaze_fishing_rod"),
		new BlazeFishingRodItem(new Item.Properties().durability(64))
	);
	public static final Item ELDER_GREAT_BOW = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "elder_great_bow"),
		new GreatBowItem(new Item.Properties().durability(384))
	);
	public static final Item SIMPLE_ARROW = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "simple_arrow"),
		new SimpleArrowItem(new Item.Properties())
	);
	public static final Item TIPPED_SIMPLE_ARROW = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "tipped_simple_arrow"),
		new SimpleTippedArrowItem(new Item.Properties())
	);
	public static final Item QUIVER = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "quiver"),
		new QuiverItem(new Item.Properties().stacksTo(1))
	);
	public static final Item REFINED_PAPER = registerItem("refined_paper");
	public static final Item GREAT_BOOK = registerItem("great_book");
	public static final Item OVERVORLD_CHORUS_FRUIT = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overvorld_chorus_fruit"),
		new OvervorldChorusFruitItem(new Item.Properties().food(
			new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).alwaysEdible().build()
		))
	);
	public static final Item MERCHANT_CHARTER = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "merchant_charter"),
		new Item(new Item.Properties())
	);
	public static final Item SOMBER_CHARTER = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "somber_charter"),
		new SomberCharterItem(new Item.Properties())
	);
	public static final Item PERSONAL_PEARL = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "personal_pearl"),
		new PersonalPearlItem(new Item.Properties().stacksTo(1))
	);
	public static final EntityType<EnderApparitionEntity> ENDER_APPARITION = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ender_apparition"),
		EntityType.Builder.of(EnderApparitionEntity::new, MobCategory.MONSTER)
			.sized(1.5F, 2.75F)
			.clientTrackingRange(10)
			.build("ender_apparition")
	);
	public static final Item ENDER_APPARITION_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ender_apparition_spawn_egg"),
		new SpawnEggItem(ENDER_APPARITION, 0x17111F, 0x7A38B8, new Item.Properties())
	);
	public static final EntityType<DripstoneLurkerEntity> DRIPSTONE_LURKER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "dripstone_lurker"),
		EntityType.Builder.of(DripstoneLurkerEntity::new, MobCategory.MONSTER)
			.sized(1.3F, 2.25F)
			.clientTrackingRange(10)
			.build("dripstone_lurker")
	);
	public static final Item DRIPSTONE_LURKER_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "dripstone_lurker_spawn_egg"),
		new SpawnEggItem(DRIPSTONE_LURKER, 0x4C2E28, 0xA97A66, new Item.Properties())
	);
	public static final EntityType<OverchargedGolemEntity> OVERCHARGED_GOLEM = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overcharged_golem"),
		EntityType.Builder.of(OverchargedGolemEntity::new, MobCategory.MONSTER)
			.sized(1.9F, 3.0F)
			.clientTrackingRange(10)
			.build("overcharged_golem")
	);
	public static final Item OVERCHARGED_GOLEM_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overcharged_golem_spawn_egg"),
		new SpawnEggItem(OVERCHARGED_GOLEM, 0x3D342D, 0xFF9C14, new Item.Properties())
	);
	public static final EntityType<EtherealArcherEntity> ETHEREAL_ARCHER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ethereal_archer"),
		EntityType.Builder.of(EtherealArcherEntity::new, MobCategory.MONSTER)
			.sized(1.5F, 2.8F)
			.clientTrackingRange(10)
			.build("ethereal_archer")
	);
	public static final Item ETHEREAL_ARCHER_SPAWN_EGG = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ethereal_archer_spawn_egg"),
		new SpawnEggItem(ETHEREAL_ARCHER, 0x22333D, 0xA8E8D8, new Item.Properties())
	);
	public static final Item PEARL_CHIP = registerItem("pearl_chip");
	public static final Item SHATTERED_PEARL = registerItem("shattered_pearl");
	public static final Item NIGHTFALL = registerItem("nightfall");
	public static final Item TRAPPED_GLEAM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "trapped_gleam"),
		new Item(new Item.Properties())
	);
	public static final Item REDSTONE_DUST = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "redstone_dust"),
		new Item(new Item.Properties())
	);
	public static final Item EYE_OF_THE_STORM = registerItem("eye_of_the_storm");
	public static final Item INFUSED_WATER_BOTTLE = registerItem("infused_water_bottle");
	public static final Item BOTTLE_OF_SLUDGE = registerItem("bottle_of_sludge");
	public static final Item POTION_VIAL = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_vial"),
		new PotionVialItem(new Item.Properties().stacksTo(16))
	);
	public static final Item SWIFTNESS_POTION_VIAL = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "swiftness_potion_vial"),
		new PotionVialItem(new Item.Properties().stacksTo(16))
	);
	public static final Item REFILLABLE_REGENERATION_POTION = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "refillable_regeneration_potion"),
		new RefillablePotionItem(new Item.Properties().stacksTo(1))
	);
	public static final Item EMPTY_REFILLABLE_POTION_BOTTLE = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "empty_refillable_potion_bottle"),
		new Item(new Item.Properties().stacksTo(1))
	);
	public static final Item PURE_GOLD_INGOT = registerItem("pure_gold_ingot");
	public static final Item BRONZE_IDOL = registerItem("bronze_idol");
	public static final Item SILVER_NECKLACE = registerItem("silver_necklace");
	public static final Item GOLD_CHALICE = registerItem("gold_chalice");
	public static final Item IRON_HELMET_PART = registerItem("iron_helmet_part");
	public static final Item IRON_CHESTPLATE_PART = registerItem("iron_chestplate_part");
	public static final Item IRON_LEGGINGS_PART = registerItem("iron_leggings_part");
	public static final Item IRON_BOOTS_PART = registerItem("iron_boots_part");
	public static final Item STEEL_STRIKER = registerItem("steel_striker");
	public static final Item FLINT_AND_STICK = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "flint_and_stick"),
		new FlintAndStickItem(new Item.Properties())
	);
	public static final Item INFUSED_POWDER = registerItem("infused_powder");
	public static final Item OVERCHARGED_COIL = registerItem("overcharged_coil");
	public static final Item HEAVY_SHIELD = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "heavy_shield"),
		new HeavyShieldItem(new Item.Properties().durability(1008))
	);
	public static final Item BUCKLER = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "buckler"),
		new BucklerItem(new Item.Properties().durability(336))
	);
	public static final Holder<MobEffect> KINDNESS_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "kindness"),
		new KindnessEffect()
	);
	public static final Holder<MobEffect> LOW_ARMOR_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "low_armor"),
		new LowArmorEffect()
	);
	public static final Holder<MobEffect> SATIATION_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "satiation"),
		new SatiationEffect()
	);
	public static final Holder<MobEffect> EMPTY_STOMACH_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "empty_stomach"),
		new EmptyStomachEffect()
	);
	public static final Holder<MobEffect> ILLUMINATION_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "illumination"),
		new IlluminationEffect()
	);
	public static final Holder<MobEffect> ENCROACHING_DARKNESS_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "encroaching_darkness"),
		new EncroachingDarknessEffect()
	);
	public static final Holder<MobEffect> PRIMORDIAN_HEAT_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "primordian_heat"),
		new PrimordianHeatEffect()
	);
	public static final Holder<MobEffect> DESOLATION_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "desolation"),
		new DesolationEffect()
	);
	public static final Holder<MobEffect> ON_A_BRINK_EFFECT = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "on_a_brink"),
		new OnABrinkEffect()
	);
	public static final Holder<Potion> POTION_OF_KINDNESS = Registry.registerForHolder(
		BuiltInRegistries.POTION,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_of_kindness"),
		new Potion("kindness", new MobEffectInstance(KINDNESS_EFFECT, 1))
	);
	public static final Holder<Potion> POTION_OF_WITHER = Registry.registerForHolder(
		BuiltInRegistries.POTION,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_of_wither"),
		new Potion("wither", new MobEffectInstance(MobEffects.WITHER, 20 * 5))
	);
	public static final Holder<Potion> POTION_OF_WIND = Registry.registerForHolder(
		BuiltInRegistries.POTION,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_of_wind"),
		new Potion("wind")
	);
	public static final Block ROSE_OF_LAPIS = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "rose_of_lapis"),
		new FlowerBlock(MobEffects.LUCK, 5.0F, BlockBehaviour.Properties.ofFullCopy(Blocks.CORNFLOWER))
	);
	public static final Item ROSE_OF_LAPIS_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "rose_of_lapis"),
		new BlockItem(ROSE_OF_LAPIS, new Item.Properties())
	);
	public static final Block ECLOGITE = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "eclogite"),
		new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).requiresCorrectToolForDrops())
	);
	public static final Item ECLOGITE_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "eclogite"),
		new BlockItem(ECLOGITE, new Item.Properties())
	);
	public static final Block INFUSED_BEDROCK = registerEclogiteBlock("infused_bedrock", new InfusedBedrockBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BEDROCK)));
	public static final Block NETHER_CRYSTAL = registerEclogiteBlock("nether_crystal",
		new NetherCrystalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BEDROCK).noLootTable()));
	public static final Block ANCIENT_MUD = registerEclogiteBlock("ancient_mud",
		new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.PACKED_MUD).friction(AncientMud.FRICTION)));
	public static final BlockEntityType<NetherCrystalBlockEntity> NETHER_CRYSTAL_BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(MOD_ID,"nether_crystal"),
		BlockEntityType.Builder.of(NetherCrystalBlockEntity::new,NETHER_CRYSTAL).build(null));
	public static final Block NETHER_PISTON = registerEclogiteBlock("nether_piston",
		new NetherPistonBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_BRICKS).strength(1.5f,6f)
			.requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> s.getValue(NetherPistonBlock.READY) ? 13 : 0)));
	public static final BlockEntityType<NetherPistonBlockEntity> NETHER_PISTON_BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath(MOD_ID,"nether_piston"),
		BlockEntityType.Builder.of(NetherPistonBlockEntity::new,NETHER_PISTON).build(null));
	public static final Block VOLCANO_NETHER_PORTAL = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "volcano_nether_portal"),
		new VolcanoNetherPortalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_PORTAL).noLootTable())
	);
	public static final Block HOME_PORTAL = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "home_portal"),
		new HomePortalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_PORTAL).noLootTable())
	);
	public static final Block ENDER_SEAL_BLOCK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ender_seal"),
		new EnderSealBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE).noCollission())
	);
	public static final Item ENDER_SEAL = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ender_seal"),
		new BlockItem(ENDER_SEAL_BLOCK, new Item.Properties().stacksTo(16))
	);
	public static final Block POTION_TRAP_BLOCK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_trap"),
		new PotionTrapBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE).noCollission().strength(0.1F))
	);
	public static final Block POWDER_EXTRACTOR = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "extractor"),
		new PowderExtractorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().strength(3.5F).requiresCorrectToolForDrops())
	);
	public static final Item POWDER_EXTRACTOR_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "extractor"),
		new BlockItem(POWDER_EXTRACTOR, new Item.Properties())
	);
	public static final BlockEntityType<PowderExtractorBlockEntity> POWDER_EXTRACTOR_BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "extractor"),
		BlockEntityType.Builder.of(PowderExtractorBlockEntity::new, POWDER_EXTRACTOR).build(null)
	);
	public static final MenuType<PowderExtractorMenu> POWDER_EXTRACTOR_MENU = Registry.register(
		BuiltInRegistries.MENU,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "extractor"),
		new MenuType<>(PowderExtractorMenu::new, FeatureFlags.VANILLA_SET)
	);
	public static final Item POTION_TRAP = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_trap"),
		new BlockItem(POTION_TRAP_BLOCK, new Item.Properties().stacksTo(6))
	);
	public static final BlockEntityType<PotionTrapBlockEntity> POTION_TRAP_BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_trap"),
		BlockEntityType.Builder.of(PotionTrapBlockEntity::new, POTION_TRAP_BLOCK).build(null)
	);
	public static final RecipeSerializer<PotionTrapRecipe> POTION_TRAP_RECIPE_SERIALIZER = Registry.register(
		BuiltInRegistries.RECIPE_SERIALIZER,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "potion_trap"),
		new SimpleCraftingRecipeSerializer<>(PotionTrapRecipe::new)
	);
	public static final RecipeSerializer<ShatteredPearlRecipe> SHATTERED_PEARL_RECIPE_SERIALIZER = Registry.register(
		BuiltInRegistries.RECIPE_SERIALIZER,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "shattered_pearl"),
		new SimpleCraftingRecipeSerializer<>(ShatteredPearlRecipe::new)
	);
	public static final RecipeSerializer<SimpleTippedArrowRecipe> SIMPLE_TIPPED_ARROW_RECIPE_SERIALIZER = Registry.register(
		BuiltInRegistries.RECIPE_SERIALIZER,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "simple_tipped_arrow"),
		new SimpleCraftingRecipeSerializer<>(SimpleTippedArrowRecipe::new)
	);
	public static final MenuType<QuiverMenu> QUIVER_MENU = Registry.register(
		BuiltInRegistries.MENU,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "quiver"),
		new MenuType<>(QuiverMenu::new, FeatureFlags.VANILLA_SET)
	);
	public static final MenuType<WeaponArrowSelectorMenu> WEAPON_ARROW_SELECTOR_MENU = Registry.register(
		BuiltInRegistries.MENU,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "weapon_arrow_selector"),
		new MenuType<>(WeaponArrowSelectorMenu::new, FeatureFlags.VANILLA_SET)
	);
	public static final Block TOUGH_BASALT = registerEclogiteBlock("tough_basalt", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).requiresCorrectToolForDrops()));
	public static final Block PURE_GOLD_BLOCK = registerEclogiteBlock("pure_gold_block", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK).requiresCorrectToolForDrops()));
	public static final Block COBBLED_ECLOGITE = registerEclogiteBlock("cobbled_eclogite", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLED_DEEPSLATE).requiresCorrectToolForDrops()));
	public static final Block POLISHED_ECLOGITE = registerEclogiteBlock("polished_eclogite", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.POLISHED_DEEPSLATE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_BRICKS = registerEclogiteBlock("eclogite_bricks", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_BRICKS).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_TILES = registerEclogiteBlock("eclogite_tiles", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_TILES).requiresCorrectToolForDrops()));
	public static final Block COBBLED_ECLOGITE_STAIRS = registerEclogiteBlock("cobbled_eclogite_stairs", new StairBlock(COBBLED_ECLOGITE.defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(COBBLED_ECLOGITE)));
	public static final Block COBBLED_ECLOGITE_SLAB = registerEclogiteBlock("cobbled_eclogite_slab", new SlabBlock(BlockBehaviour.Properties.ofFullCopy(COBBLED_ECLOGITE)));
	public static final Block COBBLED_ECLOGITE_WALL = registerEclogiteBlock("cobbled_eclogite_wall", new WallBlock(BlockBehaviour.Properties.ofFullCopy(COBBLED_ECLOGITE)));
	public static final Block POLISHED_ECLOGITE_STAIRS = registerEclogiteBlock("polished_eclogite_stairs", new StairBlock(POLISHED_ECLOGITE.defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(POLISHED_ECLOGITE)));
	public static final Block POLISHED_ECLOGITE_SLAB = registerEclogiteBlock("polished_eclogite_slab", new SlabBlock(BlockBehaviour.Properties.ofFullCopy(POLISHED_ECLOGITE)));
	public static final Block POLISHED_ECLOGITE_WALL = registerEclogiteBlock("polished_eclogite_wall", new WallBlock(BlockBehaviour.Properties.ofFullCopy(POLISHED_ECLOGITE)));
	public static final Block ECLOGITE_BRICK_STAIRS = registerEclogiteBlock("eclogite_brick_stairs", new StairBlock(ECLOGITE_BRICKS.defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(ECLOGITE_BRICKS)));
	public static final Block ECLOGITE_BRICK_SLAB = registerEclogiteBlock("eclogite_brick_slab", new SlabBlock(BlockBehaviour.Properties.ofFullCopy(ECLOGITE_BRICKS)));
	public static final Block ECLOGITE_BRICK_WALL = registerEclogiteBlock("eclogite_brick_wall", new WallBlock(BlockBehaviour.Properties.ofFullCopy(ECLOGITE_BRICKS)));
	public static final Block ECLOGITE_TILE_STAIRS = registerEclogiteBlock("eclogite_tile_stairs", new StairBlock(ECLOGITE_TILES.defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(ECLOGITE_TILES)));
	public static final Block ECLOGITE_TILE_SLAB = registerEclogiteBlock("eclogite_tile_slab", new SlabBlock(BlockBehaviour.Properties.ofFullCopy(ECLOGITE_TILES)));
	public static final Block ECLOGITE_TILE_WALL = registerEclogiteBlock("eclogite_tile_wall", new WallBlock(BlockBehaviour.Properties.ofFullCopy(ECLOGITE_TILES)));
	public static final Block ECLOGITE_IRON_ORE = registerEclogiteBlock("eclogite_iron_ore", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_GOLD_ORE = registerEclogiteBlock("eclogite_gold_ore", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_GOLD_ORE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_REDSTONE_ORE = registerEclogiteBlock("eclogite_redstone_ore", new RedStoneOreBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_REDSTONE_ORE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_LAPIS_ORE = registerEclogiteBlock("eclogite_lapis_ore", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_LAPIS_ORE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_DIAMOND_ORE = registerEclogiteBlock("eclogite_diamond_ore", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE).requiresCorrectToolForDrops()));
	public static final Block ECLOGITE_EMERALD_ORE = registerEclogiteBlock("eclogite_emerald_ore", new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_EMERALD_ORE).requiresCorrectToolForDrops()));
	public static final Block LAPIS_MARK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "lapis_mark"),
		new LapisMarkBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLOW_LICHEN))
	);
	public static final Item LAPIS_MARK_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "marking_lapis"),
		new MarkingLapisItem(LAPIS_MARK, new Item.Properties())
	);
	public static final Block COPYCAT_DUST_BLOCK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "copycat_dust_block"),
		new CopycatDustBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT).noOcclusion().noLootTable())
	);
	public static final Item COPYCAT_DUST_BLOCK_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "copycat_dust_block"),
		new CopycatDustBlockItem(COPYCAT_DUST_BLOCK, new Item.Properties().stacksTo(128))
	);
	public static final BlockEntityType<CopycatDustBlockEntity> COPYCAT_DUST_BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "copycat_dust_block"),
		BlockEntityType.Builder.of(CopycatDustBlockEntity::new, COPYCAT_DUST_BLOCK).build(null)
	);
	public static final Block BASIC_BREWING_STAND = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "basic_brewing_stand"),
		new BasicBrewingStandBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BREWING_STAND))
	);
	public static final Item BASIC_BREWING_STAND_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "basic_brewing_stand"),
		new BlockItem(BASIC_BREWING_STAND, new Item.Properties())
	);
	public static final Block OVERCHARGED_FURNACE = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overcharged_furnace"),
		new OverchargedFurnaceBlock(
			BlockBehaviour.Properties.of()
				.requiresCorrectToolForDrops()
				.strength(3.5F)
				.lightLevel(state -> state.getValue(AbstractFurnaceBlock.LIT) ? 13 : 0)
		)
	);
	public static final Item OVERCHARGED_FURNACE_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "overcharged_furnace"),
		new BlockItem(OVERCHARGED_FURNACE, new Item.Properties())
	);
	public static final Block IRON_LIGHTNING_ROD = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "iron_lightning_rod"),
		new LightningRodBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LIGHTNING_ROD))
	);
	public static final Item IRON_LIGHTNING_ROD_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "iron_lightning_rod"),
		new BlockItem(IRON_LIGHTNING_ROD, new Item.Properties())
	);
	public static final Block GOLD_LIGHTNING_ROD = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "gold_lightning_rod"),
		new LightningRodBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LIGHTNING_ROD))
	);
	public static final Item GOLD_LIGHTNING_ROD_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "gold_lightning_rod"),
		new BlockItem(GOLD_LIGHTNING_ROD, new Item.Properties())
	);
	public static final Block UNSTABLE_ENCHANTING_TABLE = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "unstable_enchanting_table"),
		new EnchantingTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ENCHANTING_TABLE))
	);
	public static final Item UNSTABLE_ENCHANTING_TABLE_ITEM = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "unstable_enchanting_table"),
		new BlockItem(UNSTABLE_ENCHANTING_TABLE, new Item.Properties())
	);
	public static final FlowingFluid INFUSED_WATER = Registry.register(
		BuiltInRegistries.FLUID,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water"),
		new InfusedWaterFluid.Source()
	);
	public static final FlowingFluid FLOWING_INFUSED_WATER = Registry.register(
		BuiltInRegistries.FLUID,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "flowing_infused_water"),
		new InfusedWaterFluid.Flowing()
	);
	public static final Block INFUSED_WATER_BLOCK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water"),
		new LiquidBlock(INFUSED_WATER, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER))
	);
	public static final Item INFUSED_WATER_BUCKET = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water_bucket"),
		new BucketItem(INFUSED_WATER, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET))
	);
	public static final CauldronInteraction.InteractionMap INFUSED_WATER_CAULDRON_INTERACTIONS =
		CauldronInteraction.newInteractionMap("overcharged:infused_water");
	public static final CauldronInteraction.InteractionMap SLUDGE_CAULDRON_INTERACTIONS =
		CauldronInteraction.newInteractionMap("overcharged:sludge");
	public static final FlowingFluid SLUDGE = Registry.register(
		BuiltInRegistries.FLUID,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "sludge"),
		new SludgeFluid.Source()
	);
	public static final FlowingFluid FLOWING_SLUDGE = Registry.register(
		BuiltInRegistries.FLUID,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "flowing_sludge"),
		new SludgeFluid.Flowing()
	);
	public static final Block SLUDGE_BLOCK = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "sludge"),
		new LiquidBlock(SLUDGE, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER))
	);
	public static final Item SLUDGE_BUCKET = Registry.register(
		BuiltInRegistries.ITEM,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "bucket_of_sludge"),
		new BucketItem(SLUDGE, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET))
	);
	public static final Block SLUDGE_CAULDRON = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "sludge_cauldron"),
		new LayeredCauldronBlock(Biome.Precipitation.NONE, SLUDGE_CAULDRON_INTERACTIONS, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER_CAULDRON))
	);
	public static final SimpleParticleType INFUSED_WATER_SPARKLE = Registry.register(
		BuiltInRegistries.PARTICLE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water_sparkle"),
		FabricParticleTypes.simple()
	);
	public static final SimpleParticleType INFUSED_BEDROCK_DRIP_HANG = Registry.register(
		BuiltInRegistries.PARTICLE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_bedrock_drip_hang"),
		FabricParticleTypes.simple()
	);
	public static final SimpleParticleType INFUSED_BEDROCK_DRIP_FALL = Registry.register(
		BuiltInRegistries.PARTICLE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_bedrock_drip_fall"),
		FabricParticleTypes.simple()
	);
	public static final SimpleParticleType INFUSED_BEDROCK_DRIP_LAND = Registry.register(
		BuiltInRegistries.PARTICLE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_bedrock_drip_land"),
		FabricParticleTypes.simple()
	);
	public static final SoundEvent INFUSED_WATER_AMBIENT = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water_ambient"),
		SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water_ambient"))
	);
	public static final SoundEvent INJECTION_COMPLETE = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "injection_complete"),
		SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "injection_complete"))
	);
	public static final SoundEvent GREAT_BOW_SHOOT = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "great_bow"),
		SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "great_bow"))
	);
	public static final SoundEvent EXTRACTION = Registry.register(
		BuiltInRegistries.SOUND_EVENT,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "extraction"),
		SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, "extraction"))
	);
	public static final Block INFUSED_WATER_CAULDRON = Registry.register(
		BuiltInRegistries.BLOCK,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "infused_water_cauldron"),
		new InfusedWaterCauldronBlock(INFUSED_WATER_CAULDRON_INTERACTIONS, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER_CAULDRON))
	);
	public static final CreativeModeTab OVERCHARGED_TAB = Registry.register(
		BuiltInRegistries.CREATIVE_MODE_TAB,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, MOD_ID),
		CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
			.title(Component.translatable("itemGroup.overcharged"))
			.icon(() -> new ItemStack(OVERCHARGED_ENDER_PEARL))
			.displayItems((parameters, output) -> {
				output.accept(registeredBlockItem(NETHER_CRYSTAL));
				output.accept(registeredBlockItem(NETHER_PISTON));
				output.accept(registeredBlockItem(ANCIENT_MUD));
				var poisonousGrip = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(PoisonousGripEnchantment.KEY);
				var blessingOfBinding = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(BlessingOfBindingEnchantment.KEY);
				var firefly = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(FireflyEnchantment.KEY);
				var waterRanger = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(WaterRangerEnchantment.KEY);
				var fallenKing = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(FallenKingEnchantment.KEY);
				var berserker = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(BerserkerEnchantment.KEY);
				var adrenaline = parameters.holders()
					.lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(AdrenalineEnchantment.KEY);
				output.accept(OVERCHARGED_ENDER_PEARL);
				output.accept(GREAT_BOW);
				output.accept(REFINED_PAPER);
				output.accept(GREAT_BOOK);
				output.accept(PoisonousGripEnchantment.createBook(poisonousGrip, 1));
				output.accept(PoisonousGripEnchantment.createBook(poisonousGrip, 2));
				output.accept(BlessingOfBindingEnchantment.createBook(blessingOfBinding));
				output.accept(FireflyEnchantment.createBook(firefly));
				output.accept(WaterRangerEnchantment.createBook(waterRanger));
				output.accept(FallenKingEnchantment.createBook(fallenKing));
				output.accept(BerserkerEnchantment.createBook(berserker));
				output.accept(AdrenalineEnchantment.createBook(adrenaline));
				output.accept(PERSONAL_PEARL);
				output.accept(PEARL_CHIP);
				output.accept(SHATTERED_PEARL);
				output.accept(NIGHTFALL);
				output.accept(ENDER_SEAL);
				output.accept(POTION_TRAP);
				output.accept(POWDER_EXTRACTOR_ITEM);
				output.accept(MERCHANT_CHARTER);
				output.accept(SOMBER_CHARTER);
				output.accept(TRAPPED_GLEAM);
				output.accept(EYE_OF_THE_STORM);
				output.accept(PURE_GOLD_INGOT);
				output.accept(BRONZE_IDOL);
				output.accept(SILVER_NECKLACE);
				output.accept(GOLD_CHALICE);
				output.accept(REDSTONE_DUST);
				output.accept(INFUSED_WATER_BUCKET);
				output.accept(SLUDGE_BUCKET);
				output.accept(INFUSED_WATER_BOTTLE);
				output.accept(BOTTLE_OF_SLUDGE);
				output.accept(IRON_HELMET_PART);
				output.accept(IRON_CHESTPLATE_PART);
				output.accept(IRON_LEGGINGS_PART);
				output.accept(IRON_BOOTS_PART);
				output.accept(HEAVY_SHIELD);
				output.accept(BUCKLER);
				output.accept(ROSE_OF_LAPIS_ITEM);
				output.accept(ECLOGITE_ITEM);
				acceptEclogiteBlocks(output);
				output.accept(registeredBlockItem(PURE_GOLD_BLOCK));
				output.accept(LAPIS_MARK_ITEM);
				output.accept(COPYCAT_DUST_BLOCK_ITEM);
				output.accept(BASIC_BREWING_STAND_ITEM);
				output.accept(IRON_LIGHTNING_ROD_ITEM);
				output.accept(GOLD_LIGHTNING_ROD_ITEM);
				output.accept(UNSTABLE_ENCHANTING_TABLE_ITEM);
			})
			.build()
	);
	public static final Feature<NoneFeatureConfiguration> SMALL_LAVA_POOL = Registry.register(
		BuiltInRegistries.FEATURE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "small_lava_pool"),
		new SmallLavaPoolFeature()
	);
	public static final Feature<NoneFeatureConfiguration> CEILING_LANCE_CLUSTER = Registry.register(
		BuiltInRegistries.FEATURE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "ceiling_lance_cluster"),
		new CeilingLanceFeature()
	);
	public static final StructureType<LostCrucibleStructure> LOST_CRUCIBLE_STRUCTURE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "lost_crucible"),
		() -> LostCrucibleStructure.CODEC
	);
	public static final StructurePieceType LOST_CRUCIBLE_PIECE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "lost_crucible"),
		(StructurePieceType.StructureTemplateType) LostCruciblePiece::new
	);
	public static final StructureType<BedrockVolcanoStructure> BEDROCK_VOLCANO_STRUCTURE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "bedrock_volcano"),
		() -> BedrockVolcanoStructure.CODEC
	);
	public static final StructurePieceType BEDROCK_VOLCANO_PIECE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "bedrock_volcano"),
		(StructurePieceType.StructureTemplateType) BedrockVolcanoPiece::new
	);
	public static final StructureType<ObsidianBoxStructure> OBSIDIAN_BOX_STRUCTURE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "obsidian_box"),
		() -> ObsidianBoxStructure.CODEC
	);
	public static final StructurePieceType OBSIDIAN_BOX_PIECE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "obsidian_box"),
		(StructurePieceType.StructureTemplateType) ObsidianBoxPiece::new
	);
	public static final StructureType<NetherMegaStructure> NETHER_MEGA_STRUCTURE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "nether_megastructure"),
		() -> NetherMegaStructure.CODEC
	);
	public static final StructurePieceType NETHER_MEGA_PIECE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "nether_megastructure"),
		(StructurePieceType.StructureTemplateType) NetherMegaPiece::new
	);
	public static final StructureProcessorType<NetherMegaFacadeProtection> NETHER_MEGA_FACADE_PROCESSOR_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PROCESSOR,ResourceLocation.fromNamespaceAndPath(MOD_ID,"nether_mega_facade_protection"),() -> NetherMegaFacadeProtection.CODEC);
	public static final StructureProcessorType<NetherMegaCracks> NETHER_MEGA_CRACK_PROCESSOR_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PROCESSOR,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "nether_mega_cracks"),
		() -> NetherMegaCracks.CODEC
	);
	public static final StructureType<SurfaceStoneDepositStructure> SURFACE_STONE_DEPOSIT_STRUCTURE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_TYPE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "surface_stone_deposit"),
		() -> SurfaceStoneDepositStructure.CODEC
	);
	public static final StructurePieceType SURFACE_STONE_DEPOSIT_PIECE_TYPE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE,
		ResourceLocation.fromNamespaceAndPath(MOD_ID, "surface_stone_deposit"),
		(StructurePieceType.StructureTemplateType) SurfaceStoneDepositPiece::new
	);
	private static final ResourceKey<PlacedFeature> SMALL_LAVA_POOL_SURFACE = placedFeatureKey("small_lava_pool_surface");
	private static final ResourceKey<PlacedFeature> SMALL_LAVA_POOL_DESERT = placedFeatureKey("small_lava_pool_desert");
	private static final ResourceKey<PlacedFeature> NATURAL_LAVA_SPRING_MID = placedFeatureKey("natural_lava_spring_mid");
	private static final ResourceKey<PlacedFeature> SPARSE_REDSTONE_ORE = placedFeatureKey("sparse_redstone_ore");
	private static final ResourceKey<PlacedFeature> SPARSE_REDSTONE_ORE_LOWER = placedFeatureKey("sparse_redstone_ore_lower");
	private static final ResourceKey<PlacedFeature> NETHER_LAB_GLOWSTONE = placedFeatureKey("nether_lab_glowstone");
	private static final ResourceKey<PlacedFeature> CEILING_LANCE_CLUSTER_PLACED = placedFeatureKey("ceiling_lance_cluster");

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BabyAnimalBuckets.initialize();
		PayloadTypeRegistry.playS2C().register(BucklerWindSoundPayload.TYPE, BucklerWindSoundPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CopycatMarkerPayload.TYPE, CopycatMarkerPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EnderChestAvailabilityPayload.TYPE, EnderChestAvailabilityPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EnderChestCooldownPayload.TYPE, EnderChestCooldownPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HealthDebugPayload.TYPE, HealthDebugPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(DepositEnderChestPayload.TYPE, DepositEnderChestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(EnchantmentSelectionPayload.TYPE, EnchantmentSelectionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ValuableStoragePayload.TYPE, ValuableStoragePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
			DepositEnderChestPayload.TYPE,
			(payload, context) -> context.server().execute(() -> EnderChestStorage.depositCarriedItem(context.player()))
		);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
			EnchantmentSelectionPayload.TYPE,
			(payload, context) -> context.server().execute(() -> EnchantingTableActions.apply(
				context.player(), payload.containerId(), payload.enchantmentId()
			))
		);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
			ValuableStoragePayload.TYPE,
			(payload, context) -> context.server().execute(() -> ValuableStorage.handleInteraction(
				context.player(), payload.slot(), payload.withdraw(), payload.amount()
			))
		);
		FoodBalanceConfig.initialize();
		EnchantingBalanceConfig.initialize();
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof net.minecraft.world.entity.animal.horse.Horse) {
				entity.discard();
				return;
			}
			if (entity instanceof net.minecraft.world.entity.LightningBolt lightningBolt) {
				MegaLightningRod.attractAndTrackLightningBolt(lightningBolt, level);
			}
			if (entity instanceof AbstractArrow arrow && arrow.getOwner() instanceof ServerPlayer) {
				PlayerArrowHolder arrowHolder = (PlayerArrowHolder) arrow;
				if (arrow.getWeaponItem().is(Items.BOW) && !arrowHolder.overcharged$isBowAdjusted()) {
					arrow.setBaseDamage(arrow.getBaseDamage() / 2.0D);
					arrowHolder.overcharged$setBowAdjusted(true);
				} else if (arrow.getWeaponItem().getItem() instanceof GreatBowItem && !arrowHolder.overcharged$isGreatBowArrow()) {
					arrow.setBaseDamage(arrow.getBaseDamage() * 2.0D);
					((AbstractArrowPierceAccessor) arrow).overcharged$setPierceLevel(Byte.MAX_VALUE);
					arrowHolder.overcharged$setGreatBowArrow(true);
				}
			}
		});
		HostileMobDepthConfig.initialize();
		VillagerTradeConfig.initialize();
		FeatherLoot.initialize();
		FabricDefaultAttributeRegistry.register(ENDER_APPARITION, EnderApparitionEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(DRIPSTONE_LURKER, DripstoneLurkerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(OVERCHARGED_GOLEM, OverchargedGolemEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ETHEREAL_ARCHER, EtherealArcherEntity.createAttributes());
		SpawnPlacements.register(
			ENDER_APPARITION,
			SpawnPlacementTypes.ON_GROUND,
			Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			EnderApparitionEntity::checkEnderApparitionSpawnRules
		);
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, ENDER_APPARITION, 8, 1, 1);
		SpawnPlacements.register(
			DRIPSTONE_LURKER,
			SpawnPlacementTypes.ON_GROUND,
			Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			DripstoneLurkerEntity::checkDripstoneLurkerSpawnRules
		);
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, DRIPSTONE_LURKER, 180, 1, 3);
		BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(MOD_ID, "temporary_nether_spawn_exclusions"))
			.add(ModificationPhase.REMOVALS, BiomeSelectors.foundInTheNether(), context ->
				context.getSpawnSettings().removeSpawns((category, spawn) -> NetherMobSpawns.disabled(spawn.type)));
		BiomeModifications.addFeature(
			BiomeSelectors.foundInTheNether(),
			GenerationStep.Decoration.UNDERGROUND_ORES,
			NETHER_LAB_GLOWSTONE
		);
		BiomeModifications.addFeature(
			BiomeSelectors.foundInTheNether(),
			GenerationStep.Decoration.UNDERGROUND_DECORATION,
			CEILING_LANCE_CLUSTER_PLACED
		);
		BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(MOD_ID, "remove_coal_ore_generation"))
			.add(ModificationPhase.REMOVALS, BiomeSelectors.all(), context -> {
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_COAL_UPPER);
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_COAL_LOWER);
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_COPPER);
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_COPPER_LARGE);
			});
		BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(MOD_ID, "reduce_redstone_ore_generation"))
			.add(ModificationPhase.REMOVALS, BiomeSelectors.foundInOverworld(), context -> {
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_REDSTONE);
				context.getGenerationSettings().removeFeature(GenerationStep.Decoration.UNDERGROUND_ORES, OrePlacements.ORE_REDSTONE_LOWER);
			})
			.add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInOverworld(), context -> {
				context.getGenerationSettings().addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, SPARSE_REDSTONE_ORE);
				context.getGenerationSettings().addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, SPARSE_REDSTONE_ORE_LOWER);
			});
		BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(MOD_ID, "replace_lava_lake_generation"))
			.add(ModificationPhase.REMOVALS, BiomeSelectors.foundInOverworld(), context -> {
				context.getGenerationSettings().removeFeature(MiscOverworldPlacements.LAKE_LAVA_SURFACE);
				context.getGenerationSettings().removeFeature(MiscOverworldPlacements.LAKE_LAVA_UNDERGROUND);
				context.getGenerationSettings().removeFeature(MiscOverworldPlacements.SPRING_LAVA);
				context.getGenerationSettings().removeFeature(MiscOverworldPlacements.SPRING_LAVA_FROZEN);
			})
			.add(ModificationPhase.ADDITIONS, BiomeSelectors.foundInOverworld(), context -> {
				context.getGenerationSettings().addFeature(GenerationStep.Decoration.LAKES, SMALL_LAVA_POOL_SURFACE);
				context.getGenerationSettings().addFeature(GenerationStep.Decoration.FLUID_SPRINGS, NATURAL_LAVA_SPRING_MID);
			});
		BiomeModifications.create(ResourceLocation.fromNamespaceAndPath(MOD_ID, "increase_desert_lava_pools"))
			.add(ModificationPhase.ADDITIONS, BiomeSelectors.includeByKey(Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS), context ->
				context.getGenerationSettings().addFeature(GenerationStep.Decoration.LAKES, SMALL_LAVA_POOL_DESERT));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.addAfter(Items.ENDER_PEARL, OVERCHARGED_ENDER_PEARL));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries ->
			entries.addAfter(Items.CHORUS_FRUIT, OVERVORLD_CHORUS_FRUIT));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries ->
			entries.addAfter(Items.POTION, net.minecraft.world.item.alchemy.PotionContents.createItemStack(POTION_VIAL, Potions.FIRE_RESISTANCE)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries ->
			entries.addAfter(Items.POTION, net.minecraft.world.item.alchemy.PotionContents.createItemStack(SWIFTNESS_POTION_VIAL, Potions.SWIFTNESS)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries ->
			entries.addAfter(Items.POTION, net.minecraft.world.item.alchemy.PotionContents.createItemStack(REFILLABLE_REGENERATION_POTION, Potions.REGENERATION)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries ->
			entries.addAfter(Items.SPLASH_POTION, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.SPLASH_POTION, POTION_OF_WIND)));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
			entries.accept(MERCHANT_CHARTER);
			entries.accept(SOMBER_CHARTER);
			entries.accept(TRAPPED_GLEAM);
			entries.accept(REDSTONE_DUST);
			entries.accept(EYE_OF_THE_STORM);
			entries.accept(INFUSED_WATER_BOTTLE);
			entries.accept(BOTTLE_OF_SLUDGE);
			entries.accept(PURE_GOLD_INGOT);
			entries.accept(BRONZE_IDOL);
			entries.accept(SILVER_NECKLACE);
			entries.accept(GOLD_CHALICE);
			entries.accept(IRON_HELMET_PART);
			entries.accept(IRON_CHESTPLATE_PART);
			entries.accept(IRON_LEGGINGS_PART);
			entries.accept(IRON_BOOTS_PART);
			entries.accept(STEEL_STRIKER);
			entries.accept(INFUSED_POWDER);
			entries.accept(OVERCHARGED_COIL);
			entries.accept(REFINED_PAPER);
			entries.accept(GREAT_BOOK);
			entries.accept(PEARL_CHIP);
			entries.accept(SHATTERED_PEARL);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
			entries.addAfter(OVERCHARGED_ENDER_PEARL, PERSONAL_PEARL);
			entries.addAfter(Items.FLINT_AND_STEEL, FLINT_AND_STICK);
			entries.addAfter(Items.FISHING_ROD, BLAZE_FISHING_ROD);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			entries.addAfter(Items.BOW, GREAT_BOW);
			entries.addAfter(GREAT_BOW, ELDER_GREAT_BOW);
			entries.addAfter(Items.ARROW, SIMPLE_ARROW);
			entries.addAfter(SIMPLE_ARROW, TIPPED_SIMPLE_ARROW);
			entries.addAfter(TIPPED_SIMPLE_ARROW, QUIVER);
			entries.accept(HEAVY_SHIELD);
			entries.accept(BUCKLER);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries ->
			entries.addAfter(Items.ENDERMAN_SPAWN_EGG, ENDER_APPARITION_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries ->
			entries.addAfter(ENDER_APPARITION_SPAWN_EGG, DRIPSTONE_LURKER_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries ->
			entries.addAfter(DRIPSTONE_LURKER_SPAWN_EGG, OVERCHARGED_GOLEM_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(entries ->
			entries.addAfter(OVERCHARGED_GOLEM_SPAWN_EGG, ETHEREAL_ARCHER_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> entries.addAfter(Items.CORNFLOWER, ROSE_OF_LAPIS_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> {
			entries.accept(ECLOGITE_ITEM);
			entries.accept(registeredBlockItem(PURE_GOLD_BLOCK));
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(LAPIS_MARK_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(ENDER_SEAL));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(POTION_TRAP));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(POWDER_EXTRACTOR_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(entries -> entries.accept(COPYCAT_DUST_BLOCK_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries ->
			entries.addAfter(Items.BREWING_STAND, BASIC_BREWING_STAND_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries ->
			entries.addAfter(Items.FURNACE, OVERCHARGED_FURNACE_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
			entries.accept(IRON_LIGHTNING_ROD_ITEM);
			entries.accept(GOLD_LIGHTNING_ROD_ITEM);
			entries.accept(UNSTABLE_ENCHANTING_TABLE_ITEM);
			entries.accept(INFUSED_WATER_BUCKET);
			entries.accept(SLUDGE_BUCKET);
		});
		CauldronInteraction.EMPTY.map().put(INFUSED_WATER_BUCKET, (state, level, pos, player, hand, stack) ->
			CauldronInteraction.emptyBucket(
				level,
				pos,
				player,
				hand,
				stack,
				INFUSED_WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3),
				SoundEvents.BUCKET_EMPTY
			)
		);
		CauldronInteraction.EMPTY.map().put(SLUDGE_BUCKET, (state, level, pos, player, hand, stack) ->
			CauldronInteraction.emptyBucket(
				level,
				pos,
				player,
				hand,
				stack,
				SLUDGE_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3),
				SoundEvents.BUCKET_EMPTY
			)
		);
		INFUSED_WATER_CAULDRON_INTERACTIONS.map().putAll(CauldronInteraction.WATER.map());
		INFUSED_WATER_CAULDRON_INTERACTIONS.map().put(Items.BUCKET, (state, level, pos, player, hand, stack) -> {
			return CauldronInteraction.fillBucket(
				state,
				level,
				pos,
				player,
				hand,
				stack,
				new ItemStack(SLUDGE_BUCKET),
				cauldronState -> cauldronState.getValue(LayeredCauldronBlock.LEVEL) == LayeredCauldronBlock.MAX_FILL_LEVEL,
				SoundEvents.BUCKET_FILL
			);
		});
		INFUSED_WATER_CAULDRON_INTERACTIONS.map().put(Items.GLASS_BOTTLE, (state, level, pos, player, hand, stack) ->
			fillCustomBottle(state, level, pos, player, hand, stack, BOTTLE_OF_SLUDGE)
		);
		INFUSED_WATER_CAULDRON_INTERACTIONS.map().put(INFUSED_WATER_BOTTLE, (state, level, pos, player, hand, stack) ->
			addCustomBottle(state, level, pos, player, hand, stack)
		);
		SLUDGE_CAULDRON_INTERACTIONS.map().putAll(CauldronInteraction.WATER.map());
		SLUDGE_CAULDRON_INTERACTIONS.map().put(Items.BUCKET, (state, level, pos, player, hand, stack) ->
			CauldronInteraction.fillBucket(
				state,
				level,
				pos,
				player,
				hand,
				stack,
				new ItemStack(SLUDGE_BUCKET),
				cauldronState -> cauldronState.getValue(LayeredCauldronBlock.LEVEL) == LayeredCauldronBlock.MAX_FILL_LEVEL,
				SoundEvents.BUCKET_FILL
			)
		);
		SLUDGE_CAULDRON_INTERACTIONS.map().put(Items.GLASS_BOTTLE, (state, level, pos, player, hand, stack) ->
			fillCustomBottle(state, level, pos, player, hand, stack, BOTTLE_OF_SLUDGE)
		);
		SLUDGE_CAULDRON_INTERACTIONS.map().put(BOTTLE_OF_SLUDGE, (state, level, pos, player, hand, stack) ->
			addCustomBottle(state, level, pos, player, hand, stack)
		);
		CauldronInteraction.EMPTY.map().put(INFUSED_WATER_BOTTLE, (state, level, pos, player, hand, stack) ->
			placeCustomBottle(level, pos, player, hand, stack, INFUSED_WATER_CAULDRON)
		);
		CauldronInteraction.EMPTY.map().put(BOTTLE_OF_SLUDGE, (state, level, pos, player, hand, stack) ->
			placeCustomBottle(level, pos, player, hand, stack, SLUDGE_CAULDRON)
		);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, damageSource, amount) -> {
			if (entity instanceof ServerPlayer player && amount > 0.0F && player.isUsingItem() && player.getUseItem().is(Items.SHIELD)) {
				player.getCooldowns().addCooldown(Items.SHIELD, 60);
			}
			return !(entity instanceof ServerPlayer player && amount == 5.0F && OverchargedPearlTracker.hasActivePearl(player));
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, damageSource, baseDamageTaken, damageTaken, blocked) -> {
			if (entity instanceof ServerPlayer player && damageTaken > 0.0F) {
				EnderChestStorage.applyStashDamageCooldown(player);
			}
			if (entity instanceof net.minecraft.world.entity.LivingEntity livingEntity
				&& damageSource.getEntity() instanceof ServerPlayer attacker
				&& !blocked) {
				NamedItemEffects.applyOmnicide(attacker, livingEntity, damageTaken);
				PoisonousGripEnchantment.apply(attacker, livingEntity);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
			if (entity instanceof ServerPlayer player) {
				removeInventoryItemsOnDeath(player);
			}
			if (entity instanceof net.minecraft.world.entity.Mob
				&& damageSource.getEntity() instanceof ServerPlayer player
				&& NamedItemEffects.isBloodsucker(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))) {
				player.heal(2.0F);
			}
		});
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			PlayerValuables oldValuables = (PlayerValuables) oldPlayer;
			PlayerValuables newValuables = (PlayerValuables) newPlayer;
			for (int slot = 0; slot < PlayerValuables.SLOT_COUNT; slot++) {
				newValuables.overcharged$setValuableCount(slot, oldValuables.overcharged$getValuableCount(slot));
			}
			MobEffectInstance desolation = oldPlayer.getEffect(DESOLATION_EFFECT);
			if (desolation != null) {
				newPlayer.addEffect(new MobEffectInstance(
					DESOLATION_EFFECT,
					desolation.getDuration(),
					desolation.getAmplifier(),
					desolation.isAmbient(),
					desolation.isVisible(),
					desolation.showIcon()
				));
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			SwampBarrier.relocateInitialSpawn(handler.player);
			giveStartingApple(handler.player);
			PlayerInventoryRows.enforce(handler.player);
			EnderChestStorage.sync(handler.player);
			CopycatMarkers.sync(handler.player);
			HealthDebug.sync(handler.player);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			net.minecraft.commands.Commands.literal("overcharged")
				.requires(source -> source.hasPermission(2))
				.then(net.minecraft.commands.Commands.literal("debug")
					.then(net.minecraft.commands.Commands.literal("health").executes(context -> {
						HealthDebug.toggle(context.getSource().getPlayerOrException());
						return 1;
					}))
					.then(net.minecraft.commands.Commands.literal("nightvision").executes(context -> {
						ServerPlayer player = context.getSource().getPlayerOrException();
						player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60 * 30, 0, false, false, true));
						player.sendSystemMessage(Component.literal("Night vision applied for 30 minutes"));
						return 1;
					}))
					.then(net.minecraft.commands.Commands.literal("keepinventory").executes(context -> {
						var server = context.getSource().getServer();
						server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
						context.getSource().sendSuccess(() -> Component.literal("keepInventory enabled"), false);
						return 1;
					}))
					.then(net.minecraft.commands.Commands.literal("desolation")
						.then(net.minecraft.commands.Commands.literal("apply").executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							player.addEffect(new MobEffectInstance(DESOLATION_EFFECT, 20 * 60 * 30, 0, false, true, true));
							return 1;
						}))
						.then(net.minecraft.commands.Commands.literal("clear").executes(context -> {
							context.getSource().getPlayerOrException().removeEffect(DESOLATION_EFFECT);
							return 1;
						}))
					)
				)
		));
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			CopycatMarkers.migrateLegacyCopycats(level, chunk);
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, position, state, blockEntity) -> {
			if (level instanceof net.minecraft.server.level.ServerLevel serverLevel
				&& CopycatMarkers.isCopycat(serverLevel, position)) {
				CopycatMarkers.remove(serverLevel, position);
				serverLevel.destroyBlock(position, false, player);
				return false;
			}
			return true;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			slowDaylightCycle(server);
			forceKeepInventory(server);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				PlayerInventoryRows.enforce(player);
				removeDisabledItems(player);
				CursedHeartMechanics.tick(player);
				updateOnABrinkEffect(player);
				updateLowArmorEffect(player);
				updateSatiationEffect(player);
				updateEmptyStomachEffect(player);
				updateIlluminationEffect(player);
				updateEncroachingDarknessEffect(player);
				updatePrimordianHeatEffect(player);
				SnowGolemSpawner.tick(player);
				ShieldMechanics.tick(player);
				BerserkerEnchantment.tick(player);
				LeatherArmorEffects.tick(player);
				MinecartControl.tick(player);
				updateWoodenSwordAttack(player);
				FoodSpecialEffects.tick(player);
				SwampBarrier.tick(player);
			}
			OverchargedPearlTracker.tick();
			BucklerAbility.tick(server);
			PersonalPearlTracker.tick(server);
			ModRecipeUnlocker.tick(server);
			InjectionManager.tick(server);
			PoisonManager.tick(server);
			MegaLightningRod.tick();
			FishingWakeManager.tick(server);
		});
		FabricBrewingRecipeRegistryBuilder.BUILD.register(builder ->
			builder.registerPotionRecipe(Potions.AWKWARD, Ingredient.of(TRAPPED_GLEAM), POTION_OF_KINDNESS));
		FabricBrewingRecipeRegistryBuilder.BUILD.register(builder ->
			builder.registerPotionRecipe(Potions.AWKWARD, Ingredient.of(Items.WITHER_ROSE), POTION_OF_WITHER));
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			BlockState state = level.getBlockState(hitResult.getBlockPos());
			ItemStack heldItem = player.getItemInHand(hand);
			if (!heldItem.is(Items.ROTTEN_FLESH)
				|| !state.is(Blocks.NETHER_WART)
				|| state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide) {
				growNetherWart(level, hitResult.getBlockPos());
				growNearbyNetherWarts(level, hitResult.getBlockPos());
				heldItem.consume(1, player);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack weapon = player.getItemInHand(hand);
			if (player.isShiftKeyDown()
				&& weapon.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
				&& QuiverManager.hasQuiver(player)) {
				if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
					WeaponArrowSelectorMenu.open(serverPlayer, hand);
				}
				return InteractionResultHolder.sidedSuccess(weapon, level.isClientSide);
			}
			ItemStack heldItem = player.getItemInHand(hand);
			if (!heldItem.is(Items.GLASS_BOTTLE)) {
				return InteractionResultHolder.pass(heldItem);
			}

			HitResult hitResult = player.pick(player.blockInteractionRange(), 1.0F, true);
			if (!(hitResult instanceof BlockHitResult blockHitResult)) {
				return InteractionResultHolder.pass(heldItem);
			}

			var fluidState = level.getFluidState(blockHitResult.getBlockPos());
			if (!fluidState.isSource()) {
				return InteractionResultHolder.pass(heldItem);
			}
			Fluid fluid = fluidState.getType();
			Item bottle = fluid == INFUSED_WATER ? INFUSED_WATER_BOTTLE : fluid == SLUDGE ? BOTTLE_OF_SLUDGE : null;
			if (bottle == null) {
				return InteractionResultHolder.pass(heldItem);
			}

			ItemStack filledBottle = ItemUtils.createFilledResult(heldItem, player, new ItemStack(bottle));
			return InteractionResultHolder.sidedSuccess(filledBottle, level.isClientSide);
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (!(entity instanceof Witch witch)
				|| !((WitchTrader) witch).overcharged$isTradingUnlocked()) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide) {
				((WitchTrader) witch).overcharged$openTrading(player);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		});
		LOGGER.info("Totems of Undying are disabled.");
	}

	private static void slowDaylightCycle(net.minecraft.server.MinecraftServer server) {
		if (server.overworld().getGameTime() % 3L != 0L) {
			return;
		}

		for (var level : server.getAllLevels()) {
			if (level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
				level.setDayTime(level.getDayTime() - 1L);
			}
		}
	}

	private static ItemInteractionResult fillCustomBottle(
		BlockState state,
		net.minecraft.world.level.Level level,
		net.minecraft.core.BlockPos pos,
		net.minecraft.world.entity.player.Player player,
		net.minecraft.world.InteractionHand hand,
		ItemStack stack,
		Item resultItem
	) {
		if (!level.isClientSide) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(resultItem)));
			LayeredCauldronBlock.lowerFillLevel(state, level, pos);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	private static ItemInteractionResult placeCustomBottle(
		net.minecraft.world.level.Level level,
		net.minecraft.core.BlockPos pos,
		net.minecraft.world.entity.player.Player player,
		net.minecraft.world.InteractionHand hand,
		ItemStack stack,
		Block cauldron
	) {
		if (!level.isClientSide) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
			level.setBlockAndUpdate(pos, cauldron.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	private static ItemInteractionResult addCustomBottle(
		BlockState state,
		net.minecraft.world.level.Level level,
		net.minecraft.core.BlockPos pos,
		net.minecraft.world.entity.player.Player player,
		net.minecraft.world.InteractionHand hand,
		ItemStack stack
	) {
		int currentLevel = state.getValue(LayeredCauldronBlock.LEVEL);
		if (currentLevel >= LayeredCauldronBlock.MAX_FILL_LEVEL) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
			level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, currentLevel + 1));
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	private static ResourceKey<PlacedFeature> placedFeatureKey(String path) {
		return ResourceKey.create(Registries.PLACED_FEATURE, ResourceLocation.fromNamespaceAndPath(MOD_ID, path));
	}

	private static void growNearbyNetherWarts(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos origin) {
		List<net.minecraft.core.BlockPos> candidates = new ArrayList<>();
		for (net.minecraft.core.BlockPos candidate : net.minecraft.core.BlockPos.betweenClosed(
			origin.offset(-2, -1, -2),
			origin.offset(2, 1, 2)
		)) {
			BlockState candidateState = level.getBlockState(candidate);
			if (!candidate.equals(origin)
				&& candidateState.is(Blocks.NETHER_WART)
				&& candidateState.getValue(NetherWartBlock.AGE) < NetherWartBlock.MAX_AGE) {
				candidates.add(candidate.immutable());
			}
		}

		int targetPlants = 2 + level.random.nextInt(3);
		for (int grownPlants = 0; grownPlants < targetPlants && !candidates.isEmpty(); grownPlants++) {
			int index = level.random.nextInt(candidates.size());
			growNetherWart(level, candidates.remove(index));
		}
	}

	private static void growNetherWart(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.NETHER_WART) || state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE) {
			return;
		}
		level.setBlock(pos, state.setValue(NetherWartBlock.AGE, state.getValue(NetherWartBlock.AGE) + 1), 3);
		level.levelEvent(1505, pos, 0);
	}

	private static Item registerItem(String path) {
		return Registry.register(
			BuiltInRegistries.ITEM,
			ResourceLocation.fromNamespaceAndPath(MOD_ID, path),
			new Item(new Item.Properties())
		);
	}

	private static Block registerEclogiteBlock(String path, Block block) {
		Block registeredBlock = Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath(MOD_ID, path), block);
		Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, path), new BlockItem(registeredBlock, new Item.Properties()));
		return registeredBlock;
	}

	private static void acceptEclogiteBlocks(CreativeModeTab.Output output) {
		output.accept(registeredBlockItem(INFUSED_BEDROCK));
		output.accept(registeredBlockItem(TOUGH_BASALT));
		output.accept(registeredBlockItem(COBBLED_ECLOGITE));
		output.accept(registeredBlockItem(POLISHED_ECLOGITE));
		output.accept(registeredBlockItem(ECLOGITE_BRICKS));
		output.accept(registeredBlockItem(ECLOGITE_TILES));
		output.accept(registeredBlockItem(COBBLED_ECLOGITE_STAIRS));
		output.accept(registeredBlockItem(COBBLED_ECLOGITE_SLAB));
		output.accept(registeredBlockItem(COBBLED_ECLOGITE_WALL));
		output.accept(registeredBlockItem(POLISHED_ECLOGITE_STAIRS));
		output.accept(registeredBlockItem(POLISHED_ECLOGITE_SLAB));
		output.accept(registeredBlockItem(POLISHED_ECLOGITE_WALL));
		output.accept(registeredBlockItem(ECLOGITE_BRICK_STAIRS));
		output.accept(registeredBlockItem(ECLOGITE_BRICK_SLAB));
		output.accept(registeredBlockItem(ECLOGITE_BRICK_WALL));
		output.accept(registeredBlockItem(ECLOGITE_TILE_STAIRS));
		output.accept(registeredBlockItem(ECLOGITE_TILE_SLAB));
		output.accept(registeredBlockItem(ECLOGITE_TILE_WALL));
		output.accept(registeredBlockItem(ECLOGITE_IRON_ORE));
		output.accept(registeredBlockItem(ECLOGITE_GOLD_ORE));
		output.accept(registeredBlockItem(ECLOGITE_REDSTONE_ORE));
		output.accept(registeredBlockItem(ECLOGITE_LAPIS_ORE));
		output.accept(registeredBlockItem(ECLOGITE_DIAMOND_ORE));
		output.accept(registeredBlockItem(ECLOGITE_EMERALD_ORE));
	}

	private static Item registeredBlockItem(Block block) {
		return BuiltInRegistries.ITEM.get(BuiltInRegistries.BLOCK.getKey(block));
	}

	private static void forceKeepInventory(net.minecraft.server.MinecraftServer server) {
		GameRules.BooleanValue keepInventory = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		if (!keepInventory.get()) {
			keepInventory.set(true, server);
		}
	}

	private static void giveStartingApple(ServerPlayer player) {
		PlayerFoodSlots foodSlots = (PlayerFoodSlots) player;
		if (foodSlots.overcharged$hasReceivedStartingApple()) {
			return;
		}
		ItemStack apple = new ItemStack(Items.APPLE);
		foodSlots.overcharged$addFood(apple, apple.get(DataComponents.FOOD));
		foodSlots.overcharged$setReceivedStartingApple(true);
	}

	private static void removeInventoryItemsOnDeath(ServerPlayer player) {
		int inventorySlots = Math.min(PlayerInventoryRows.ACTIVE_ITEM_SLOTS, player.getInventory().getContainerSize());
		List<Integer> occupiedSlots = new ArrayList<>();
		for (int slot = 0; slot < inventorySlots; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && !stack.is(Items.COMPASS) && !BlessingOfBindingEnchantment.protects(player, stack)) {
				occupiedSlots.add(slot);
			}
		}
		if (occupiedSlots.isEmpty()) {
			return;
		}

		Collections.shuffle(occupiedSlots, ThreadLocalRandom.current());
		int slotsToRemove = Math.max(1, (int) Math.ceil(occupiedSlots.size() * 0.15D));
		for (int index = 0; index < slotsToRemove; index++) {
			player.getInventory().setItem(occupiedSlots.get(index), ItemStack.EMPTY);
		}
		player.getInventory().setChanged();
	}

	private static void updateLowArmorEffect(ServerPlayer player) {
		if (player.isCreative()) {
			player.removeEffect(LOW_ARMOR_EFFECT);
			return;
		}
		int armorPieces = 0;
		for (ItemStack armorStack : player.getArmorSlots()) {
			if (armorStack.getItem() instanceof ArmorItem) {
				armorPieces++;
			}
		}

		int amplifier = switch (armorPieces) {
			case 0 -> 2;
			case 1 -> 1;
			case 2 -> 0;
			default -> -1;
		};
		MobEffectInstance currentEffect = player.getEffect(LOW_ARMOR_EFFECT);
		if (amplifier < 0) {
			if (currentEffect != null) {
				player.removeEffect(LOW_ARMOR_EFFECT);
			}
			return;
		}
		if (currentEffect == null || currentEffect.getAmplifier() != amplifier || currentEffect.isVisible()) {
			if (currentEffect != null) {
				player.removeEffect(LOW_ARMOR_EFFECT);
			}
			player.addEffect(new MobEffectInstance(
				LOW_ARMOR_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				amplifier,
				false,
				false,
				true
			));
		}
	}

	private static void updateSatiationEffect(ServerPlayer player) {
		if (player.hasEffect(ON_A_BRINK_EFFECT)) {
			player.removeEffect(SATIATION_EFFECT);
			return;
		}
		boolean fullyFed = ((PlayerFoodSlots) player).overcharged$getActiveFoodCount() == PlayerFoodSlots.SLOT_COUNT
			|| FoodSpecialEffects.grantsSatiation(player);
		MobEffectInstance currentEffect = player.getEffect(SATIATION_EFFECT);
		if (!fullyFed) {
			if (currentEffect != null) {
				player.removeEffect(SATIATION_EFFECT);
			}
			return;
		}
		if (currentEffect == null || currentEffect.isVisible()) {
			if (currentEffect != null) {
				player.removeEffect(SATIATION_EFFECT);
			}
			player.addEffect(new MobEffectInstance(
				SATIATION_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				0,
				false,
				false,
				true
			));
		}
	}

	private static void updateEmptyStomachEffect(ServerPlayer player) {
		if (player.isCreative()) {
			player.removeEffect(EMPTY_STOMACH_EFFECT);
			return;
		}
		if (player.hasEffect(ON_A_BRINK_EFFECT)) {
			player.removeEffect(EMPTY_STOMACH_EFFECT);
			return;
		}
		boolean hasNoFood = ((PlayerFoodSlots) player).overcharged$getActiveFoodCount() == 0;
		MobEffectInstance currentEffect = player.getEffect(EMPTY_STOMACH_EFFECT);
		if (!hasNoFood) {
			if (currentEffect != null) {
				player.removeEffect(EMPTY_STOMACH_EFFECT);
			}
			return;
		}
		if (currentEffect == null || currentEffect.isVisible()) {
			if (currentEffect != null) {
				player.removeEffect(EMPTY_STOMACH_EFFECT);
			}
			player.addEffect(new MobEffectInstance(
				EMPTY_STOMACH_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				0,
				false,
				false,
				true
			));
		}
	}

	private static void updateOnABrinkEffect(ServerPlayer player) {
		boolean shouldApply = CursedHeartMechanics.lockedHealth(player) >= CursedHeartMechanics.ON_A_BRINK_THRESHOLD;
		MobEffectInstance currentEffect = player.getEffect(ON_A_BRINK_EFFECT);
		if (!shouldApply) {
			if (currentEffect != null) {
				player.removeEffect(ON_A_BRINK_EFFECT);
			}
			return;
		}
		if (currentEffect == null || currentEffect.isVisible()) {
			if (currentEffect != null) {
				player.removeEffect(ON_A_BRINK_EFFECT);
			}
			player.addEffect(new MobEffectInstance(
				ON_A_BRINK_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				0,
				false,
				false,
				true
			));
		}
	}

	private static void updateIlluminationEffect(ServerPlayer player) {
		boolean wearsGoldenHelmet = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET);
		boolean wearsFireflyHelmet = FireflyEnchantment.isActive(player);
		int duration = wearsGoldenHelmet
			? MobEffectInstance.INFINITE_DURATION
			: FoodSpecialEffects.getLightFoodDuration(player);
		MobEffectInstance currentEffect = player.getEffect(ILLUMINATION_EFFECT);
		if (!wearsGoldenHelmet && !wearsFireflyHelmet && duration <= 0) {
			if (currentEffect != null) {
				player.removeEffect(ILLUMINATION_EFFECT);
			}
			return;
		}

		int illuminationDuration = wearsGoldenHelmet || wearsFireflyHelmet
			? MobEffectInstance.INFINITE_DURATION
			: duration;
		if (currentEffect == null || currentEffect.getDuration() != illuminationDuration || currentEffect.isVisible()) {
			if (currentEffect != null) {
				player.removeEffect(ILLUMINATION_EFFECT);
			}
			player.addEffect(new MobEffectInstance(
				ILLUMINATION_EFFECT,
				illuminationDuration,
				0,
				false,
				false,
				true
			));
		}
	}

	private static void updateEncroachingDarknessEffect(ServerPlayer player) {
		UUID playerId = player.getUUID();
		if (player.level().dimension() == net.minecraft.world.level.Level.NETHER
			|| player.isCreative()
			|| player.isSpectator()) {
			DARKNESS_TICKS.remove(playerId);
			player.removeEffect(ENCROACHING_DARKNESS_EFFECT);
			return;
		}
		boolean hasNightVision = player.hasEffect(MobEffects.NIGHT_VISION);
		int localBrightness = player.level().getMaxLocalRawBrightness(player.blockPosition());
		int requiredDarkness = player.level().isNight() ? ENCROACHING_DARKNESS_NIGHT_BRIGHTNESS : 0;
		boolean isInEncroachingDarkness = localBrightness <= requiredDarkness;
		if (hasNightVision || hasDynamicLightSource(player) || !isInEncroachingDarkness) {
			DARKNESS_TICKS.remove(playerId);
			player.removeEffect(ENCROACHING_DARKNESS_EFFECT);
			return;
		}

		int elapsedTicks = DARKNESS_TICKS.merge(playerId, 1, Integer::sum);
		if (elapsedTicks >= ENCROACHING_DARKNESS_DELAY_TICKS
			&& !player.hasEffect(ENCROACHING_DARKNESS_EFFECT)) {
			player.addEffect(new MobEffectInstance(
				ENCROACHING_DARKNESS_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				0,
				false,
				false,
				true
			));
		}
	}

	private static void updatePrimordianHeatEffect(ServerPlayer player) {
		if (player.level().dimension() != net.minecraft.world.level.Level.NETHER || player.isSpectator()) {
		removePrimordianHeatEffect(player);
			return;
		}

		int strength = PrimordianHeatEffect.strengthAt(player.getY());
		if (strength < 0) {
			removePrimordianHeatEffect(player);
			return;
		}

		MobEffectInstance currentEffect = player.getEffect(PRIMORDIAN_HEAT_EFFECT);
		if (currentEffect == null || currentEffect.getAmplifier() != strength
			|| currentEffect.getDuration() != MobEffectInstance.INFINITE_DURATION) {
			player.removeEffect(PRIMORDIAN_HEAT_EFFECT);
			player.addEffect(new MobEffectInstance(
				PRIMORDIAN_HEAT_EFFECT,
				MobEffectInstance.INFINITE_DURATION,
				strength,
				false,
				false,
				true
			));
		}
		player.setRemainingFireTicks(2);
		if (player.tickCount % 20 == 0) {
			player.hurt(player.damageSources().magic(), strength == 0 ? 0.3F : 5.0F);
		}
	}

	private static void removePrimordianHeatEffect(ServerPlayer player) {
		if (player.removeEffect(PRIMORDIAN_HEAT_EFFECT)) {
			player.clearFire();
		}
	}

	private static boolean hasDynamicLightSource(ServerPlayer player) {
		return FoodSpecialEffects.playerEmitsLight(player)
			|| player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)
			|| FireflyEnchantment.isActive(player)
			|| isDynamicLightItem(player.getMainHandItem())
			|| isDynamicLightItem(player.getOffhandItem());
	}

	private static boolean isDynamicLightItem(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (HANDHELD_DYNAMIC_LIGHT_ITEMS.contains(stack.getItem())) {
			return true;
		}
		return stack.getItem() instanceof BlockItem blockItem
			&& blockItem.getBlock().defaultBlockState().getLightEmission() > 0;
	}

	private static void removeDisabledItems(ServerPlayer player) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(Items.RABBIT_HIDE)) {
				player.getInventory().setItem(slot, stack.transmuteCopy(Items.LEATHER, stack.getCount()));
				continue;
			}
			if (isDisabledItem(stack)) {
				player.getInventory().setItem(slot, ItemStack.EMPTY);
			}
		}

		ItemStack carriedStack = player.containerMenu.getCarried();
		if (carriedStack.is(Items.RABBIT_HIDE)) {
			player.containerMenu.setCarried(carriedStack.transmuteCopy(Items.LEATHER, carriedStack.getCount()));
		} else if (isDisabledItem(carriedStack)) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
		}
	}

	private static boolean isDisabledItem(ItemStack stack) {
		return DisabledTools.isShovel(stack)
			|| DisabledTools.isBundle(stack)
			|| PotionRestrictions.isBlockedPotion(stack)
			|| stack.is(Items.TOTEM_OF_UNDYING)
			|| stack.is(Items.COAL)
			|| stack.is(Items.CHARCOAL)
			|| stack.is(Items.POWERED_RAIL)
			|| stack.is(Items.FURNACE_MINECART);
	}

	private static void updateWoodenSwordAttack(ServerPlayer player) {
		var attackDamage = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (attackDamage == null) {
			return;
		}

		var modifierId = ResourceLocation.fromNamespaceAndPath(MOD_ID, "wooden_sword_damage");
		ItemStack heldItem = player.getMainHandItem();
		boolean shouldApply = heldItem.is(Items.WOODEN_SWORD);
		double modifierAmount = NamedItemEffects.isTrainingSword(heldItem) ? -2.0D : 2.0D;
		boolean isApplied = attackDamage.getModifier(modifierId) != null;
		if ((!shouldApply || (isApplied && attackDamage.getModifier(modifierId).amount() != modifierAmount)) && isApplied) {
			attackDamage.removeModifier(modifierId);
			isApplied = false;
		}
		if (shouldApply && !isApplied) {
			attackDamage.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
				modifierId,
				modifierAmount,
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE
			));
		}
	}
}
