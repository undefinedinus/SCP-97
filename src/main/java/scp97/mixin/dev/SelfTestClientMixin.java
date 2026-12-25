package scp97.mixin.dev;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import scp97.Scp97;
import scp97.dev.SelfTest;

@Mixin(Minecraft.class)
abstract class SelfTestClientMixin {
    @Unique
    private int scp97$closing;
    @Unique
    private int scp97$waited;
    @Unique
    private boolean scp97$opened;

    @Inject(method = "tick", at = @At("TAIL"))
    private void scp97$selfTest(CallbackInfo info) {
        Minecraft client = (Minecraft) (Object) this;
        if (!scp97$opened) {
            if (client.isGameLoadFinished() && ++scp97$waited == 40) {
                scp97$opened = true;
                scp97$createWorld(client);
            }
            return;
        }
        client.options.setCameraType(SelfTest.thirdPerson ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        SelfTest.fps = client.getFps();
        String name = SelfTest.screenshot;
        if (name != null) {
            SelfTest.screenshot = null;
            Screenshot.grab(client.gameDirectory, "selftest_" + name + ".png", client./*? if >=26.2 {*/gameRenderer.mainRenderTarget/*?} else {*//*getMainRenderTarget*//*?}*/(), 1,
                message -> Scp97.LOG.info("SELFTEST SHOT {}", name));
        }
        if (SelfTest.finished && ++scp97$closing == 40) client.stop();
    }

    @Unique
    private static void scp97$createWorld(Minecraft client) {
        LevelSettings settings = new LevelSettings("selftest", GameType.CREATIVE,
            //? if >=26.1 {
            new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
            //?} else {
            /*false, Difficulty.NORMAL, true, new net.minecraft.world.level.gamerules.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
            *///?}
        client.createWorldOpenFlows().createFreshLevel("selftest-" + System.currentTimeMillis(), settings, new WorldOptions(97, false, false),
            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), new TitleScreen());
    }
}
