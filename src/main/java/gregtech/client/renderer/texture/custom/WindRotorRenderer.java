package gregtech.client.renderer.texture.custom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import codechicken.lib.lighting.LightModel;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.ColourMultiplier;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import codechicken.lib.vec.uv.IconTransformation;

@SideOnly(Side.CLIENT)
public final class WindRotorRenderer {

    private static final Vector3 VERTICAL_AXIS = new Vector3(0, 1, 0);
    private static final Vector3 ROTOR_AXIS = new Vector3(0, 0, 1);
    private static final int VERTICES_PER_BAR = 24;
    private static final CCModel ROTOR = createRotor();

    private WindRotorRenderer() {}

    public static void render(CCRenderState renderState, Matrix4 translation, EnumFacing front, float angle,
                              int color) {
        Matrix4 transform = translation.copy().translate(0.5, 0.5, 0.5)
                .rotate(Math.toRadians(-front.getHorizontalAngle()), VERTICAL_AXIS)
                .translate(0, 0, 0.5)
                .rotate(Math.toRadians(angle), ROTOR_AXIS);
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite("minecraft:blocks/iron_block");
        ROTOR.render(renderState, transform, new IconTransformation(sprite), new ColourMultiplier(color << 8 | 0xff));
    }

    private static CCModel createRotor() {
        CCModel model = CCModel.quadModel(2 * VERTICES_PER_BAR);
        model.generateBlock(0, 0.375, 0, 0, 0.625, 1, 0.125);
        // Stretch the geometry after generating the box so the UVs stay inside the texture.
        Matrix4 bar = new Matrix4().translate(-0.5, -2.3125, 0.02).scale(1, 4.625, 1);
        model.apply(bar, 0, 0, VERTICES_PER_BAR);
        // Offset the second bar by half its thickness so the surfaces do not flicker at the joint.
        Matrix4 crossbar = new Matrix4().translate(0, 0, 0.0625).rotate(Math.PI / 2, ROTOR_AXIS);
        model.apply(crossbar, 0, VERTICES_PER_BAR, VERTICES_PER_BAR);
        return model.computeNormals().computeLighting(LightModel.standardLightModel);
    }
}
