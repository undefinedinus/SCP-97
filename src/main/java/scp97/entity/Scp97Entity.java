package scp97.entity;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import scp97.Content;

public final class Scp97Entity extends PathfinderMob implements Merchant {
    public enum State {
        IDLE, SCRATCH, HEAD, TURN, WATCH, WALK, BREED_APPROACH, BREED, FLEE,
        ANGEL_TRANSFORM, ANGEL_HOVER, ANGEL_FLY, ANGEL_CHARGE, ANGEL_SUMMON, ANGEL_REVERT;

        private static final State[] VALUES = values();
    }

    private enum Flight { NONE, FAMILY, SCAM }

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ANGEL = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> HEAD_YAW = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEAD_PITCH = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEAD_ROLL = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TURN_ANGLE = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TURN_PHASE = SynchedEntityData.defineId(Scp97Entity.class, EntityDataSerializers.FLOAT);

    static final double EYE = 2.9;
    private static final double DETECTION = 10;
    private static final double VILLAGER_RANGE = 44;
    private static final int LOST_SIGHT_GRACE = 7;
    private static final int TURN_DURATION = 24;
    private static final float TURN_THRESHOLD = 14;
    private static final int SCRATCH_DURATION = 128;
    private static final int SCAM_DISTANCE = 70;
    private static final int CUSTOMER_TICKS = 2400;
    private static final double CUSTOMER_RANGE = 14;
    private static final int FAMILY_DISTANCE = 96;

    /** Client-side animation memory; owned by the renderer. */
    public Object animation;

    private AngelFlight angel;
    private boolean roaming;
    private boolean following;
    private boolean wasFollowing;
    private float headYaw;
    private float headPitch;
    private float headRoll;
    private float tiltSide = 1;
    private int nextScan;
    private int nextVillagerScan;
    private int lastSight = Integer.MIN_VALUE / 2;
    private int restUntil;
    private int roamUntil;
    private int movingUntil;
    private int nextScratch;
    private int scratchUntil;
    private int nextIdleSound;
    private int headUntil;
    private int offsetTicks;
    private int turnStart;
    private float turnFrom;
    private Player observed;
    private Vec3 target;
    private Villager villager;

    /** Where it appeared, if a village brought it. */
    private Vec3 home;
    private Flight flight = Flight.NONE;
    private Escape escape;
    private Vec3 birthplace;
    private boolean potatoesPending;
    private boolean interrupted;

    private Player tradingPlayer;
    private MerchantOffers offers;
    /** Whoever last opened the trade, watched for a while in case they carry a lightstick. */
    private Player customer;
    private int customerUntil;
    private Player scammed;
    private int stripUntil;

    public Scp97Entity(EntityType<? extends Scp97Entity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        restUntil = jitter(45, 75);
        nextScratch = jitter(95, 160);
        nextIdleSound = jitter(100, 180);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.135)
            .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(STATE, 0).define(ANGEL, false).define(HEAD_YAW, 0F).define(HEAD_PITCH, 0F).define(HEAD_ROLL, 0F)
            .define(TURN_ANGLE, 0F).define(TURN_PHASE, 0F);
    }

    public State state() {
        return State.VALUES[entityData.get(STATE)];
    }

    void setState(State state) {
        entityData.set(STATE, state.ordinal());
    }

    public boolean isAngel() {
        return entityData.get(ANGEL);
    }

    public float headYaw() {
        return entityData.get(HEAD_YAW);
    }

    public float headPitch() {
        return entityData.get(HEAD_PITCH);
    }

    public float headRoll() {
        return entityData.get(HEAD_ROLL);
    }

    public float turnAngle() {
        return entityData.get(TURN_ANGLE);
    }

    public float turnPhase() {
        return entityData.get(TURN_PHASE);
    }

    int jitter(int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    Vec3 eye() {
        return position().add(0, EYE, 0);
    }

    void settle(Vec3 village) {
        home = village;
    }

    Vec3 home() {
        return home != null ? home : position();
    }

    void face(float yaw) {
        yaw = Mth.wrapDegrees(yaw);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    boolean turnToward(float yaw, float maxStep) {
        float delta = Mth.wrapDegrees(yaw - getYRot());
        face(getYRot() + Math.clamp(delta, -maxStep, maxStep));
        return Math.abs(delta) <= maxStep;
    }

    void setHead(float yaw, float pitch, float roll) {
        headYaw = yaw;
        headPitch = pitch;
        headRoll = roll;
        entityData.set(HEAD_YAW, Math.round(yaw * 20) / 20F);
        entityData.set(HEAD_PITCH, Math.round(pitch * 20) / 20F);
        entityData.set(HEAD_ROLL, Math.round(roll * 20) / 20F);
    }

    private void resetPose() {
        setHead(0, 0, 0);
        entityData.set(TURN_ANGLE, 0F);
        entityData.set(TURN_PHASE, 0F);
    }

    // ---- Main loop ----

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (interrupted) {
            if (potatoesPending) dropPotatoes(level, position());
            discard();
            return;
        }
        if (customer != null) watchCustomer(level);
        if (scammed != null) stripLightsticks(level);
        if (flight != Flight.NONE) {
            tickFlight(level);
        } else if (isAngel()) {
            if (angel == null) angel = new AngelFlight(this, null, null, false);
            angel.tick(level);
        } else if (!FamilyEvent.owns(this)) {
            tickAttention(level);
        }
    }

    @Override
    public void tick() {
        super.tick();
        yHeadRot = yBodyRot = getYRot();
        if (isAngel()) resetFallDistance();
    }

    @Override
    public void travel(Vec3 input) {
        if (!isAngel()) {
            super.travel(input);
            return;
        }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(0.91, 0.98, 0.91));
    }

    // ---- Ground form ----

    private void tickAttention(ServerLevel level) {
        int tick = tickCount;
        Vec3 eye = eye();
        if (tick >= nextIdleSound) {
            nextIdleSound = tick + jitter(160, 300);
            voice(Content.IDLE);
        }
        if (tick >= nextScan) {
            nextScan = tick + 3;
            Player visible = Sight.nearest(Player.class, this, DETECTION,
                p -> !p.isSpectator() && Sight.visiblePoint(eye, p) != null);
            if (visible != null) {
                lastSight = tick;
                observed = visible;
                target = Sight.visiblePoint(eye, visible);
            }
        }
        boolean tracking = tick - lastSight <= LOST_SIGHT_GRACE && observed != null && observed.isAlive()
            && observed.level() == level && distanceToSqr(observed) <= DETECTION * DETECTION;
        if (tick >= nextVillagerScan) {
            nextVillagerScan = tick + 8;
            villager = Sight.nearestVillager(this, VILLAGER_RANGE);
        }
        if (villager != null && villager.isAlive() && villager.level() == level
            && distanceToSqr(villager) <= VILLAGER_RANGE * VILLAGER_RANGE) {
            followVillager(tick, tracking ? target : null, eye);
            wasFollowing = true;
            return;
        }
        if (wasFollowing) {
            following = false;
            enterRest(tick);
            wasFollowing = false;
        }
        State state = state();
        boolean attentive = state == State.HEAD || state == State.TURN || state == State.WATCH;
        if (tracking && !attentive) {
            startAnticipation(tick, 10);
        } else if (!tracking && attentive && state != State.TURN) {
            enterRest(tick);
        }
        // Once a foot has lifted, finish that pair before returning to idle.
        boolean focus = tracking || state() == State.TURN;
        Sight.Aim aim = focus ? Sight.aim(eye, target, getYRot()) : null;
        if (focus) updateAttention(tick, aim);
        else updateIdle(tick);
        updateHead(tracking ? aim : null, true);
    }

    private void followVillager(int tick, Vec3 playerPoint, Vec3 eye) {
        roaming = false;
        double limit = following ? 2.75 : 3.45;
        following = distanceToSqr(villager) > limit * limit;
        if (!following) getNavigation().stop();
        else if (tick % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(villager, 0.96);
        if (getDeltaMovement().horizontalDistance() > 0.022) movingUntil = tick + 6;
        setState(tick < movingUntil ? State.WALK : State.IDLE);
        float turn = Mth.wrapDegrees(Sight.aim(eye, villager.getEyePosition(), getYRot()).yaw() - getYRot());
        if (Math.abs(turn) > (following ? 52 : 15)) face(getYRot() + Math.clamp(turn, -10, 10));
        updateHead(Sight.aim(eye, playerPoint != null ? playerPoint : villager.getEyePosition(), getYRot()), playerPoint != null);
    }

    private void enterRest(int tick) {
        stopRoaming();
        setState(State.IDLE);
        restUntil = tick + jitter(34, 62);
        movingUntil = 0;
    }

    private void stopRoaming() {
        roaming = false;
        getNavigation().stop();
    }

    private void startAnticipation(int tick, int duration) {
        stopRoaming();
        setState(State.HEAD);
        headUntil = tick + duration;
    }

    private void enterWatch() {
        setState(State.WATCH);
        offsetTicks = 0;
    }

    private float yawOffset(Sight.Aim aim) {
        float offset = Mth.wrapDegrees(aim.yaw() - getYRot());
        // Hold the side already chosen when a target passes directly behind the creature.
        return Math.abs(offset) > 174 && Math.abs(headYaw) > 2 ? Math.signum(headYaw) * Math.abs(offset) : offset;
    }

    private void updateAttention(int tick, Sight.Aim aim) {
        float delta = yawOffset(aim);
        switch (state()) {
            case HEAD -> {
                if (tick < headUntil) return;
                if (Math.abs(delta) <= TURN_THRESHOLD) {
                    enterWatch();
                } else if (onGround()) {
                    turnStart = tick;
                    turnFrom = getYRot();
                    entityData.set(TURN_ANGLE, Math.clamp(delta, -90, 90));
                    entityData.set(TURN_PHASE, 0F);
                    setState(State.TURN);
                }
            }
            case TURN -> {
                float phase = (tick - turnStart) / (float) TURN_DURATION;
                if (phase > 1) {
                    enterWatch();
                    return;
                }
                face(turnFrom + turnAngle() * phase * phase * (3 - 2 * phase));
                entityData.set(TURN_PHASE, phase);
            }
            default -> {
                offsetTicks = Math.abs(delta) > TURN_THRESHOLD ? offsetTicks + 1 : 0;
                if (offsetTicks >= 4) startAnticipation(tick, 6);
            }
        }
    }

    private void updateIdle(int tick) {
        if (state() == State.SCRATCH) {
            if (tick >= scratchUntil) enterRest(tick);
        } else if (roaming) {
            if (tick >= roamUntil) {
                enterRest(tick);
                return;
            }
            if (getNavigation().isDone() && random.nextInt(18) == 0) {
                Vec3 goal = LandRandomPos.getPos(this, 5, 2);
                if (goal != null) getNavigation().moveTo(goal.x, goal.y, goal.z, 0.78);
            }
            double threshold = state() == State.WALK ? 0.018 : 0.035;
            if (onGround() && getDeltaMovement().horizontalDistance() > threshold) movingUntil = tick + 6;
            setState(tick < movingUntil ? State.WALK : State.IDLE);
        } else if (tick >= nextScratch && onGround()) {
            setState(State.SCRATCH);
            scratchUntil = tick + SCRATCH_DURATION;
            nextScratch = scratchUntil + jitter(200, 330);
        } else if (tick >= restUntil) {
            roaming = true;
            roamUntil = tick + jitter(80, 135);
        }
    }

    void updateHead(Sight.Aim aim, boolean tilt) {
        float yaw = aim == null ? 0 : Math.clamp(yawOffset(aim), -75, 75);
        float pitch = aim == null ? 0 : Math.clamp(aim.pitch(), -45, 45);
        if (Math.abs(yaw) > 8) tiltSide = Math.signum(yaw);
        float roll = aim != null && tilt ? tiltSide * (6 + Math.abs(yaw) * 0.15F) : 0;
        setHead(approach(headYaw, yaw, 0.30F, 13), approach(headPitch, pitch, 0.28F, 7), approach(headRoll, roll, 0.24F, 3));
    }

    private static float approach(float current, float goal, float response, float maxStep) {
        float difference = goal - current;
        return Math.abs(difference) < 0.08F ? goal : current + Math.clamp(difference * response, -maxStep, maxStep);
    }

    void voice(SoundEvent sound) {
        level().playSound(null, getX(), getY() + 2.2, getZ(), sound, SoundSource.NEUTRAL, 1, 1);
    }

    // ---- Angel form ----

    /** Called when a player or villager this creature can see is attacked. */
    void onAttackSeen(LivingEntity victim, LivingEntity attacker) {
        if (flight != Flight.NONE || interrupted) return;
        if (isAngel()) {
            if (angel != null) angel.noteIncident(victim, attacker);
            return;
        }
        FamilyEvent.cancel(this);
        closeTrade();
        stopRoaming();
        following = wasFollowing = false;
        resetPose();
        entityData.set(ANGEL, true);
        setNoGravity(true);
        angel = new AngelFlight(this, victim, attacker, true);
        setState(State.ANGEL_TRANSFORM);
    }

    void finishRevert() {
        angel = null;
        entityData.set(ANGEL, false);
        setNoGravity(false);
        resetPose();
        nextScan = nextVillagerScan = tickCount;
        lastSight = Integer.MIN_VALUE / 2;
        nextScratch = tickCount + jitter(140, 260);
        nextIdleSound = tickCount + jitter(100, 180);
        enterRest(tickCount);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (angel != null) angel.cancelAttack();
        if (!level().isClientSide()) FamilyEvent.cancel(this);
        super.remove(reason);
    }

    // ---- Family event ----

    boolean availableForFamily() {
        return isAlive() && !isAngel() && flight == Flight.NONE && !interrupted && onGround() && tradingPlayer == null;
    }

    void beginFamily() {
        stopRoaming();
        following = wasFollowing = false;
        resetPose();
        setState(State.BREED_APPROACH);
    }

    void endFamily() {
        if (flight == Flight.NONE && !isAngel()) enterRest(tickCount);
    }

    void gazeAt(LivingEntity other) {
        Sight.Aim aim = Sight.aim(eye(), other.getEyePosition(), getYRot());
        setHead(Math.clamp(Mth.wrapDegrees(aim.yaw() - getYRot()), -75, 75), Math.clamp(aim.pitch(), -45, 45), 0);
    }

    void fleeFamily(Vec3 villagerPosition) {
        birthplace = villagerPosition;
        potatoesPending = true;
        flee(Flight.FAMILY, villagerPosition);
        voice(Content.BREED);
    }

    // ---- Running away ----

    private void flee(Flight reason, Vec3 threat) {
        flight = reason;
        closeTrade();
        stopRoaming();
        resetPose();
        setDeltaMovement(Vec3.ZERO);
        escape = new Escape(this, threat);
        setState(State.FLEE);
    }

    private void tickFlight(ServerLevel level) {
        int tick = tickCount;
        int elapsed = tick - escape.start;
        Vec3 position = position();
        double progress = escape.along(position);
        // Vanish before running into chunks where it would freeze in place.
        boolean done = !level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(position.add(escape.forward.scale(1.5))));
        if (flight == Flight.FAMILY) {
            escape.advance(progress, tick);
            done |= elapsed >= 9 && tick - escape.lastAdvance >= 20 || progress >= FAMILY_DISTANCE || elapsed >= 520;
            if (potatoesPending && (done || elapsed >= 30 || position.distanceTo(birthplace) > 3.6)) dropPotatoes(level, position);
        } else {
            double distance = Math.max(progress, position.subtract(escape.from).horizontalDistance());
            escape.advance(distance, tick);
            int stalled = tick - escape.lastAdvance;
            done |= distance >= SCAM_DISTANCE || elapsed >= 20 && stalled >= 100 || elapsed >= 600;
            // Hop over one-block steps, and pick a new heading if that does not help.
            if (!done && elapsed >= 12 && stalled >= 14) {
                if (onGround() && getDeltaMovement().horizontalDistance() < 0.14) {
                    push(escape.forward.x * 0.24, 0.44, escape.forward.z * 0.24);
                }
                if (stalled == 24) escape.steer(this, escape.from);
            }
        }
        if (done) {
            evaporate(level, position);
            discard();
        } else {
            escape.step(this);
        }
    }

    private void dropPotatoes(ServerLevel level, Vec3 at) {
        potatoesPending = false;
        level.addFreshEntity(new ItemEntity(level, at.x, at.y + 0.31, at.z, new ItemStack(Items.POTATO, 5)));
    }

    private static void evaporate(ServerLevel level, Vec3 at) {
        for (double y : new double[] {0.35, 1.05, 1.80, 2.45, 3.05}) {
            level.sendParticles(Content.EVAPORATE, at.x, at.y + y, at.z, 14, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + y, at.z, 1, 0, 0, 0, 0);
            if (y > 0.9 && y < 2.6) level.sendParticles(ParticleTypes.POOF, at.x, at.y + y, at.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1, 1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHULKER_TELEPORT, SoundSource.NEUTRAL, 1, 1);
    }

    // ---- Trade scam ----

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isAngel() || flight != Flight.NONE || state() == State.FLEE || tradingPlayer != null
            || !level().isClientSide() && FamilyEvent.owns(this)) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide()) {
            openTrade(player);
        }
        return InteractionResult.SUCCESS;
    }

    public void openTrade(Player player) {
        customer = player;
        customerUntil = tickCount + CUSTOMER_TICKS;
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
    }

    /** A lightstick the customer already had is taken as well. */
    private void watchCustomer(ServerLevel level) {
        if (tickCount > customerUntil || flight != Flight.NONE || isAngel() || customer.isRemoved() || customer.level() != level
            || distanceToSqr(customer) > CUSTOMER_RANGE * CUSTOMER_RANGE) {
            customer = null;
            return;
        }
        boolean caught = customer.containerMenu.getCarried().is(Content.LIGHTSTICK) || !droppedLightsticks(level, customer, 6).isEmpty();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) caught |= customer.getInventory().getItem(i).is(Content.LIGHTSTICK);
        if (caught) scam(level, customer);
    }

    private static List<ItemEntity> droppedLightsticks(ServerLevel level, Player player, double range) {
        return level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(range),
            drop -> drop.getItem().is(Content.LIGHTSTICK) && drop.distanceToSqr(player) <= range * range);
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (level() instanceof ServerLevel level && tradingPlayer != null && flight == Flight.NONE) scam(level, tradingPlayer);
    }

    private void scam(ServerLevel level, Player player) {
        FamilyEvent.cancel(this);
        customer = null;
        scammed = player;
        stripUntil = tickCount + 40;
        flee(Flight.SCAM, scammed.position());
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1, 1);
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.7, getZ(), 1, 0, 0, 0, 0);
    }

    /** The lightstick never stays with the buyer: cursor, inventory (not the off hand) and nearby drops are all cleared. */
    private void stripLightsticks(ServerLevel level) {
        if (tickCount > stripUntil || scammed.isRemoved()) {
            scammed = null;
            return;
        }
        var inventory = scammed.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (inventory.getItem(i).is(Content.LIGHTSTICK)) inventory.setItem(i, ItemStack.EMPTY);
        }
        if (scammed.containerMenu.getCarried().is(Content.LIGHTSTICK)) scammed.containerMenu.setCarried(ItemStack.EMPTY);
        for (ItemEntity drop : droppedLightsticks(level, scammed, 8)) drop.discard();
    }

    private void closeTrade() {
        Player player = tradingPlayer;
        tradingPlayer = null;
        if (player instanceof ServerPlayer server) server.closeContainer();
    }

    @Override
    public void setTradingPlayer(Player player) {
        tradingPlayer = player;
    }

    @Override
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (offers == null) {
            offers = new MerchantOffers();
            ItemCost stack = new ItemCost(Items.EMERALD_BLOCK, 64);
            offers.add(new MerchantOffer(stack, Optional.of(stack), new ItemStack(Content.LIGHTSTICK), 1, 0, 0));
        }
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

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
        return level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return tradingPlayer == player && isAlive() && distanceToSqr(player) <= 64;
    }

    // ---- Persistence ----

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putBoolean("Angel", isAngel());
        out.putBoolean("Fleeing", flight != Flight.NONE || interrupted);
        out.putBoolean("PotatoesPending", potatoesPending);
        out.storeNullable("Home", Vec3.CODEC, home);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        boolean wasAngel = in.getBooleanOr("Angel", false);
        entityData.set(ANGEL, wasAngel);
        setNoGravity(wasAngel);
        if (wasAngel) setState(State.ANGEL_HOVER);
        interrupted = in.getBooleanOr("Fleeing", false);
        potatoesPending = in.getBooleanOr("PotatoesPending", false);
        home = in.read("Home", Vec3.CODEC).orElse(null);
    }
}
