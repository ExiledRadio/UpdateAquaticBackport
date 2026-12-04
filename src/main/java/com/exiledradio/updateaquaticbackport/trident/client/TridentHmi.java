package com.exiledradio.updateaquaticbackport.trident.client;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraftforge.common.model.TRSRTransformation;
import net.minecraftforge.fml.common.Loader;
import org.apache.commons.lang3.tuple.Pair;

import javax.vecmath.Matrix4f;
import org.lwjgl.util.vector.Vector3f;

/**
 * Item My Hold (Hold My Items) compatibility for the held trident. That mod poses a held item for a tool
 * or weapon (the way it holds a sword) and then draws the item with the model's own first-person
 * transform. The trident's is 1.14.4's: written for the plain vanilla hand and for a 2-block shaft at full
 * scale, so on top of that mod's pose it is drawn huge, high and off to the side. With the mod installed the
 * first-person trident takes a tool-sized transform instead. Without it nothing here runs; while a throw is
 * being charged, {@link TridentClient#renderHand} draws the item itself and keeps the 1.14.4 transform.
 */
final class TridentHmi {

    static final boolean LOADED = Loader.isModLoaded("itemmyholdreforged");
    /** Set while {@link TridentClient#renderHand} is drawing the held item (raised throw and riptide). */
    static boolean ownRender;

    /** Tool-sized (0.55) and tilted like a held sword; tuned in first person with the mod installed. */
    private static final ItemTransformVec3f RIGHT = transform(0.0F, -70.0F, 25.0F, -4.0F, 14.0F, 0.0F, 0.55F);
    private static final ItemTransformVec3f LEFT = transform(0.0F, 90.0F, -25.0F, 7.0F, 14.0F, 0.0F, 0.55F);

    private TridentHmi() {
    }

    private static ItemTransformVec3f transform(float rx, float ry, float rz, float tx, float ty, float tz, float scale) {
        return new ItemTransformVec3f(new Vector3f(rx, ry, rz), new Vector3f(tx / 16.0F, ty / 16.0F, tz / 16.0F), new Vector3f(scale, scale, scale));
    }

    /** The tool-sized first-person transform, or null when the trident is not drawn that way. */
    static Pair<? extends IBakedModel, Matrix4f> handlePerspective(IBakedModel held, ItemCameraTransforms.TransformType type) {
        if (!LOADED || ownRender) {
            return null;
        }
        if (type == ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND) {
            return Pair.of(held, TRSRTransformation.from(RIGHT).getMatrix());
        }
        if (type == ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND) {
            return Pair.of(held, TRSRTransformation.from(LEFT).getMatrix());
        }
        return null;
    }
}
