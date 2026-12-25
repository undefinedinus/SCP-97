package scp97.client;

import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import scp97.Content;

/** One particle of the add-on's emitters. Speeds are blocks per second and times are seconds, as in the originals. */
final class EffectParticle extends SingleQuadParticle {
    /** Tint fades from {@code green} to {@code green - greenFade}; {@code charge} fields scale with the fireball's charge. */
    private record Spec(float radius, float chargeRadius, float life, float lifeRange, float speed, float speedRange, float chargeSpeed,
                        float spin, float lift, float drag, float size, float chargeSize, float shrink,
                        float red, float green, float greenFade, float blue, float alpha, float alphaFade) {}

    private static final Map<SimpleParticleType, Spec> SPECS = Map.ofEntries(
        Map.entry(Content.CROSS_RESCUE, new Spec(0, 0, 1.15F, 0, 0, 0, 0, 0, 0, 0, 0.36F, 0, 0, 1, 1, 0, 1, 1, 0)),
        Map.entry(Content.EVAPORATE, new Spec(0.35F, 0, 0.85F, 0.55F, 0.35F, 0.55F, 0, 0, 1.8F, 1.4F, 0.42F, 0, -1.31F, 0.92F, 0.95F, 0, 0.98F, 0.72F, 1)),
        Map.entry(Content.FIREBALL_CORE, new Spec(0.04F, 0.08F, 0.14F, 0, 0.03F, 0, 0, 90, 0, 0, 0.20F, 0.42F, 0.30F, 1, 0.94F, 0, 0.72F, 1, 0.45F)),
        Map.entry(Content.FIREBALL_SHELL, new Spec(0.06F, 0.18F, 0.16F, 0.06F, 0.08F, 0, 0.16F, 260, 0, 4.5F, 0.24F, 0.48F, 0.55F, 1, 0.78F, 0.45F, 0.18F, 0.95F, 1)),
        Map.entry(Content.FIREBALL_GLOW, new Spec(0.08F, 0.28F, 0.24F, 0.16F, 0.10F, 0, 0.25F, 180, 1.8F, 3.2F, 0.20F, 0.36F, 0.80F, 1, 0.76F, 0.52F, 0.18F, 1, 1)),
        Map.entry(Content.FIREBALL_TRAIL, new Spec(0.22F, 0, 0.32F, 0.22F, 0.04F, 0.12F, 0, 140, 1.3F, 5, 0.46F, 0, 0.85F, 1, 0.72F, 0.55F, 0.15F, 0.92F, 1)),
        Map.entry(Content.FIREBALL_BURST, new Spec(0.45F, 0, 0.45F, 0.35F, 5, 5.5F, 0, 220, 2.5F, 2.5F, 0.95F, 0, 0.72F, 1, 0.78F, 0.55F, 0.18F, 1, 1)),
        Map.entry(Content.FIREBALL_EMBERS, new Spec(0.35F, 0, 0.75F, 0.65F, 6.5F, 8.5F, 0, 0, -7.2F, 1.35F, 0.22F, 0, 0.65F, 1, 0.92F, 0.65F, 0.25F, 1, 1)),
        Map.entry(Content.FIREFLY_BURST, new Spec(0.25F, 0, 0.32F, 0.25F, 2.5F, 3.2F, 0, 0, 0, 3.2F, 0.38F, 0, 0.78F, 0.95F, 1, 0, 0.35F, 1, 1)),
        Map.entry(Content.FIREFLY_GLOW, new Spec(0, 0, 0.16F, 0.08F, 0, 0, 0, 0, 0, 0, 0.16F, 0, 0.85F, 0.85F, 1, 0, 0.30F, 0.85F, 1)),
        Map.entry(Content.CIRCLE_SPARK, new Spec(1.25F, 0, 0.35F, 0.25F, 0.3F, 0.7F, 0, 0, 0, 1.8F, 0.22F, 0, 0.70F, 1, 0.90F, 0, 0.35F, 1, 1)));

    private static final Map<SimpleParticleType, Identifier> SPRITES = Map.ofEntries(
        Map.entry(Content.CROSS_RESCUE, Content.id("cross")),
        Map.entry(Content.FIREBALL_CORE, Content.id("fire_0")),
        Map.entry(Content.FIREBALL_SHELL, Content.id("fire_2")),
        Map.entry(Content.FIREBALL_GLOW, Content.id("fire_1")),
        Map.entry(Content.FIREBALL_TRAIL, Content.id("fire_1")),
        Map.entry(Content.FIREBALL_BURST, Content.id("fire_1")),
        Map.entry(Content.FIREBALL_EMBERS, Content.id("fire_3")),
        Map.entry(Content.FIREFLY_BURST, Content.id("fire_0")),
        Map.entry(Content.FIREFLY_GLOW, Content.id("fire_3")),
        Map.entry(Content.CIRCLE_SPARK, Content.id("fire_3")));
    /** Vanilla smoke, largest puff first. */
    private static final List<Identifier> SMOKE = List.of(7, 6, 5, 4, 3, 2, 1, 0).stream()
        .map(frame -> Identifier.withDefaultNamespace("generic_" + frame)).toList();

    private final Spec spec;
    private final SimpleParticleType type;
    private final float baseSize;
    private final float spin;
    private final float life;

    private EffectParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, float charge) {
        super(level, x, y, z, sprite(SPRITES.getOrDefault(type, SMOKE.get(0))));
        this.type = type;
        spec = SPECS.get(type);
        hasPhysics = false;
        life = spec.life + random.nextFloat() * spec.lifeRange;
        lifetime = Math.max(1, Mth.ceil(life * 20));
        baseSize = spec.size + spec.chargeSize * charge;
        spin = (random.nextFloat() * 2 - 1) * spec.spin * Mth.DEG_TO_RAD / 20;
        if (spec.spin > 0) roll = oRoll = random.nextFloat() * Mth.TWO_PI;

        double dx = random.nextGaussian();
        double dy = random.nextGaussian();
        double dz = random.nextGaussian();
        double length = Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
        // Uniform inside the sphere, flying outwards.
        double offset = (spec.radius + spec.chargeRadius * charge) * Math.cbrt(random.nextDouble()) / length;
        setPos(x + dx * offset, y + dy * offset, z + dz * offset);
        xo = this.x;
        yo = this.y;
        zo = this.z;
        double speed = (spec.speed + random.nextFloat() * spec.speedRange + spec.chargeSpeed * charge) / length;
        xd = dx * speed;
        yd = type == Content.CROSS_RESCUE ? 0.24 : dy * speed;
        zd = dz * speed;
        style(0);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) {
            remove();
            return;
        }
        double keep = Math.max(0, 1 - spec.drag / 20);
        xd *= keep;
        yd = yd * keep + spec.lift / 20;
        zd *= keep;
        move(xd / 20, yd / 20, zd / 20);
        roll += spin;
        style(age / 20F);
    }

    private void style(float seconds) {
        float t = Math.min(1, seconds / life);
        setColor(spec.red, Math.max(0, spec.green - spec.greenFade * t), spec.blue);
        setAlpha(type == Content.CROSS_RESCUE ? Math.clamp((life - seconds) * 3.3F, 0, 1) : spec.alpha * (1 - spec.alphaFade * t));
        if (type == Content.EVAPORATE) setSprite(sprite(SMOKE.get(Math.min(7, age * 8 / lifetime))));
    }

    @Override
    public float getQuadSize(float partialTick) {
        float seconds = (age + partialTick) / 20;
        if (type == Content.CROSS_RESCUE) return 0.36F + 0.13F * Mth.sin(Math.min(1, seconds * 4) * Mth.HALF_PI);
        return Math.max(0, baseSize * (1 - spec.shrink * Math.min(1, seconds / life)));
    }

    @Override
    protected int /*? if >=26.1 {*/getLightCoords/*?} else {*//*getLightColor*//*?}*/(float partialTick) {
        return type == Content.EVAPORATE ? super./*? if >=26.1 {*/getLightCoords/*?} else {*//*getLightColor*//*?}*/(partialTick) : 0xF000F0;
    }

    @Override
    protected Layer getLayer() {
        return type == Content.CROSS_RESCUE || type == Content.EVAPORATE ? Layer.TRANSLUCENT : AdditiveLayer.LAYER;
    }

    private static TextureAtlasSprite sprite(Identifier id) {
        return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(id);
    }

    static EffectParticle create(SimpleParticleType type, ClientLevel level, double x, double y, double z, double charge) {
        return new EffectParticle(type, level, x, y, z, (float) Math.clamp(charge, 0, 1));
    }
}
