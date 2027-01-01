package com.minecraftwars.armybattles.entity;

import com.minecraftwars.armybattles.army.ArmyTeams;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
    private Order order = Order.HOLD;
    private BlockPos attackOrigin = BlockPos.ZERO;

    public Swordsman(EntityType<? extends Swordsman> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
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
            this.goalSelector.addGoal(1, new HoldPositionGoal(this));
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

        public void setArmyIdentity(UUID ownerId, UUID armyId, String defaultArmyName) {
            this.ownerId = ownerId;
            this.armyId = armyId;
            this.synchronizeArmyMembership(defaultArmyName);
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
            if (order == Order.ATTACK) {
                this.attackOrigin = this.blockPosition();
            } else {
                this.setTarget(null);
                this.getNavigation().stop();
                this.setAggressive(false);
            }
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
            output.putString("ArmyOrder", this.order.name());
            output.putInt("AttackOriginX", this.attackOrigin.getX());
            output.putInt("AttackOriginY", this.attackOrigin.getY());
            output.putInt("AttackOriginZ", this.attackOrigin.getZ());
        }

        @Override
        protected void readAdditionalSaveData(ValueInput input) {
            super.readAdditionalSaveData(input);
            this.ownerId = input.read("ArmyOwner", UUIDUtil.CODEC).orElse(null);
            this.armyId = input.read("ArmyId", UUIDUtil.CODEC).orElse(this.ownerId);
            this.order = switch (input.getStringOr("ArmyOrder", "HOLD")) {
                case "FOLLOW" -> Order.FOLLOW;
                case "ATTACK" -> Order.ATTACK;
                default -> Order.HOLD;
            };
            this.attackOrigin = new BlockPos(
                    input.getIntOr("AttackOriginX", this.blockPosition().getX()),
                    input.getIntOr("AttackOriginY", this.blockPosition().getY()),
                    input.getIntOr("AttackOriginZ", this.blockPosition().getZ())
            );
            if (this.ownerId != null && this.armyId != null) {
                this.synchronizeArmyMembership("Army " + this.ownerId.toString().substring(0, 8));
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
            ATTACK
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
                if (this.swordsman.order != Order.FOLLOW || this.swordsman.ownerId == null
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
                return this.swordsman.order == Order.FOLLOW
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
