package name.modid.client;

import name.modid.Overcharged;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class InfusedBedrockDripParticle extends TextureSheetParticle {
	public enum Stage {
		HANG,
		FALL,
		LAND
	}

	private final Stage stage;
	private final SpriteSet sprites;

	private InfusedBedrockDripParticle(
		ClientLevel level,
		double x,
		double y,
		double z,
		double velocityX,
		double velocityY,
		double velocityZ,
		SpriteSet sprites,
		Stage stage
	) {
		super(level, x, y, z, velocityX, velocityY, velocityZ);
		this.sprites = sprites;
		this.stage = stage;
		this.quadSize = stage == Stage.LAND ? 0.16F : 0.24F;
		this.gravity = stage == Stage.FALL ? 0.06F : 0.0F;
		this.lifetime = switch (stage) {
			case HANG -> 24 + this.random.nextInt(16);
			case FALL -> 48 + this.random.nextInt(24);
			case LAND -> 10 + this.random.nextInt(8);
		};
		this.setSpriteFromAge(sprites);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	public void tick() {
		if (this.age++ >= this.lifetime) {
			spawnNextStage();
			this.remove();
			return;
		}

		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (stage == Stage.FALL) {
			this.yd -= this.gravity;
			this.move(this.xd, this.yd, this.zd);
			this.xd *= 0.98;
			this.yd *= 0.98;
			this.zd *= 0.98;
			if (this.onGround) {
				spawnNextStage();
				this.remove();
				return;
			}
		}
		if (stage == Stage.LAND) {
			this.setAlpha(1.0F - (float) this.age / this.lifetime);
		}
		this.setSpriteFromAge(sprites);
	}

	private void spawnNextStage() {
		if (stage == Stage.HANG) {
			level.addParticle(Overcharged.INFUSED_BEDROCK_DRIP_FALL, x, y, z, 0.0, -0.03, 0.0);
		} else if (stage == Stage.FALL) {
			level.addParticle(Overcharged.INFUSED_BEDROCK_DRIP_LAND, x, y, z, 0.0, 0.0, 0.0);
		}
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;
		private final Stage stage;

		public Provider(SpriteSet sprites, Stage stage) {
			this.sprites = sprites;
			this.stage = stage;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
			return new InfusedBedrockDripParticle(level, x, y, z, velocityX, velocityY, velocityZ, sprites, stage);
		}
	}
}
