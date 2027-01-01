package com.minecraftwars.armybattles.client.renderer;

import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;


public final class SwordsmanRenderer
        extends HumanoidMobRenderer<Swordsman, AvatarRenderState, PlayerModel> {
    public SwordsmanRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState renderState) {
        return renderState.skin.body().texturePath();
    }

    @Override
    protected boolean shouldShowName(Swordsman entity, double distanceToCameraSq) {
        return distanceToCameraSq < 64.0 * 64.0;
    }

    @Override
    protected Component getNameTag(Swordsman entity) {
        PlayerTeam team = entity.getTeam();
        int color = team == null
                ? TeamColor.WHITE.rgb()
                : entity.getTeamColor();
        int segmentCount = 10;
        int filledSegments = Math.max(0, Math.min(segmentCount,
                (int) Math.ceil(entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()) * segmentCount)));

        MutableComponent bar = Component.literal("█".repeat(filledSegments))
                .withStyle(Style.EMPTY.withColor(color));
        if (filledSegments < segmentCount) {
            bar.append(Component.literal("█".repeat(segmentCount - filledSegments))
                    .withStyle(Style.EMPTY.withColor(0x454545)));
        }

        return bar;
    }
}
