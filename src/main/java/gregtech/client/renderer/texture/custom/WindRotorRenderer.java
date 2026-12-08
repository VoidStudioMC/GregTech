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
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Vector3;
import codechicken.lib.vec.uv.IconTransformation;

@SideOnly(Side.CLIENT)
public final class WindRotorRenderer {

    private static final Vector3 VERTICAL_AXIS = new Vector3(0, 1, 0);
    private static final Vector3 ROTOR_AXIS = new Vector3(0, 0, 1);
    private static final int BLADE_COUNT = 4;
    private static final int VERTICES_PER_BLADE = 24;
    private static final CCModel BLADES = createBlades();

    private WindRotorRenderer() {}

    public static void render(CCRenderState renderState, Matrix4 translation, EnumFacing front, float angle,
                              int color) {
        Matrix4 transform = translation.copy().translate(0.5, 0.5, 0.5)
                .rotate(Math.toRadians(-front.getHorizontalAngle()), VERTICAL_AXIS)
                .translate(0, 0, 0.5)
                .rotate(Math.toRadians(angle), ROTOR_AXIS);
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite("minecraft:blocks/iron_block");
        BLADES.render(renderState, transform, new IconTransformation(sprite), new ColourMultiplier(color << 8 | 0xff));
    }

    private static CCModel createBlades() {
        CCModel model = CCModel.quadModel(BLADE_COUNT * VERTICES_PER_BLADE);
        model.generateBlock(0, 0.3125, 0, 0, 0.6875, 1, 0.125);
        // Stretch the geometry after generating the box so the UVs stay inside the texture.
        Matrix4 bladeTransform = new Matrix4().translate(-0.5, 0.1875, 0.02).scale(1, 2.125, 1);
        model.apply(bladeTransform, 0, 0, VERTICES_PER_BLADE);
        for (int blade = 1; blade < BLADE_COUNT; blade++) {
            Rotation rotation = new Rotation(blade * (2 * Math.PI / BLADE_COUNT), ROTOR_AXIS);
            model.apply(rotation, 0, blade * VERTICES_PER_BLADE, VERTICES_PER_BLADE);
        }
        return model.computeNormals().computeLighting(LightModel.standardLightModel);
    }
}
