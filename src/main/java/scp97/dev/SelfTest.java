package scp97.dev;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import scp97.Content;
import scp97.Scp97;
import scp97.entity.Blast;
import scp97.entity.Scp97Entity;
import scp97.entity.Scp97Entity.State;

/** Plays through the mod's behaviour in a real game. Only compiled with -Pselftest. */
public final class SelfTest {
    private record Step(String name, int limit, Runnable start, BooleanSupplier done) {}

    /** Set on the server thread, taken by the client. */
    public static volatile String screenshot;
    public static volatile boolean thirdPerson;
    public static volatile boolean finished;
    /** Written by the client. */
    public static volatile int fps;

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final List<String> FAILURES = new ArrayList<>();
    private static final Set<State> SEEN = EnumSet.noneOf(State.class);
    private static boolean fireball;
    private static boolean circle;
    private static boolean fireflies;
    private static boolean traderHurt;
    private static boolean started;
    private static int warmup;
    private static int elapsed;
    private static int passed;
    private static int spawnedFor;
    private static String pendingShot;
    private static int shotIn;
    private static MinecraftServer server;
    private static ServerLevel level;
    private static ServerPlayer player;

    private SelfTest() {}

    public static void tick(MinecraftServer running) {
        server = running;
        level = running.overworld();
        player = running.getPlayerList().getPlayers().isEmpty() ? null : running.getPlayerList().getPlayers().get(0);
        if (finished || !running.isDedicatedServer() && player == null || ++warmup < 60) return;
        if (!started) {
            started = true;
            for (String rule : new String[] {"spawn_mobs", "advance_time", "advance_weather"}) run("gamerule " + rule + " false");
            run("time set noon");
            run("difficulty normal");
            if (player == null) dedicatedSteps();
            else if (System.getenv("SCP97_BENCH") != null) benchSteps();
            else clientSteps();
            begin();
        }
        observe();
        if (pendingShot != null && --shotIn <= 0) {
            screenshot = pendingShot;
            pendingShot = null;
        }
        Step step = STEPS.peek();
        elapsed++;
        boolean done = step.done.getAsBoolean();
        if (!done && elapsed < step.limit) return;
        if (done) passed++;
        else FAILURES.add(step.name);
        Scp97.LOG.info("SELFTEST {} {} after {} ticks; states seen {}", done ? "PASS" : "FAIL", step.name, elapsed, SEEN);
        STEPS.poll();
        if (!STEPS.isEmpty()) {
            begin();
            return;
        }
        finished = true;
        Scp97.LOG.info("SELFTEST DONE passed={} failed={}", passed, FAILURES);
        if (player == null) server.halt(false);
    }

    private static void begin() {
        elapsed = 0;
        STEPS.peek().start.run();
    }

    private static void step(String name, int limit, Runnable start, BooleanSupplier done) {
        STEPS.add(new Step(name, limit, start, done));
    }

    private static void run(String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void shot(String name, int delay) {
        pendingShot = name;
        shotIn = delay;
    }

    private static <T extends Entity> List<T> all(Class<T> type) {
        return level.getEntitiesOfClass(type, new AABB(-96, -128, -96, 96, 200, 96), Entity::isAlive);
    }

    private static int count(EntityType<?> type) {
        return level.getEntities(type, new AABB(-96, -128, -96, 96, 200, 96), Entity::isAlive).size();
    }

    private static Scp97Entity actor() {
        return all(Scp97Entity.class).stream().findFirst().orElse(null);
    }

    private static void reset() {
        for (Entity entity : level.getEntities((Entity) null, new AABB(-160, -128, -160, 160, 200, 160))) {
            if (!(entity instanceof ServerPlayer)) entity.discard();
        }
        SEEN.clear();
        if (player != null) run("effect clear @a");
        if (player != null) run("tp @p 0.5 -60 0.5 0 0");
    }

    private static void observe() {
        fireball |= count(Content.ANGEL_FIREBALL) > 0;
        circle |= count(Content.MAGIC_CIRCLE) > 0;
        fireflies |= count(Content.FIREFLY) >= 10;
        for (WanderingTrader trader : all(WanderingTrader.class)) traderHurt |= trader.getHealth() < trader.getMaxHealth();
        Scp97Entity actor = actor();
        if (actor == null) return;
        if (SEEN.add(actor.state()) && player != null && System.getenv("SCP97_BENCH") == null) {
            switch (actor.state()) {
                case ANGEL_TRANSFORM -> shot("angel_transform", 20);
                case ANGEL_FLY, ANGEL_HOVER -> shot("angel_flight", 8);
                case ANGEL_CHARGE -> shot("angel_charge", 24);
                case ANGEL_SUMMON -> shot("angel_summon", 26);
                case BREED -> shot("breed", 30);
                case FLEE -> shot("flee", 8);
                default -> { }
            }
        }
        if (player != null && level.getGameTime() % 2 == 0 && (actor.isAngel() || actor.state() == State.FLEE)) {
            boolean casting = actor.state() == State.ANGEL_CHARGE || actor.state() == State.ANGEL_SUMMON;
            run("execute as @p at @e[type=scp97:scp_97,limit=1] rotated ~ 0 positioned " + (casting ? "^3 ^1 ^4" : "^-3 ^1 ^-5")
                + " run tp @s ~ ~ ~ facing entity @e[type=scp97:scp_97,limit=1] eyes");
        }
    }

    private static void dedicatedSteps() {
        step("entities load and tick", 60, () -> {
            run("forceload add -16 -16 16 16");
            run("summon scp97:scp_97 2 -60 2");
            run("summon scp97:child 4 -60 2");
            run("summon scp97:firefly 6 -59 2");
            run("summon scp97:magic_circle 8 -59 2");
            run("scp97:reset_cooldown");
        }, () -> elapsed > 30 && count(Content.SCP_97) == 1 && count(Content.CHILD) == 1);
        angelSteps();
    }

    /** Close-ups from several sides, then the frame rate with none, ten normal and ten Angel SCP-97s in view. */
    private static void benchSteps() {
        String[] views = {"0.5 -58.5 2.6", "3.4 -57 3.4", "-2.4 -57 3.4", "3.5 -58.5 5.5", "0.5 -58 9"};
        for (int i = 0; i < views.length; i++) {
            int view = i;
            step("view " + i, 100, () -> {
                if (view == 0) {
                    reset();
                    run("gamemode spectator @p");
                    run("summon scp97:scp_97 0.5 -60 5.5 {Rotation:[180f,0f],NoAI:1b}");
                }
                run("tp @p " + views[view] + " facing 0.5 -58.6 5.5");
                shot("view_" + view, 15);
            }, () -> elapsed > 30);
        }
        for (int distance : new int[] {4, 6, 11, 25}) {
            step("Angel from " + distance, 100, () -> {
                reset();
                run("gamemode spectator @p");
                run("summon scp97:scp_97 0.5 -60 " + (0.5 + distance) + " {Rotation:[180f,0f],NoAI:1b,Angel:1b}");
                run("tp @p 0.5 -59.5 0.5 0 0");
                shot("angel_" + distance, 20);
            }, () -> elapsed > 32);
        }
        bench("none", 0, "");
        bench("normal", 10, "");
        bench("angel", 10, ",Angel:1b");
    }

    private static void bench(String name, int amount, String data) {
        int[] total = new int[1];
        step("fps " + name, 300, () -> {
            reset();
            run("gamemode spectator @p");
            for (int i = 0; i < amount; i++) {
                run("summon scp97:scp_97 " + (i % 5 * 3 - 5.5) + " -60 " + (8 + i / 5 * 3) + " {Rotation:[180f,0f],NoAI:1b" + data + "}");
            }
            run("tp @p 0.5 -58 -1 0 5");
            shot("fps_" + name, 60);
        }, () -> {
            if (elapsed > 80) total[0] += fps;
            if (elapsed == 180) Scp97.LOG.info("SELFTEST DONE-FPS {} x{}: {}", name, amount, total[0] / 100);
            return elapsed >= 180;
        });
    }

    private static void clientSteps() {
        step("idle", 160, () -> {
            reset();
            run("gamemode creative @p");
            run("summon scp97:scp_97 0.5 -60 5.5 {Rotation:[180f,0f]}");
            shot("idle", 60);
        }, () -> elapsed > 100 && actor() != null && !SEEN.isEmpty());
        step("child and lightstick in first person", 80, () -> {
            reset();
            run("item replace entity @p weapon.mainhand with scp97:lightstick");
            run("summon scp97:child 0.5 -60 3 {Rotation:[180f,0f]}");
            run("summon scp97:magic_circle -1.5 -58.8 4 {Rotation:[180f,0f]}");
            run("summon scp97:firefly 1.6 -58.6 3");
            shot("first_person", 12);
        }, () -> elapsed > 24 && count(Content.CHILD) == 1);
        step("lightstick in third person", 80, () -> {
            thirdPerson = true;
            run("tp @p 0.5 -60 0.5 200 10");
            shot("third_person", 25);
        }, () -> elapsed > 40);
        step("cross saves the player and is used up", 60, () -> {
            thirdPerson = false;
            reset();
            run("clear @a");
            run("give @p scp97:cross");
            run("give @p scp97:lightstick");
            run("give @p scp97:scp_97_spawn_egg");
            run("gamemode survival @p");
            run("damage @p 500 minecraft:generic");
            shot("cross_saved", 10);
        }, () -> elapsed > 25 && player.isAlive() && player.getHealth() >= 1 && !player.getInventory().hasAnyMatching(s -> s.is(Content.CROSS)));
        step("trade opens", 80, () -> {
            run("gamemode creative @p");
            run("clear @p scp97:lightstick");
            run("summon scp97:scp_97 0.5 -60 3 {Rotation:[180f,0f]}");
        }, () -> {
            Scp97Entity actor = actor();
            if (actor == null || elapsed < 20) return false;
            if (elapsed == 20) {
                actor.openTrade(player);
                shot("trade", 12);
            }
            return elapsed > 45 && !actor.getOffers().isEmpty() && player.containerMenu != player.inventoryMenu;
        });
        step("buying is a scam: it flees and evaporates", 500, () -> {
            Scp97Entity actor = actor();
            player.getInventory().add(new ItemStack(Content.LIGHTSTICK));
            actor.notifyTrade(actor.getOffers().get(0));
        }, () -> SEEN.contains(State.FLEE) && actor() == null && !player.getInventory().hasAnyMatching(s -> s.is(Content.LIGHTSTICK)));
        step("trading with a lightstick already in hand loses it", 500, () -> {
            reset();
            run("item replace entity @p weapon.mainhand with scp97:lightstick");
            run("summon scp97:scp_97 0.5 -60 3 {Rotation:[180f,0f]}");
        }, () -> {
            if (elapsed == 20) actor().openTrade(player);
            return elapsed > 20 && SEEN.contains(State.FLEE) && actor() == null && !player.getInventory().hasAnyMatching(s -> s.is(Content.LIGHTSTICK));
        });
        float[] health = new float[4];
        step("Angel damage ignores the difficulty", 80, () -> {
            reset();
            run("gamemode survival @p");
        }, () -> {
            // Far enough apart for the player's short immunity after each hit.
            int hit = elapsed / 14 - 1;
            if (elapsed % 14 == 0 && hit >= 0 && hit < 4) {
                run("difficulty " + (hit < 2 ? "easy" : "hard"));
                player.setHealth(20);
                player.hurtServer(level, Blast.source(level, hit % 2 == 0 ? Blast.FIREBALL : Blast.FIREFLY, null, null), 8);
                health[hit] = player.getHealth();
            }
            if (hit < 4) return false;
            run("difficulty normal");
            run("gamemode creative @p");
            Scp97.LOG.info("SELFTEST health left {}", java.util.Arrays.toString(health));
            return java.util.Arrays.equals(health, new float[] {12, 12, 12, 12});
        });
        step("family: walks to the villager, child is born, it flees", 900, () -> {
            reset();
            run("execute positioned 0.5 -60 6.5 run summon minecraft:villager ~3 ~ ~ {VillagerData:{type:plains,profession:none,level:1}}");
            run("summon scp97:scp_97 -2.5 -60 6.5");
            run("scp97:reset_cooldown");
        }, () -> SEEN.contains(State.BREED) && count(Content.CHILD) == 1 && actor() == null);
        angelSteps();
        step("appears by itself in a village, only once", 2400, () -> {
            reset();
            for (int x = -9; x <= 9; x += 6) {
                run("setblock " + x + " -60 8 minecraft:red_bed[part=foot,facing=south]");
                run("setblock " + x + " -60 9 minecraft:red_bed[part=head,facing=south]");
                run("summon minecraft:villager " + x + " -60 6");
            }
            run("gamerule spawn_mobs true");
        }, () -> {
            if (actor() == null) spawnedFor = 0;
            // Even far away it still belongs to this village.
            if (++spawnedFor == 100) run("tp @e[type=scp97:scp_97] 85 -60 8");
            return spawnedFor > 700 && all(Scp97Entity.class).size() == 1;
        });
        step("spawn egg item", 40, () -> {
            run("gamerule spawn_mobs false");
            reset();
            run("clear @p");
            run("give @p scp97:scp_97_spawn_egg");
            shot("hud", 8);
        }, () -> elapsed > 20);
    }

    private static void angelSteps() {
        step("turns into an Angel, attacks and summons", 1500, () -> {
            reset();
            fireball = circle = fireflies = traderHurt = false;
            if (player != null) run("clear @a");
            run("summon scp97:scp_97 0.5 -60 12");
            run("summon minecraft:villager 5 -60 14 {NoAI:1b}");
            run("summon minecraft:husk 9 -60 20 {NoAI:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:900}],Health:900f}");
            run("summon minecraft:wandering_trader 11 -60 21 {NoAI:1b}");
            run("damage @e[type=villager,limit=1] 1 minecraft:mob_attack by @e[type=husk,limit=1]");
        }, () -> SEEN.contains(State.ANGEL_TRANSFORM) && fireball && circle && fireflies && husk() != null && husk().getHealth() < 890 && traderHurt);
        step("reverts once the threat is gone", 600, () -> run("kill @e[type=husk]"),
            () -> SEEN.contains(State.ANGEL_REVERT) && actor() != null && !actor().isAngel());
    }

    private static LivingEntity husk() {
        return level.getEntities((Entity) null, new AABB(-96, -128, -96, 96, 200, 96), e -> e instanceof net.minecraft.world.entity.monster.zombie.Husk)
            .stream().map(LivingEntity.class::cast).min(Comparator.comparing(Entity::getId)).orElse(null);
    }
}
