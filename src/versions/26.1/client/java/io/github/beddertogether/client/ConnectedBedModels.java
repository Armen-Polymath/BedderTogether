package io.github.beddertogether.client;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.*;

/** Four cached pieces using the active 64x64 vanilla bed atlas, at its original texel density. */
public final class ConnectedBedModels {
    private static final Model.Simple[][] MODELS = {{build(true, true), build(true, false)}, {build(false, true), build(false, false)}};
    private ConnectedBedModels() {}
    public static Model.Simple get(BedPart part, boolean left) { return MODELS[part == BedPart.HEAD ? 0 : 1][left ? 0 : 1]; }

    private static Model.Simple build(boolean head, boolean left) {
        List<ModelPart.Cube> cubes = new ArrayList<>();
        int v = head ? 0 : 22;
        // Vanilla's native bed axes: x = right, y = foot, z = down. BedRenderer transforms them to world space.
        if (head) top(cubes, 0, 16, 0, 8, 0, v); // Preserve each distinct pillow, including its sheet margins.
        float y0 = head ? 8 : 0;
        if (left) {
            top(cubes, 0, 14, y0, 16, 0, v);
            top(cubes, 14, 16, y0, 16, 6, v);
        } else {
            top(cubes, 0, 2, y0, 16, 8, v);
            top(cubes, 2, 16, y0, 16, 2, v);
        }
        // Split the bottom and end face too, so no artificial vertical border remains in the frame.
        float[][] strips = left ? new float[][]{{0,14,0},{14,16,6}} : new float[][]{{0,2,8},{2,16,2}};
        for (float[] strip : strips) {
            float a = strip[0], b = strip[1], s = strip[2], e = s + b - a;
            quad(cubes, Direction.SOUTH, new float[][]{{a,0,6,44-s,v+6},{b,0,6,44-e,v+6},{b,16,6,44-e,v+22},{a,16,6,44-s,v+22}});
            if (head) quad(cubes, Direction.DOWN, new float[][]{{b,0,6,6+e,0},{a,0,6,6+s,0},{a,0,0,6+s,6},{b,0,0,6+e,6}});
            else quad(cubes, Direction.UP, new float[][]{{b,16,0,22+e,28},{a,16,0,22+s,28},{a,16,6,22+s,22},{b,16,6,22+e,22}});
        }
        if (left) quad(cubes, Direction.WEST, new float[][]{{0,0,0,6,v+6},{0,0,6,0,v+6},{0,16,6,0,v+22},{0,16,0,6,v+22}});
        else quad(cubes, Direction.EAST, new float[][]{{16,0,6,28,v+6},{16,0,0,22,v+6},{16,16,0,22,v+22},{16,16,6,28,v+22}});
        ModelPart vanilla = (head ? BedRenderer.createHeadLayer() : BedRenderer.createFootLayer()).bakeRoot();
        ModelPart leg = vanilla.getChild(left ? "left_leg" : "right_leg");
        return new Model.Simple(new ModelPart(cubes, Map.of("outer_leg", leg)), RenderTypes::entitySolid);
    }

    private static void top(List<ModelPart.Cube> cubes, float x0, float x1, float y0, float y1, float sourceX, int v) {
        float u0 = 6 + sourceX, u1 = u0 + x1 - x0;
        quad(cubes, Direction.NORTH, new float[][]{{x1,y0,0,u1,v+6+y0},{x0,y0,0,u0,v+6+y0},{x0,y1,0,u0,v+6+y1},{x1,y1,0,u1,v+6+y1}});
    }

    private static void quad(List<ModelPart.Cube> cubes, Direction face, float[][] values) {
        ModelPart.Cube cube = new ModelPart.Cube(0,0,0,0,0,16,16,6,0,0,0,false,64,64,Set.of(face));
        ModelPart.Vertex[] vertices = new ModelPart.Vertex[4];
        for (int i = 0; i < 4; i++) vertices[i] = new ModelPart.Vertex(values[i][0], values[i][1], values[i][2], values[i][3]/64, values[i][4]/64);
        cube.polygons[0] = new ModelPart.Polygon(vertices, face.getUnitVec3f());
        cubes.add(cube);
    }
}
