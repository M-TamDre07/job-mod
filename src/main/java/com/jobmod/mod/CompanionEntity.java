package com.jobmod.mod;

import com.jobmod.core.CharacterId;
import com.jobmod.core.HireContract;
import com.jobmod.core.Personality;
import com.jobmod.core.Safety;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.item.FoodComponent;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Job dan Taska: satu kelas, dibedakan oleh tipe entitasnya. */
public class CompanionEntity extends PathAwareEntity {
    public enum Mode { WANDER, FOLLOW, STAY, CHOP, FARM, TORCH, COLLECT }
    public static final int BACKPACK_SIZE = 72;
    private final SimpleInventory backpack = new SimpleInventory(BACKPACK_SIZE);
    private Mode mode = Mode.WANDER;
    private UUID owner;
    private String ownerName = "";
    private long hireExpiresAt;
    private long lastHireTransactionTick = -1_000L;
    private boolean leaving;
    private int leaveTicksRemaining;
    private UUID worldIdentity;
    private String note = "";
    private int combatTicks;
    private long safetyOverrideUntil;
    long lastTotemTick = -100_000;
    long lastGiftTick = -100_000;
    private final Deque<Task> tasks = new ArrayDeque<>();
    private Item holding = Items.AIR;
    private int hunger = 20, lastMeal = -200;
    private float exhaustion;
    boolean useBow;

    public static final int IDLE = 0, WORKING = 1, RESTING = 2, WAVING = 3, DEPARTING = 4;
    private static final TrackedData<Integer> ANIM =
            DataTracker.registerData(CompanionEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final ChunkTicketType<ChunkPos> TICKET =
            ChunkTicketType.create("job_mod", Comparator.comparingLong(ChunkPos::toLong), 100);
    record Placed(BlockPos pos, Block block) {}
    private final List<Placed> placed = new ArrayList<>();
    private BlockPos camp;
    private UUID horse;
    private int waveTicks;
    private long lastSawOwner = -100_000;
    private long lastSocialTick = -1_000_000;
    private String lastSocialKey = "";

    public CompanionEntity(EntityType<? extends CompanionEntity> type, World world) {
        super(type, world);
        setPersistent();
        for (EquipmentSlot slot : EquipmentSlot.values()) setEquipmentDropChance(slot, 0.0f);
    }
    @Override
    protected void initDataTracker() { super.initDataTracker(); dataTracker.startTracking(ANIM, IDLE); }
    public int animation() { return dataTracker.get(ANIM); }
    void wave() { waveTicks = 40; }

    public static DefaultAttributeContainer.Builder attributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0);
    }
    public CharacterId characterId() { return getType() == ModContent.TASKA ? CharacterId.TASKA : CharacterId.JOB; }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new CombatGoal(this));
        goalSelector.add(2, new TaskGoal(this));
        goalSelector.add(2, new WorkGoal(this));
        goalSelector.add(3, new FollowOwnerGoal());
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.8) {
            @Override public boolean canStart() { return mode == Mode.WANDER && tasks.isEmpty() && super.canStart(); }
        });
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
        goalSelector.add(9, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this, PlayerEntity.class, CompanionEntity.class) {
            @Override public boolean canStart() { return !isSafetyOverrideActive() && super.canStart(); }
        });
        targetSelector.add(2, new ActiveTargetGoal<>(this, HostileEntity.class, 10, true, false,
                e -> !isSafetyOverrideActive()
                        && (!(e instanceof CreeperEntity) || (has(Items.BOW) && has(Items.ARROW))));
    }

    @Override public void tickMovement() { tickHandSwing(); super.tickMovement(); }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld world) || Services.registry() == null) return;
        if (!Services.registry().claim(this)) { discard(); return; }
        if (!Services.isOperational()) {
            if (mode != Mode.STAY) setMode(Mode.STAY);
            setTarget(null);
            return;
        }
        if (characterId() == CharacterId.TASKA && !Services.config().twinEnabled) { retire(world); return; }
        if (leaving) {
            if (leaveTicksRemaining % 8 == 0) {
                world.spawnParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 10, 0.35, 0.55, 0.35, 0.08);
            }
            if (--leaveTicksRemaining <= 0) {
                owner = null;
                ownerName = "";
                hireExpiresAt = 0;
                discard();
            }
            return;
        }
        if (owner != null && hireExpiresAt <= 0) {
            owner = null;
            ownerName = "";
            mode = Mode.WANDER;
            clearTasks();
        }
        if (owner != null && world.getTime() >= hireExpiresAt) {
            beginDeparture(world);
            return;
        }
        if (!hasActiveHire() && !leaving && (hasTasks() || mode != Mode.WANDER)) {
            clearTasks();
            mode = Mode.WANDER;
            getNavigation().stop();
        }
        if (waveTicks > 0) waveTicks--;
        if (age % 10 == 0) animate(world);
        if (age % 20 == 0) { greet(world); nameplate(); leadHorse(world); }
        WorldAwareness.tick(this, world);
        if (age % 40 == 0 && (hasTasks() || camp != null)) {
            ChunkPos chunk = new ChunkPos(getBlockPos());
            world.getChunkManager().addTicket(TICKET, chunk, 2, chunk);
        }
        if (isSafetyOverrideActive()) {
            setTarget(null);
            combatTicks = 0;
        } else {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) combatTicks = 100;
            else if (combatTicks > 0) combatTicks--;
        }
        if (age % 10 == 0) { defendOwner(world); refreshLoadout(); }
        if (age % 40 == 0 && (hunger <= 14 || getHealth() < getMaxHealth() - 4)) eat();
        if (age % 100 == 0) {
            if (hunger > 6) heal(1.0f);
            Services.registry().update(this, world);
        }
    }

    private void animate(ServerWorld world) {
        int next = waveTicks > 0 ? WAVING : resting(world) ? RESTING
                : hasTasks() && getNavigation().isIdle() ? WORKING : IDLE;
        if (next != animation()) dataTracker.set(ANIM, next);
        if (next == RESTING && age % 40 == 0) heal(1.0f);
    }
    private boolean resting(ServerWorld world) {
        long time = world.getTimeOfDay() % 24000;
        return camp != null && !hasTasks() && !inCombat() && time >= 13000 && time < 23000
                && camp.isWithinDistance(getBlockPos(), 5) && getNavigation().isIdle();
    }
    private void greet(ServerWorld world) {
        PlayerEntity player = !hasActiveHire() || owner == null ? null : world.getPlayerByUuid(owner);
        if (player == null || squaredDistanceTo(player) > 256) return;
        long now = world.getTime();
        if (squaredDistanceTo(player) <= 36) {
            if (now - lastSawOwner > 6000 && !inCombat()) {
                wave();
                getLookControl().lookAt(player, 30, 30);
                say("Hai, " + player.getGameProfile().getName() + "! " + (hunger <= 6 ? "Aku lapar, ada makanan?"
                        : getHealth() < getMaxHealth() / 2 ? "Aku agak terluka." : "Senang kamu kembali."));
            }
            lastSawOwner = now;
        }
    }
    private void nameplate() {
        Task task = currentTask();
        String text = characterId().displayName + (task == null ? "" : " | " + task.describe() + " " + task.progress())
                + (animation() == RESTING ? " | istirahat" : leaving ? " | pamit" : "");
        if (getCustomName() == null || !getCustomName().getString().equals(text)) setCustomName(Text.literal(text));
    }

    /** Taska dinonaktifkan: barangnya dipindahkan ke Job dulu, baru ia dilepas. */
    private void retire(ServerWorld world) {
        if (age % 40 != 0) return;
        if (mode != Mode.STAY) setMode(Mode.STAY);
        setTarget(null);
        CompanionEntity job = Services.find(world.getServer(), CharacterId.JOB);
        if (job == null || (owner != null && !owner.equals(job.owner()))) return;
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.getStack(i);
            if (!stack.isEmpty()) backpack.setStack(i, job.backpack().addStack(stack));
        }
        if (usedSlots() > 0) return;
        if (Services.database() != null) Services.database().mergeSkills(CharacterId.TASKA, CharacterId.JOB);
        job.say("Barang dan keahlian Taska sekarang kubawa.");
        discard();
    }

    boolean hasCamp() { return camp != null; }
    BlockPos camp() { return camp; }
    void setCamp(BlockPos pos) { camp = pos; if (pos == null) placed.clear(); }
    void rememberPlaced(BlockPos pos, Block block) { placed.add(new Placed(pos.toImmutable(), block)); }
    Placed lastPlaced() { return placed.isEmpty() ? null : placed.get(placed.size() - 1); }
    void forgetLastPlaced() { if (!placed.isEmpty()) placed.remove(placed.size() - 1); }
    void adopt(UUID id) { horse = id; }

    private void leadHorse(ServerWorld world) {
        if (!hasActiveHire() || horse == null || !(world.getEntity(horse) instanceof AbstractHorseEntity h) || !h.isAlive()
                || h.hasPassengers() || h.isLeashed() || mode == Mode.STAY) return;
        double d = squaredDistanceTo(h);
        if (d > 1600 && isOnGround()) h.requestTeleport(getX(), getY(), getZ());
        else if (d > 16) h.getNavigation().startMovingTo(this, 1.25);
    }
    float speedFactor(String skill) { return 1.0f - Math.min(0.4f, 0.04f * (Services.level(this, skill) - 1)); }
    String activity() {
        Task task = currentTask();
        if (task != null) return task.describe() + " " + task.progress();
        if (inCombat()) return "bertarung";
        if (animation() == RESTING) return "istirahat di kemah";
        return switch (mode) {
            case FOLLOW -> "mengikuti";
            case STAY -> "menunggu";
            case CHOP -> "menebang";
            case FARM -> "bertani";
            case TORCH -> "memasang obor";
            case COLLECT -> "memungut barang";
            default -> "menjelajah";
        };
    }

    private void refreshLoadout() {
        boolean fight = combatTicks > 0;
        wear(EquipmentSlot.HEAD, fight ? Items.NETHERITE_HELMET : Items.AIR);
        wear(EquipmentSlot.CHEST, fight ? Items.NETHERITE_CHESTPLATE : Items.AIR);
        wear(EquipmentSlot.LEGS, fight ? Items.NETHERITE_LEGGINGS : Items.AIR);
        wear(EquipmentSlot.FEET, fight ? Items.NETHERITE_BOOTS : Items.AIR);
        Item tool = fight ? (useBow ? Items.BOW : Items.NETHERITE_SWORD)
                : !tasks.isEmpty() || mode == Mode.CHOP || mode == Mode.FARM ? holding
                : mode == Mode.TORCH ? Items.TORCH : Items.AIR;
        wear(EquipmentSlot.MAINHAND, tool);
        wear(EquipmentSlot.OFFHAND, fight && has(Items.SHIELD) ? Items.SHIELD : Items.AIR);
    }
    private void defendOwner(ServerWorld world) {
        if (isSafetyOverrideActive() || !hasActiveHire() || owner == null || getTarget() != null) return;
        PlayerEntity player = world.getPlayerByUuid(owner);
        if (player == null || squaredDistanceTo(player) > 576) return;
        LivingEntity attacker = player.getAttacker();
        if (attacker instanceof HostileEntity && attacker.isAlive()) setTarget(attacker);
    }
    void hold(ItemStack stack) {
        holding = stack.isEmpty() ? Items.AIR : stack.getItem();
        wear(EquipmentSlot.MAINHAND, holding);
    }
    public Personality personality() { return Services.config().personality(characterId()); }
    ItemStack stack(Item item) {
        for (int i = 0; i < backpack.size(); i++) if (backpack.getStack(i).isOf(item)) return backpack.getStack(i);
        return ItemStack.EMPTY;
    }
    boolean has(Item item) { return !stack(item).isEmpty(); }
    int take(Item item, int amount) {
        int left = amount;
        for (int i = 0; i < backpack.size() && left > 0; i++) {
            ItemStack stack = backpack.getStack(i);
            if (!stack.isOf(item)) continue;
            int n = Math.min(left, stack.getCount()); stack.decrement(n); left -= n;
        }
        backpack.markDirty();
        return amount - left;
    }
    int freeSlots() { return backpack.size() - usedSlots(); }
    Map<String, Integer> inventoryMap() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.getStack(i);
            if (!stack.isEmpty() && Registries.ITEM.getId(stack.getItem()).getNamespace().equals("minecraft"))
                map.merge(Registries.ITEM.getId(stack.getItem()).getPath(), stack.getCount(), Integer::sum);
        }
        return map;
    }
    ItemStack bestTool(BlockState state) {
        ItemStack best = ItemStack.EMPTY;
        float score = 1.0f;
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.getStack(i);
            float s = stack.getMiningSpeedMultiplier(state) + (state.isToolRequired() && stack.isSuitableFor(state) ? 1000 : 0);
            if (stack.isDamageable() && s > score) { best = stack; score = s; }
        }
        return best;
    }
    void wearOut(ItemStack stack) {
        if (!stack.isDamageable()) return;
        if (stack.damage(1, getRandom(), null)) {
            say("Alatku patah: " + Registries.ITEM.getId(stack.getItem()).getPath() + ".");
            stack.decrement(1); holding = Items.AIR;
        }
    }
    void exhaust(float amount) {
        exhaustion += amount;
        if (exhaustion >= 4 && hunger > 0) { exhaustion -= 4; hunger--; }
    }
    int hunger() { return hunger; }
    void feed(int points) { hunger = Math.min(20, hunger + points); }
    void eat() {
        if (age - lastMeal < 100) return;
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.getStack(i);
            FoodComponent food = stack.getItem().getFoodComponent();
            if (stack.isEmpty() || food == null || !food.getStatusEffects().isEmpty()) continue;
            lastMeal = age; hunger = Math.min(20, hunger + food.getHunger());
            heal(food.getHunger() / 2.0f); stack.decrement(1);
            playSound(SoundEvents.ENTITY_GENERIC_EAT, 1.0f, 1.0f);
            return;
        }
    }

    boolean hasTasks() { return !tasks.isEmpty(); }
    Task currentTask() { return tasks.peek(); }
    void queue(Task task) { tasks.add(task); }
    void doFirst(Task task) {
        if (tasks.size() >= 6) throw new TaskFailed("Rantai tugasnya terlalu panjang");
        tasks.addFirst(task);
    }
    void finish(Task task) { tasks.remove(task); }
    void clearTasks() { tasks.clear(); holding = Items.AIR; }
    boolean markSocialNotice(String key, long now, long cooldown) {
        if (now - lastSocialTick < 100) return false;
        if (key.equals(lastSocialKey) && now - lastSocialTick < cooldown) return false;
        lastSocialKey = key;
        lastSocialTick = now;
        return true;
    }
    void say(String text) {
        if (owner == null || getServer() == null) return;
        ServerPlayerEntity player = getServer().getPlayerManager().getPlayer(owner);
        if (player != null) ServerNet.speak(player, characterId(), text);
    }
    private void wear(EquipmentSlot slot, Item item) {
        if (!getEquippedStack(slot).isOf(item)) equipStack(slot, new ItemStack(item));
    }
    public boolean inCombat() { return combatTicks > 0; }

    /** Temporary defensive override; no new targets are acquired during this window. */
    boolean isSafetyOverrideActive() {
        return getWorld().getTime() < safetyOverrideUntil;
    }

    void retreatToOwner(long durationTicks) {
        safetyOverrideUntil = Math.max(safetyOverrideUntil,
                getWorld().getTime() + Math.max(40, Math.min(1200, durationTicks)));
        combatTicks = 0;
        setTarget(null);
        setMode(owner != null && hasActiveHire() ? Mode.FOLLOW : Mode.STAY);
    }

    void holdPositionForSafety(long durationTicks) {
        safetyOverrideUntil = Math.max(safetyOverrideUntil,
                getWorld().getTime() + Math.max(40, Math.min(1200, durationTicks)));
        combatTicks = 0;
        setTarget(null);
        setMode(Mode.STAY);
    }

    public Mode mode() { return mode; }
    public void setMode(Mode newMode) {
        clearTasks(); mode = newMode; note = ""; getNavigation().stop();
    }
    public String note() { return note; }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public long hireExpiresAt() { return hireExpiresAt; }
    public boolean isLeaving() { return leaving; }
    public boolean hasActiveHire() {
        return !leaving && HireContract.active(owner, hireExpiresAt, getWorld().getTime());
    }
    public long hireTicksRemaining() {
        return hasActiveHire() ? Math.max(0, hireExpiresAt - getWorld().getTime()) : 0;
    }
    public boolean isOwner(PlayerEntity player) {
        return player != null && hasActiveHire() && player.getUuid().equals(owner);
    }
    boolean canTransactHire(long now) { return !leaving && now - lastHireTransactionTick >= 10; }
    void markHireTransaction(long now) { lastHireTransactionTick = now; }
    void startHire(PlayerEntity player, long expiry) {
        owner = player.getUuid();
        ownerName = player.getGameProfile().getName();
        hireExpiresAt = expiry;
        leaving = false;
        leaveTicksRemaining = 0;
        setMode(Mode.FOLLOW);
    }
    void extendHire(long expiry) { hireExpiresAt = expiry; }
    boolean bindWorldIdentity(UUID identity) {
        if (worldIdentity == null) {
            worldIdentity = identity;
            return true;
        }
        return worldIdentity.equals(identity);
    }
    private void beginDeparture(ServerWorld world) {
        if (leaving) return;
        leaving = true;
        leaveTicksRemaining = 60;
        setTarget(null);
        clearTasks();
        mode = Mode.STAY;
        getNavigation().stop();
        dataTracker.set(ANIM, DEPARTING);
        say("Masa sewaku sudah selesai. Terima kasih, aku pamit dulu.");
        ServerPlayerEntity player = owner == null ? null : world.getServer().getPlayerManager().getPlayer(owner);
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.removeStack(i);
            if (stack.isEmpty()) continue;
            if (player != null) player.getInventory().offerOrDrop(stack);
            else dropStack(stack);
        }
        if (player != null) player.sendMessage(Text.literal(characterId().displayName + " berpamitan karena kontrak sewanya berakhir."), true);
        world.spawnParticles(ParticleTypes.PORTAL, getX(), getY() + 1.0, getZ(), 18, 0.45, 0.7, 0.45, 0.08);
    }
    public SimpleInventory backpack() { return backpack; }
    public int usedSlots() {
        int used = 0;
        for (int i = 0; i < backpack.size(); i++) if (!backpack.getStack(i).isEmpty()) used++;
        return used;
    }
    void store(ItemStack stack) {
        ItemStack rest = backpack.addStack(stack);
        if (rest.isEmpty()) return;
        fail("Ransel penuh");
        String id = Registries.ITEM.getId(rest.getItem()).getPath();
        boolean lava = BlockPos.findClosest(getBlockPos(), 4, 3,
                p -> getWorld().getFluidState(p).isIn(FluidTags.LAVA)).isPresent();
        PlayerEntity player = owner == null ? null : getWorld().getPlayerByUuid(owner);
        if (player != null && (lava || Safety.valuable(id))) player.getInventory().offerOrDrop(rest);
        else dropStack(rest);
    }
    void fail(String reason) {
        if (reason.equals(note)) return;
        note = reason;
        Services.remember(this, "gagal", reason, false);
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
        if (player instanceof ServerPlayerEntity serverPlayer) Interactions.use(this, serverPlayer);
        return ActionResult.success(getWorld().isClient);
    }
    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean hit = super.damage(source, amount);
        if (hit && source.getAttacker() instanceof ServerPlayerEntity player && !player.isCreative())
            Services.trust(player, -8, "Memukul " + characterId().displayName);
        return hit;
    }
    @Override
    public boolean onKilledOther(ServerWorld world, LivingEntity other) {
        Services.reward(this, "combat_defense", 8);
        Services.remember(this, "tempur", "Mengalahkan " + other.getType().getName().getString(), true);
        return super.onKilledOther(world, other);
    }
    @Override public boolean canImmediatelyDespawn(double distanceSquared) { return false; }
    @Override public boolean cannotDespawn() { return true; }

    @Override
    public void remove(RemovalReason reason) {
        if (!getWorld().isClient && Services.registry() != null) {
            if (reason.shouldDestroy()) Services.registry().release(this);
            else if (reason == RemovalReason.UNLOADED_TO_CHUNK) {
                Services.registry().releaseRuntime(this);
                Services.registry().update(this, (ServerWorld) getWorld());
            }
        }
        super.remove(reason);
    }
    @Override
    protected void dropInventory() {
        super.dropInventory();
        for (int i = 0; i < backpack.size(); i++) if (!backpack.getStack(i).isEmpty()) dropStack(backpack.removeStack(i));
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("Mode", mode.name());
        if (owner != null) nbt.putUuid("JobOwner", owner);
        nbt.putString("JobOwnerName", ownerName);
        if (hireExpiresAt > 0) nbt.putLong("HireExpiresAt", hireExpiresAt);
        nbt.putBoolean("Leaving", leaving);
        nbt.putInt("LeaveTicksRemaining", leaveTicksRemaining);
        if (worldIdentity != null) nbt.putUuid("JobWorldIdentity", worldIdentity);
        NbtList list = new NbtList();
        for (int i = 0; i < backpack.size(); i++) {
            ItemStack stack = backpack.getStack(i);
            if (stack.isEmpty()) continue;
            NbtCompound entry = stack.writeNbt(new NbtCompound());
            entry.putInt("Slot", i); list.add(entry);
        }
        nbt.put("Backpack", list);
        nbt.putInt("JobHunger", hunger);
        NbtList queue = new NbtList();
        for (Task task : tasks) queue.add(task.save());
        nbt.put("Tasks", queue);
        if (horse != null) nbt.putUuid("Horse", horse);
        if (camp != null) nbt.putLong("Camp", camp.asLong());
        NbtList blocks = new NbtList();
        for (Placed p : placed) {
            NbtCompound e = new NbtCompound();
            e.putLong("pos", p.pos().asLong());
            e.putString("block", Registries.BLOCK.getId(p.block()).toString());
            blocks.add(e);
        }
        nbt.put("CampBlocks", blocks);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        try { mode = Mode.valueOf(nbt.getString("Mode")); }
        catch (IllegalArgumentException e) { mode = Mode.WANDER; }
        if (nbt.containsUuid("JobOwner")) owner = nbt.getUuid("JobOwner");
        ownerName = nbt.getString("JobOwnerName");
        if (nbt.contains("HireExpiresAt")) hireExpiresAt = nbt.getLong("HireExpiresAt");
        else {
            // Save lama tidak memiliki kontrak: kepemilikan lama tidak menjadi akses gratis.
            owner = null;
            ownerName = "";
            hireExpiresAt = 0;
            mode = Mode.WANDER;
        }
        leaving = nbt.getBoolean("Leaving");
        leaveTicksRemaining = Math.max(0, Math.min(60, nbt.getInt("LeaveTicksRemaining")));
        worldIdentity = nbt.containsUuid("JobWorldIdentity") ? nbt.getUuid("JobWorldIdentity") : null;
        if (nbt.contains("JobHunger")) hunger = nbt.getInt("JobHunger");
        tasks.clear();
        NbtList queue = nbt.getList("Tasks", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < queue.size() && i < 16; i++) {
            Task task = Tasks.load(queue.getCompound(i));
            if (task != null) tasks.add(task);
        }
        horse = nbt.containsUuid("Horse") ? nbt.getUuid("Horse") : null;
        camp = nbt.contains("Camp") ? BlockPos.fromLong(nbt.getLong("Camp")) : null;
        placed.clear();
        NbtList blocks = nbt.getList("CampBlocks", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < blocks.size(); i++) {
            NbtCompound e = blocks.getCompound(i);
            rememberPlaced(BlockPos.fromLong(e.getLong("pos")), Registries.BLOCK.get(new Identifier(e.getString("block"))));
        }
        NbtList list = nbt.getList("Backpack", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            int slot = entry.getInt("Slot");
            if (slot >= 0 && slot < backpack.size()) backpack.setStack(slot, ItemStack.fromNbt(entry));
        }
    }

    private final class FollowOwnerGoal extends Goal {
        private PlayerEntity player;
        FollowOwnerGoal() { setControls(EnumSet.of(Control.MOVE)); }
        @Override
        public boolean canStart() {
            if (!hasActiveHire() || mode != Mode.FOLLOW || owner == null || !tasks.isEmpty()) return false;
            player = getWorld().getPlayerByUuid(owner);
            return player != null && !player.isSpectator() && squaredDistanceTo(player) > 16;
        }
        @Override
        public boolean shouldContinue() {
            return hasActiveHire() && mode == Mode.FOLLOW && tasks.isEmpty() && player.isAlive()
                    && player.getWorld() == getWorld() && squaredDistanceTo(player) > 9;
        }
        @Override
        public void tick() {
            getLookControl().lookAt(player, 30.0f, 30.0f);
            if (squaredDistanceTo(player) > 576 && player.isOnGround()) {
                requestTeleport(player.getX(), player.getY(), player.getZ());
                getNavigation().stop();
            } else if (age % 10 == 0 || getNavigation().isIdle()) getNavigation().startMovingTo(player, 1.2);
        }
        @Override public void stop() { getNavigation().stop(); }
    }
}