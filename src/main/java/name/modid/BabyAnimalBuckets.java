package name.modid;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.Map;

/** Registers baby-animal buckets and handles picking babies up with an empty bucket. */
public final class BabyAnimalBuckets {
	public static final Item GENERIC_BUCKET = register("baby_animal_bucket");
	public static final Item FOX_BUCKET = register("fox_bucket");
	public static final Item SHEEP_BUCKET = register("sheep_bucket");
	public static final Item PIG_BUCKET = register("pig_bucket");
	public static final Item WOLF_BUCKET = register("wolf_bucket");
	public static final Item CHICKEN_BUCKET = register("chicken_bucket");
	public static final Item COW_BUCKET = register("cow_bucket");

	private static final Map<EntityType<?>, Item> TEXTURED_BUCKETS = Map.of(
		EntityType.FOX, FOX_BUCKET,
		EntityType.SHEEP, SHEEP_BUCKET,
		EntityType.PIG, PIG_BUCKET,
		EntityType.WOLF, WOLF_BUCKET,
		EntityType.CHICKEN, CHICKEN_BUCKET,
		EntityType.COW, COW_BUCKET
	);

	private BabyAnimalBuckets() {
	}

	public static void initialize() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			ItemStack heldStack = player.getItemInHand(hand);
			if (!heldStack.is(Items.BUCKET)
				|| !(entity instanceof Animal animal)
				|| !animal.isAlive()
				|| !animal.isBaby()
				|| animal.isPassenger()
				|| animal.isVehicle()) {
				return InteractionResult.PASS;
			}

			if (!level.isClientSide) {
				CompoundTag entityTag = new CompoundTag();
				if (!animal.saveAsPassenger(entityTag)) {
					return InteractionResult.FAIL;
				}
				// A released animal must receive a fresh UUID, just like vanilla bucketable mobs.
				entityTag.remove("UUID");
				entityTag.remove("Pos");
				entityTag.remove("Motion");
				entityTag.remove("Rotation");

				ItemStack filledBucket = new ItemStack(TEXTURED_BUCKETS.getOrDefault(animal.getType(), GENERIC_BUCKET));
				filledBucket.set(DataComponents.BUCKET_ENTITY_DATA, CustomData.of(entityTag));
				if (animal.hasCustomName()) {
					filledBucket.set(DataComponents.CUSTOM_NAME, animal.getCustomName());
				}

				animal.playSound(SoundEvents.BUCKET_FILL_FISH, 1.0F, 1.0F);
				player.setItemInHand(hand, ItemUtils.createFilledResult(heldStack, player, filledBucket, false));
				if (player instanceof ServerPlayer serverPlayer) {
					CriteriaTriggers.FILLED_BUCKET.trigger(serverPlayer, filledBucket);
				}
				animal.discard();
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		});
	}

	private static Item register(String path) {
		return Registry.register(
			BuiltInRegistries.ITEM,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, path),
			new BabyAnimalBucketItem(new Item.Properties().stacksTo(1))
		);
	}
}
