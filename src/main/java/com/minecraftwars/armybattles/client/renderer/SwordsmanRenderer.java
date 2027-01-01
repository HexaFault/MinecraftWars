package com.minecraftwars.armybattles.client.renderer;

import com.minecraftwars.armybattles.entity.Swordsman;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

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
}
