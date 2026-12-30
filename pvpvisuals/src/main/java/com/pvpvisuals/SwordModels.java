package com.pvpvisuals;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 3D-мечи: боксы {x0,y0,z0,x1,y1,z1,цвет-в-атласе}; читаются из assets/pvpvisuals/swordboxes/*.txt. */
public final class SwordModels {
    // порядок = EquipAnim.Kind: netherite, diamond, iron, stone, golden, wooden
    private static final String[] NAMES = {"netherite", "diamond", "iron", "stone", "golden", "wooden", "karambit", "butterfly", "m9", "rebellion", "yamato"};
    public static final float[][][] MODELS = new float[11][][];
    public static final float[] LEN = new float[11];

    static {
        for (int i = 0; i < NAMES.length; i++) load(i);
    }

    private SwordModels() {
    }

    private static void load(int i) {
        List<float[]> rows = new ArrayList<>();
        float len = 1f;
        try (InputStream in = SwordModels.class.getResourceAsStream("/assets/pvpvisuals/swordboxes/" + NAMES[i] + ".txt")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line = r.readLine();
                if (line != null) len = Float.parseFloat(line.trim());
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    String[] p = line.split(" ");
                    float[] b = new float[7];
                    for (int k = 0; k < 7; k++) b[k] = Float.parseFloat(p[k]);
                    rows.add(b);
                }
            }
        } catch (Exception ignored) {
        }
        MODELS[i] = rows.toArray(new float[0][]);
        LEN[i] = len;
    }
}
