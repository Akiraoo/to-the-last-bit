package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

/** 開著光影，在原點與遠處搭一模一樣的場景各拍一張，用眼睛比較。只在模組包的複本裡執行。 */
final class ShaderChecks {
    private ShaderChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        BorderChecks.widenBorder();
        command("time set 3000");
        info("shader pack in use", shaderInUse());
        for (String spot : System.getProperty("borderremover.devtest.shaderspots", "0,1100000000,2146999000").split(",")) {
            int x = Integer.parseInt(spot);
            command("tp @s " + x + " 251 0");
            fly(true);
            check(x + " chunk loads", BorderChecks.waitForChunk(x, 0), BorderChecks.clientPos());
            fill(x, -14, 248, -14, 14, 249, 14, "smooth_stone");
            fill(x, -14, 250, -14, 14, 264, -14, "white_concrete");
            fill(x, 2, 249, -10, 9, 249, -4, "water");
            fill(x, 3, 250, -12, 5, 253, -12, "red_stained_glass");
            fill(x, -9, 250, -10, -9, 254, -10, "oak_log");
            fill(x, -11, 254, -12, -7, 256, -8, "oak_leaves[persistent=true]");
            fill(x, -5, 250, -9, -5, 250, -9, "glowstone");
            fill(x, -2, 250, -10, -2, 250, -10, "soul_lantern");
            fill(x, 10, 250, -10, 11, 252, -9, "gold_block");
            command("summon minecraft:sheep " + x + " 250 -7 {NoAI:1b,Color:14b,Rotation:[30f,0f]}");
            command("summon minecraft:armor_stand " + (x - 3) + " 250 -6 {Rotation:[20f,0f]}");
            command("tp @s " + x + " 251 4 180 12");
            sleep(8000);
            screenshot("shader_scene_" + x);
            command("tp @s " + x + " 251 12 0 25");
            sleep(6000);
            screenshot("shader_view_" + x);
        }
        info("shader pack in use", shaderInUse());
    }

    private static void fill(int x, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        command("fill " + (x + x1) + " " + y1 + " " + z1 + " " + (x + x2) + " " + y2 + " " + z2 + " minecraft:" + block);
    }

    private static Object shaderInUse() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException e) {
            return e;
        }
    }
}
