package scp97;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The cross saves its owner from anywhere in the inventory, after a held Totem of Undying gets its chance. */
public final class Cross {
    private Cross() {}

    public static boolean save(ServerPlayer player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return false;
        ItemStack cross = find(player);
        if (cross.isEmpty()) return false;
        cross.shrink(1);
        player.setHealth(1);
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1, 1);
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.translatable("scp97.cross.saved")));
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(1.1));
        player.level().sendParticles(player, Content.CROSS_RESCUE, true, true, at.x, at.y - 0.12, at.z, 1, 0, 0, 0, 0);
        return true;
    }

    private static ItemStack find(ServerPlayer player) {
        if (player.getOffhandItem().is(Content.CROSS)) return player.getOffhandItem();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Content.CROSS)) return stack;
        }
        return ItemStack.EMPTY;
    }
}
