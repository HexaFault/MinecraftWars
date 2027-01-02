package com.minecraftwars.armybattles.entity;

import com.minecraftwars.armybattles.army.ArmyTeams;
import com.minecraftwars.armybattles.army.ArmyNames;
import com.minecraftwars.armybattles.army.ArmyTeamSavedData;
import com.minecraftwars.armybattles.config.ArmyConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.scores.PlayerTeam;

import java.util.EnumSet;
import java.util.UUID;

public final class Swordsman extends PathfinderMob {
    private static final double MAX_PURSUIT_DISTANCE = 32.0;

    private UUID ownerId;
    private UUID armyId;
    private UUID armyTeamId;
    private String soldierName;
    private Order order = Order.HOLD;
    private BlockPos attackOrigin = BlockPos.ZERO;
    private BlockPos retaliationOrigin = BlockPos.ZERO;
    private LivingEntity retaliationTarget;
    private long nextRegenerationGameTime = -1L;

    public Swordsman(EntityType<? extends Swordsman> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                    .add(Attributes.FOLLOW_RANGE, 24.0)
                    .add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void registerGoals() {
            this.targetSelector.addGoal(0, new RetaliationTargetGoal(this));
            this.goalSelector.addGoal(1, new HoldPositionGoal(this));
            this.goalSelector.addGoal(0, new MeleeAttackGoal(this, 1.0, true) {
                private int stalledPathTicks;

                @Override
                public boolean canUse() {
                    if (!Swordsman.this.hasValidRetaliationTarget()) {
                        return false;
                    }
                    return super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return Swordsman.this.hasValidRetaliationTarget()
                            && Swordsman.this.isWithinRetaliationDistance()
                            && super.canContinueToUse();
                }

                @Override
                public void start() {
                    this.stalledPathTicks = 0;
                    super.start();
                }

                @Override
                public void tick() {
                    super.tick();
                    LivingEntity target = Swordsman.this.getTarget();
                    if (target == null
                            || Swordsman.this.isWithinMeleeAttackRange(target)
                            || !Swordsman.this.getNavigation().isDone()) {
                        this.stalledPathTicks = 0;
                    } else if (++this.stalledPathTicks >= 40) {
                        Swordsman.this.clearRetaliation();
                    }
                }
            });
            this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
                @Override
                public boolean canUse() {
                    return Swordsman.this.order == Order.ATTACK
                            && Swordsman.this.isWithinPursuitDistance()
                            && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return Swordsman.this.order == Order.ATTACK
                            && Swordsman.this.isWithinPursuitDistance()
                            && super.canContinueToUse();
                }
            });
            this.goalSelector.addGoal(3, new FollowCommanderGoal(this));
            this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
            this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

            this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                    this,
                    Swordsman.class,
                    10,
                    true,
                    false,
                    (target, level) -> target instanceof Swordsman enemy
                            && Swordsman.this.order == Order.ATTACK
                            && enemy.armyId != null
                            && !enemy.armyId.equals(Swordsman.this.armyId)
                            && !Swordsman.this.isAlliedTo(enemy)
                            && enemy.isAlive()
            ) {
                @Override
                public boolean canUse() {
                    return Swordsman.this.order == Order.ATTACK
                            && Swordsman.this.isWithinPursuitDistance()
                            && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return Swordsman.this.order == Order.ATTACK
                            && Swordsman.this.isWithinPursuitDistance()
                            && super.canContinueToUse();
                }
            });
        }

        public UUID getOwnerId() {
            return this.ownerId;
        }

            public UUID getArmyId() {
                return this.armyId;
            }

            public UUID getArmyTeamId() {
                return this.armyTeamId;
            }

            public String getSoldierName() {
                return this.soldierName != null
                        ? this.soldierName
                        : this.getCustomName() == null ? null : this.getCustomName().getString();
            }

            public void setSoldierName(String soldierName) {
                this.soldierName = soldierName;
                this.setCustomName(soldierName == null ? null : Component.literal(soldierName));
            }

        public void setArmyIdentity(UUID ownerId, UUID armyId, String defaultArmyName) {
            this.ownerId = ownerId;
            this.armyId = armyId;
            if (this.armyTeamId == null) {
                this.armyTeamId = ownerId;
            }
            this.synchronizeArmyMembership(defaultArmyName);
            if (this.level() instanceof ServerLevel serverLevel) {
                ArmyTeamSavedData.TeamData team =
                        ArmyTeamSavedData.get(serverLevel).getTeam(ownerId, this.armyTeamId);
                if (team == null) {
                    this.armyTeamId = ownerId;
                    team = ArmyTeamSavedData.get(serverLevel).getTeam(ownerId, ownerId);
                }
                if (team != null) {
                    this.setOrder(team.order());
                }
                ArmyNames.assign(this, serverLevel);
            }
        }

        public void assignToTeam(UUID teamId, Order teamOrder) {
            this.armyTeamId = teamId;
            this.setOrder(teamOrder);
        }

        private void synchronizeArmyMembership(String defaultArmyName) {
            if (this.armyId == null || !(this.level() instanceof ServerLevel level)) {
                return;
            }

            PlayerTeam armyTeam = ArmyTeams.getOrCreate(level, this.armyId, defaultArmyName);
            if (level.getScoreboard().getPlayersTeam(this.getScoreboardName()) != armyTeam) {
                level.getScoreboard().addPlayerToTeam(this.getScoreboardName(), armyTeam);
            }
        }

        public void setOrder(Order order) {
            this.order = order;
            this.clearRetaliation();
            if (order == Order.ATTACK) {
                this.attackOrigin = this.blockPosition();
            } else {
                this.setTarget(null);
                this.getNavigation().stop();
                this.setAggressive(false);
            }
        }

        public Order getOrder() {
            return this.order;
        }

        @Override
        public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            boolean hurt = super.hurtServer(level, source, damage);
            if (!hurt) {
                return false;
            }

            long gameTime = level.getGameTime();
            this.nextRegenerationGameTime = gameTime
                    + ArmyConfig.HEALTH_REGENERATION_DELAY_SECONDS.get() * 20L;

            if (this.order != Order.RETREAT
                    && source.getEntity() instanceof LivingEntity attacker
                    && this.isValidRetaliationTarget(attacker)) {
                this.retaliationTarget = attacker;
                this.retaliationOrigin = this.blockPosition();
                this.setTarget(attacker);
            }
            return true;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.level() instanceof ServerLevel level) {
                this.tickShieldUse();
                this.tickHealthRegeneration(level);
            }
        }

        private void tickShieldUse() {
            if (this.getTarget() != null
                    && this.getOffhandItem().is(Items.SHIELD)
                    && !this.isUsingItem()) {
                this.startUsingItem(InteractionHand.OFF_HAND);
            } else if ((this.getTarget() == null || !this.getOffhandItem().is(Items.SHIELD))
                    && this.isUsingItem()
                    && this.getUsedItemHand() == InteractionHand.OFF_HAND) {
                this.stopUsingItem();
            }
        }

        private void tickHealthRegeneration(ServerLevel level) {
            if (this.nextRegenerationGameTime < 0L
                    || level.getGameTime() < this.nextRegenerationGameTime
                    || this.getHealth() >= this.getMaxHealth()
                    || this.getTarget() != null
                    || this.hasValidRetaliationTarget()) {
                return;
            }

            this.heal(1.0F);
            if (this.getHealth() >= this.getMaxHealth()) {
                this.nextRegenerationGameTime = -1L;
                return;
            }
            this.nextRegenerationGameTime = level.getGameTime()
                    + ArmyConfig.HEALTH_REGENERATION_INTERVAL_SECONDS.get() * 20L;
        }

        private boolean isValidRetaliationTarget(LivingEntity target) {
            return target.isAlive()
                    && target.level() == this.level()
                    && target != this
                    && (this.ownerId == null || !this.ownerId.equals(target.getUUID()))
                    && !this.isAlliedTo(target)
                    && !(target instanceof Swordsman ally
                            && this.armyId != null
                            && this.armyId.equals(ally.armyId));
        }

        private boolean hasValidRetaliationTarget() {
            if (this.order == Order.RETREAT
                    || this.retaliationTarget == null
                    || !this.isValidRetaliationTarget(this.retaliationTarget)
                    || !this.isWithinRetaliationDistance()) {
                this.clearRetaliation();
                return false;
            }
            return true;
        }

        private boolean isWithinRetaliationDistance() {
            return this.retaliationOrigin.distToCenterSqr(this.position())
                    <= MAX_PURSUIT_DISTANCE * MAX_PURSUIT_DISTANCE;
        }

        private void clearRetaliation() {
            if (this.retaliationTarget != null && this.getTarget() == this.retaliationTarget) {
                this.setTarget(null);
            }
            this.retaliationTarget = null;
        }

        private boolean isWithinPursuitDistance() {
            return this.attackOrigin.distToCenterSqr(this.position())
                    <= MAX_PURSUIT_DISTANCE * MAX_PURSUIT_DISTANCE;
        }

        @Override
        protected void addAdditionalSaveData(ValueOutput output) {
            super.addAdditionalSaveData(output);
            if (this.ownerId != null) {
                output.store("ArmyOwner", UUIDUtil.CODEC, this.ownerId);
            }
            if (this.armyId != null) {
                output.store("ArmyId", UUIDUtil.CODEC, this.armyId);
            }
            if (this.armyTeamId != null) {
                output.store("ArmyTeamId", UUIDUtil.CODEC, this.armyTeamId);
            }
            if (this.soldierName != null) {
                output.putString("SoldierName", this.soldierName);
            }
            output.putString("ArmyOrder", this.order.name());
            output.putInt("AttackOriginX", this.attackOrigin.getX());
            output.putInt("AttackOriginY", this.attackOrigin.getY());
            output.putInt("AttackOriginZ", this.attackOrigin.getZ());
            if (this.nextRegenerationGameTime >= 0L) {
                output.putLong("NextRegenerationGameTime", this.nextRegenerationGameTime);
            }
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            this.ownerId = input.read("ArmyOwner", UUIDUtil.CODEC).orElse(null);
            this.armyId = input.read("ArmyId", UUIDUtil.CODEC).orElse(this.ownerId);
            UUID savedTeamId = input.read("ArmyTeamId", UUIDUtil.CODEC).orElse(null);
            this.armyTeamId = savedTeamId == null ? this.ownerId : savedTeamId;
            this.setSoldierName(input.getStringOr("SoldierName", null));
            this.order = switch (input.getStringOr("ArmyOrder", "HOLD")) {
                case "FOLLOW" -> Order.FOLLOW;
                case "ATTACK" -> Order.ATTACK;
                case "RETREAT" -> Order.RETREAT;
                default -> Order.HOLD;
            };
            this.attackOrigin = new BlockPos(
                    input.getIntOr("AttackOriginX", this.blockPosition().getX()),
                    input.getIntOr("AttackOriginY", this.blockPosition().getY()),
                    input.getIntOr("AttackOriginZ", this.blockPosition().getZ())
            );
            this.nextRegenerationGameTime = input.getLongOr("NextRegenerationGameTime", -1L);
            if (this.ownerId != null && this.armyId != null) {
                if (savedTeamId != null && this.level() instanceof ServerLevel serverLevel) {
                    ArmyTeamSavedData teamData = ArmyTeamSavedData.get(serverLevel);
                    ArmyTeamSavedData.TeamData team =
                            teamData.getTeam(this.ownerId, this.armyTeamId);
                    if (team == null) {
                        this.armyTeamId = this.ownerId;
                        team = teamData.getTeam(this.ownerId, this.ownerId);
                    }
                    if (team != null) {
                        this.setOrder(team.order());
                    }
                }
                this.synchronizeArmyMembership("Army " + this.ownerId.toString().substring(0, 8));
                if (this.level() instanceof ServerLevel serverLevel) {
                    ArmyNames.assign(this, serverLevel);
                }
            }
        }

        @Override
        public void onRemoval(RemovalReason reason) {
            super.onRemoval(reason);
            if (reason.shouldDestroy() && this.armyId != null) {
                this.level().getScoreboard().removePlayerFromTeam(this.getScoreboardName());
            }
        }

        public enum Order {
            FOLLOW,
            HOLD,
            ATTACK,
            RETREAT
        }

        private static final class RetaliationTargetGoal extends TargetGoal {
            private final Swordsman swordsman;

            private RetaliationTargetGoal(Swordsman swordsman) {
                super(swordsman, false, true);
                this.swordsman = swordsman;
                this.setFlags(EnumSet.of(Goal.Flag.TARGET));
            }

            @Override
            public boolean canUse() {
                if (!this.swordsman.hasValidRetaliationTarget()) {
                    return false;
                }
                LivingEntity attacker = this.swordsman.retaliationTarget;
                TargetingConditions conditions = TargetingConditions.forCombat()
                        .range(this.swordsman.getAttributeValue(Attributes.FOLLOW_RANGE))
                        .selector((target, level) ->
                                this.swordsman.isValidRetaliationTarget(target));
                if (!this.canAttack(attacker, conditions)) {
                    this.swordsman.clearRetaliation();
                    return false;
                }
                this.targetMob = attacker;
                return true;
            }

            @Override
            public boolean canContinueToUse() {
                return this.swordsman.hasValidRetaliationTarget()
                        && this.targetMob == this.swordsman.retaliationTarget
                        && super.canContinueToUse();
            }

            @Override
            public void start() {
                super.start();
                this.swordsman.setTarget(this.swordsman.retaliationTarget);
            }

            @Override
            public void stop() {
                LivingEntity stoppedTarget = this.targetMob;
                super.stop();
                if (stoppedTarget == this.swordsman.retaliationTarget) {
                    this.swordsman.clearRetaliation();
                }
            }
        }

        private static final class HoldPositionGoal extends Goal {
            private final Swordsman swordsman;

            private HoldPositionGoal(Swordsman swordsman) {
                this.swordsman = swordsman;
                this.setFlags(EnumSet.of(Goal.Flag.MOVE));
            }

            @Override
            public boolean canUse() {
                return this.swordsman.order == Order.HOLD;
            }

            @Override
            public boolean canContinueToUse() {
                return this.swordsman.order == Order.HOLD;
            }

            @Override
            public void start() {
                this.swordsman.getNavigation().stop();
            }

            @Override
            public void tick() {
                this.swordsman.getNavigation().stop();
            }
        }

        private static final class FollowCommanderGoal extends Goal {
            private final Swordsman swordsman;
            private ServerPlayer commander;
            private int recalculatePath;

            private FollowCommanderGoal(Swordsman swordsman) {
                this.swordsman = swordsman;
                this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
            }

            @Override
            public boolean canUse() {
                if ((this.swordsman.order != Order.FOLLOW
                        && this.swordsman.order != Order.RETREAT)
                        || this.swordsman.ownerId == null
                        || !(this.swordsman.level() instanceof ServerLevel level)) {
                    return false;
                }

                Player player = level.getPlayerByUUID(this.swordsman.ownerId);
                this.commander = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
                return this.commander != null
                        && this.commander.isAlive()
                        && this.swordsman.distanceToSqr(this.commander) > 9.0;
            }

            @Override
            public boolean canContinueToUse() {
                return (this.swordsman.order == Order.FOLLOW
                        || this.swordsman.order == Order.RETREAT)
                        && this.commander != null
                        && this.commander.isAlive()
                        && this.commander.level() == this.swordsman.level()
                        && this.swordsman.distanceToSqr(this.commander) > 4.0;
            }

            @Override
            public void start() {
                this.recalculatePath = 0;
            }

            @Override
            public void stop() {
                this.commander = null;
                this.swordsman.getNavigation().stop();
            }

            @Override
            public void tick() {
                if (this.commander == null) {
                    return;
                }
                this.swordsman.getLookControl().setLookAt(this.commander, 10.0F,
                        this.swordsman.getMaxHeadXRot());
                if (--this.recalculatePath <= 0) {
                    this.recalculatePath = 10;
                    this.swordsman.getNavigation().moveTo(this.commander, 1.0);
                }
            }
    }
}
