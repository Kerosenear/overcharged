package name.modid.mixin;

import name.modid.WitchTrader;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mixin(Witch.class)
public abstract class WitchTradingMixin implements WitchTrader, Merchant {
	@Unique
	private static final EntityDataAccessor<Boolean> OVERCHARGED_TRADING_UNLOCKED =
		SynchedEntityData.defineId(Witch.class, EntityDataSerializers.BOOLEAN);
	@Unique
	private Player overcharged$tradingPlayer;
	@Unique
	private MerchantOffers overcharged$offers;
	@Unique
	private int overcharged$tradingXp;

	@Inject(method = "defineSynchedData", at = @At("TAIL"))
	private void defineTradingState(SynchedEntityData.Builder builder, CallbackInfo callbackInfo) {
		builder.define(OVERCHARGED_TRADING_UNLOCKED, false);
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void acceptNearbyPotion(CallbackInfo callbackInfo) {
		Witch witch = overcharged$getWitch();
		if (witch.level().isClientSide) {
			return;
		}
		if (overcharged$isTradingUnlocked()) {
			witch.setTarget(null);
			return;
		}

		List<ItemEntity> potions = witch.level().getEntitiesOfClass(
			ItemEntity.class,
			witch.getBoundingBox().inflate(1.5D),
			itemEntity -> itemEntity.isAlive() && itemEntity.getItem().getItem() instanceof PotionItem
		);
		if (potions.isEmpty()) {
			return;
		}

		ItemEntity potionEntity = potions.getFirst();
		ItemStack potionStack = potionEntity.getItem();
		potionStack.shrink(1);
		if (potionStack.isEmpty()) {
			potionEntity.discard();
		} else {
			potionEntity.setItem(potionStack);
		}

		overcharged$setTradingUnlocked(true);
		witch.setTarget(null);
		witch.setPersistenceRequired();
		((ServerLevel) witch.level()).sendParticles(
			ParticleTypes.HAPPY_VILLAGER,
			witch.getX(),
			witch.getY() + 1.0D,
			witch.getZ(),
			15,
			0.5D,
			0.6D,
			0.5D,
			0.05D
		);
	}

	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void preventTraderAttack(net.minecraft.world.entity.LivingEntity target, float pullProgress, CallbackInfo callbackInfo) {
		if (overcharged$isTradingUnlocked()) {
			callbackInfo.cancel();
		}
	}

	@Override
	public boolean overcharged$isTradingUnlocked() {
		return overcharged$getWitch().getEntityData().get(OVERCHARGED_TRADING_UNLOCKED);
	}

	@Override
	public void overcharged$setTradingUnlocked(boolean unlocked) {
		overcharged$getWitch().getEntityData().set(OVERCHARGED_TRADING_UNLOCKED, unlocked);
	}

	@Override
	public void overcharged$openTrading(Player player) {
		setTradingPlayer(player);
		openTradingScreen(player, overcharged$getWitch().getDisplayName(), 5);
	}

	@Override
	public void setTradingPlayer(Player player) {
		overcharged$tradingPlayer = player;
	}

	@Override
	public Player getTradingPlayer() {
		return overcharged$tradingPlayer;
	}

	@Override
	public MerchantOffers getOffers() {
		if (overcharged$offers == null) {
			overcharged$offers = overcharged$createLibrarianOffers();
		}
		return overcharged$offers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		overcharged$offers = offers;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		overcharged$tradingXp += offer.getXp();
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return overcharged$tradingXp;
	}

	@Override
	public void overrideXp(int experience) {
		overcharged$tradingXp = experience;
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean isClientSide() {
		return overcharged$getWitch().level().isClientSide;
	}

	@Unique
	private MerchantOffers overcharged$createLibrarianOffers() {
		MerchantOffers offers = new MerchantOffers();
		var tradesByLevel = VillagerTrades.TRADES.get(VillagerProfession.LIBRARIAN);
		if (tradesByLevel == null) {
			return offers;
		}

		Witch witch = overcharged$getWitch();
		for (int level = 1; level <= 5; level++) {
			VillagerTrades.ItemListing[] listings = tradesByLevel.get(level);
			if (listings == null || listings.length == 0) {
				continue;
			}
			Set<Integer> selected = new HashSet<>();
			int targetCount = Math.min(2, listings.length);
			while (selected.size() < targetCount) {
				selected.add(witch.getRandom().nextInt(listings.length));
			}
			for (int index : selected) {
				MerchantOffer offer = listings[index].getOffer(witch, witch.getRandom());
				if (offer != null) {
					offers.add(offer);
				}
			}
		}
		return offers;
	}

	@Unique
	private Witch overcharged$getWitch() {
		return (Witch) (Object) this;
	}
}
