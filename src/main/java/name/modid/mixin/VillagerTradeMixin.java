package name.modid.mixin;

import name.modid.VillagerTradeConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(Villager.class)
public abstract class VillagerTradeMixin {
	@Unique
	private static final String PROFESSION_LOCKED_TAG = "OverchargedProfessionLocked";
	@Unique
	private static final String OFFERS_INITIALIZED_TAG = "OverchargedOffersInitialized";
	@Unique
	private static final List<VillagerProfession> PROFESSIONS = List.of(
		VillagerProfession.ARMORER,
		VillagerProfession.BUTCHER,
		VillagerProfession.CARTOGRAPHER,
		VillagerProfession.CLERIC,
		VillagerProfession.FARMER,
		VillagerProfession.FISHERMAN,
		VillagerProfession.FLETCHER,
		VillagerProfession.LEATHERWORKER,
		VillagerProfession.LIBRARIAN,
		VillagerProfession.MASON,
		VillagerProfession.SHEPHERD,
		VillagerProfession.TOOLSMITH,
		VillagerProfession.WEAPONSMITH
	);
	@Unique
	private boolean overcharged$professionLocked;
	@Unique
	private boolean overcharged$offersInitialized;
	@Unique
	private boolean overcharged$settingProfession;

	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void assignSpawnProfession(
		ServerLevelAccessor level,
		DifficultyInstance difficulty,
		MobSpawnType spawnType,
		SpawnGroupData spawnGroupData,
		CallbackInfoReturnable<SpawnGroupData> callbackInfo
	) {
		overcharged$lockProfessionAndOffers();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void lockExistingVillagers(CallbackInfo callbackInfo) {
		Villager villager = (Villager) (Object) this;
		if (!villager.level().isClientSide) {
			overcharged$lockProfessionAndOffers();
		}
	}

	@Inject(method = "setVillagerData", at = @At("HEAD"), cancellable = true)
	private void preventProfessionChanges(VillagerData data, CallbackInfo callbackInfo) {
		if (!overcharged$professionLocked || overcharged$settingProfession) {
			return;
		}
		Villager villager = (Villager) (Object) this;
		VillagerData currentData = villager.getVillagerData();
		if (data.getProfession() != currentData.getProfession() || data.getLevel() != 1) {
			callbackInfo.cancel();
		}
	}

	@Inject(method = "canBreed", at = @At("HEAD"), cancellable = true)
	private void disableBreeding(CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(false);
	}

	@Inject(method = "canRestock", at = @At("HEAD"), cancellable = true)
	private void disableRestocking(CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(false);
	}

	@Inject(method = "shouldRestock", at = @At("HEAD"), cancellable = true)
	private void disableRestockChecks(CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(false);
	}

	@Inject(method = "restock", at = @At("HEAD"), cancellable = true)
	private void disableRestock(CallbackInfo callbackInfo) {
		callbackInfo.cancel();
	}

	@Inject(method = "rewardTradeXp", at = @At("HEAD"), cancellable = true)
	private void disableTradeExperience(MerchantOffer offer, CallbackInfo callbackInfo) {
		callbackInfo.cancel();
	}

	@Inject(method = "getVillagerXp", at = @At("HEAD"), cancellable = true)
	private void hideVillagerExperience(CallbackInfoReturnable<Integer> callbackInfo) {
		callbackInfo.setReturnValue(0);
	}

	@Inject(method = "setVillagerXp", at = @At("HEAD"), cancellable = true)
	private void preventVillagerExperience(int experience, CallbackInfo callbackInfo) {
		callbackInfo.cancel();
	}

	@Inject(method = "updateTrades", at = @At("HEAD"), cancellable = true)
	private void createConfiguredTrades(CallbackInfo callbackInfo) {
		Villager villager = (Villager) (Object) this;
		villager.setOffers(VillagerTradeConfig.createOffers(villager.getVillagerData().getProfession(), villager.getRandom()));
		callbackInfo.cancel();
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveTradeState(CompoundTag tag, CallbackInfo callbackInfo) {
		tag.putBoolean(PROFESSION_LOCKED_TAG, overcharged$professionLocked);
		tag.putBoolean(OFFERS_INITIALIZED_TAG, overcharged$offersInitialized);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadTradeState(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$professionLocked = tag.getBoolean(PROFESSION_LOCKED_TAG);
		overcharged$offersInitialized = tag.getBoolean(OFFERS_INITIALIZED_TAG);
	}

	@Unique
	private void overcharged$lockProfessionAndOffers() {
		Villager villager = (Villager) (Object) this;
		if (!overcharged$professionLocked) {
			VillagerData currentData = villager.getVillagerData();
			VillagerProfession profession = currentData.getProfession();
			if (profession == VillagerProfession.NONE || profession == VillagerProfession.NITWIT) {
				profession = PROFESSIONS.get(villager.getRandom().nextInt(PROFESSIONS.size()));
			}
			overcharged$settingProfession = true;
			villager.setVillagerData(new VillagerData(currentData.getType(), profession, 1));
			overcharged$settingProfession = false;
			overcharged$professionLocked = true;
		}
		if (!overcharged$offersInitialized) {
			villager.setOffers(VillagerTradeConfig.createOffers(villager.getVillagerData().getProfession(), villager.getRandom()));
			overcharged$offersInitialized = true;
		}
	}
}
