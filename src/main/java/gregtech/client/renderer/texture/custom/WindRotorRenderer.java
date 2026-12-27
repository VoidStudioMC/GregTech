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
    private static final int VERTICES_PER_BOX = 24;
    private static final CCModel BLADES = createBlades();
    private static final CCModel HUB = createHub();

    private WindRotorRenderer() {}

    public static void render(CCRenderState renderState, Matrix4 translation, EnumFacing front, float angle,
                              int color) {
        Matrix4 transform = translation.copy().translate(0.5, 0.5, 0.5)
                .rotate(Math.toRadians(-front.getHorizontalAngle()), VERTICAL_AXIS)
                .translate(0, 0, 0.5)
                .rotate(Math.toRadians(angle), ROTOR_AXIS);
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite("minecraft:blocks/iron_block");
        IconTransformation texture = new IconTransformation(sprite);
        BLADES.render(renderState, transform, texture, new ColourMultiplier(color << 8 | 0xff));
        HUB.render(renderState, transform, texture, new ColourMultiplier(0x707780ff));
    }

    private static CCModel createBlades() {
        CCModel model = CCModel.quadModel(4 * VERTICES_PER_BOX);
        // Shape a unit box after UV mapping. Sweep the narrow tip back and pitch the blade.
        model.generateBlock(0, 0, 0, 0, 1, 1, 1);
        for (int i = 0; i < VERTICES_PER_BOX; i++) {
            Vector3 point = model.verts[i].vec;
            double radial = point.y;
            double chord = (point.x - 0.5) * (0.46 - 0.26 * radial);
            point.set(chord + 0.22 * radial, 0.18 + 2.22 * radial, 0.25 + chord * 0.35 + point.z * 0.08);
        }
        for (int i = 1; i < 4; i++) {
            model.apply(new Matrix4().rotate(i * Math.PI / 2, ROTOR_AXIS), 0, i * VERTICES_PER_BOX, VERTICES_PER_BOX);
        }
        return model.computeNormals().computeLighting(LightModel.standardLightModel);
    }

    private static CCModel createHub() {
        CCModel model = CCModel.quadModel(3 * VERTICES_PER_BOX);
        model.generateBlock(0, 0.31, 0.31, 0, 0.69, 0.69, 0.2);
        model.generateBlock(VERTICES_PER_BOX, 0.19, 0.19, 0.14, 0.81, 0.81, 0.44);
        model.generateBlock(2 * VERTICES_PER_BOX, 0.3, 0.3, 0.44, 0.7, 0.7, 0.54);
        model.apply(new Matrix4().translate(-0.5, -0.5, 0));
        return model.computeNormals().computeLighting(LightModel.standardLightModel);
    }
}
