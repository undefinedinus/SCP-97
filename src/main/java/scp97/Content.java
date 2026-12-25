package scp97;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import scp97.entity.ChildEntity;
import scp97.entity.EffectEntity;
import scp97.entity.FireflyEntity;
import scp97.entity.Scp97Entity;

/** Everything the mod registers. Loaders call {@link #register} once per registry in {@link #REGISTRIES}. */
public final class Content {
    public static final List<ResourceKey<? extends Registry<?>>> REGISTRIES = List.of(
        Registries.SOUND_EVENT, Registries.PARTICLE_TYPE, Registries.ENTITY_TYPE, Registries.ITEM, Registries.CREATIVE_MODE_TAB);

    public static final SoundEvent IDLE = sound("idle");
    public static final SoundEvent ANGEL_IDLE = sound("angel_idle");
    public static final SoundEvent BREED = sound("breed");

    private static final Map<String, SimpleParticleType> PARTICLES = new HashMap<>();
    public static final SimpleParticleType CROSS_RESCUE = particle("cross_rescue");
    public static final SimpleParticleType EVAPORATE = particle("evaporate");
    public static final SimpleParticleType FIREBALL_CORE = particle("fireball_core");
    public static final SimpleParticleType FIREBALL_SHELL = particle("fireball_shell");
    public static final SimpleParticleType FIREBALL_GLOW = particle("fireball_glow");
    public static final SimpleParticleType FIREBALL_TRAIL = particle("fireball_trail");
    public static final SimpleParticleType FIREBALL_BURST = particle("fireball_burst");
    public static final SimpleParticleType FIREBALL_EMBERS = particle("fireball_embers");
    public static final SimpleParticleType FIREFLY_BURST = particle("firefly_burst");
    public static final SimpleParticleType FIREFLY_GLOW = particle("firefly_tail_glow");
    public static final SimpleParticleType CIRCLE_SPARK = particle("magic_circle_spark");

    // Entity types and items must be created while their registry is open, so these are filled in by register().
    public static EntityType<Scp97Entity> SCP_97;
    public static EntityType<ChildEntity> CHILD;
    public static EntityType<FireflyEntity> FIREFLY;
    public static EntityType<EffectEntity> MAGIC_CIRCLE;
    public static EntityType<EffectEntity> ANGEL_FIREBALL;
    public static Item CROSS;
    public static Item LIGHTSTICK;
    public static Item SPAWN_EGG;

    private Content() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Scp97.ID, path);
    }

    public static void register(ResourceKey<? extends Registry<?>> registry, BiConsumer<Identifier, Object> sink) {
        if (registry == Registries.SOUND_EVENT) {
            for (SoundEvent sound : List.of(IDLE, ANGEL_IDLE, BREED)) sink.accept(sound.location(), sound);
        } else if (registry == Registries.PARTICLE_TYPE) {
            particles(sink::accept);
        } else if (registry == Registries.ENTITY_TYPE) {
            SCP_97 = entity(sink, "scp_97", EntityType.Builder.of(Scp97Entity::new, MobCategory.CREATURE).sized(0.86F, 3.25F).eyeHeight(2.9F).clientTrackingRange(10));
            CHILD = entity(sink, "child", EntityType.Builder.of(ChildEntity::new, MobCategory.CREATURE).sized(0.49F, 0.98F).eyeHeight(0.8F));
            FIREFLY = entity(sink, "firefly", EntityType.Builder.of(FireflyEntity::new, MobCategory.MISC).sized(0.35F, 0.35F).fireImmune().updateInterval(1));
            MAGIC_CIRCLE = entity(sink, "magic_circle", EntityType.Builder.<EffectEntity>of(EffectEntity::new, MobCategory.MISC).sized(0.05F, 0.05F).fireImmune().noSave().updateInterval(1).clientTrackingRange(8));
            ANGEL_FIREBALL = entity(sink, "angel_fireball", EntityType.Builder.<EffectEntity>of(EffectEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().updateInterval(1).clientTrackingRange(8));
        } else if (registry == Registries.ITEM) {
            CROSS = item(sink, "cross", new Item(properties("cross").stacksTo(1)));
            LIGHTSTICK = item(sink, "lightstick", new Item(properties("lightstick").stacksTo(1)));
            SPAWN_EGG = item(sink, "scp_97_spawn_egg", new SpawnEggItem(spawnEgg(properties("scp_97_spawn_egg"))));
        } else if (registry == Registries.CREATIVE_MODE_TAB) {
            sink.accept(id("main"), CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0).title(Component.translatable("itemGroup.scp97"))
                .icon(() -> new ItemStack(CROSS))
                .displayItems((parameters, output) -> {
                    output.accept(SPAWN_EGG);
                    output.accept(CROSS);
                    output.accept(LIGHTSTICK);
                }).build());
        }
    }

    public static void particles(BiConsumer<Identifier, SimpleParticleType> sink) {
        PARTICLES.forEach((name, type) -> sink.accept(id(name), type));
    }

    public static void attributes(BiConsumer<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> sink) {
        sink.accept(SCP_97, Scp97Entity.attributes());
        sink.accept(CHILD, ChildEntity.attributes());
        sink.accept(FIREFLY, FireflyEntity.attributes());
    }

    private static Item.Properties spawnEgg(Item.Properties properties) {
        //? if >=26.4 {
        return properties.spawns(SCP_97).dispensed(net.minecraft.core.dispenser.DispenseBehaviorIds.SPAWN_EGG);
        //?} else {
        /*return properties.spawnEgg(SCP_97);
        *///?}
    }

    private static Item.Properties properties(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    private static Item item(BiConsumer<Identifier, Object> sink, String name, Item item) {
        sink.accept(id(name), item);
        return item;
    }

    private static <T extends Entity> EntityType<T> entity(BiConsumer<Identifier, Object> sink, String name, EntityType.Builder<T> builder) {
        EntityType<T> type = builder.build(ResourceKey.create(Registries.ENTITY_TYPE, id(name)));
        sink.accept(id(name), type);
        return type;
    }

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(id(name));
    }

    private static SimpleParticleType particle(String name) {
        SimpleParticleType type = new SimpleParticleType(true) {};
        PARTICLES.put(name, type);
        return type;
    }
}
