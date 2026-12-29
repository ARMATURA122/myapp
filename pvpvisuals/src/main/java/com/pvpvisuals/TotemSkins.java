package com.pvpvisuals;

/** Готовые тотемы (свой дизайн, по мотивам разных игр). */
public final class TotemSkins {
    public static final String[] NAMES = {"Золотой", "Череп", "Демон", "Затмение", "Заражённый", "Лесной"};
    private static final String COLORS = "wkrRobg";
    private static final int[] RGB = {0xFFF0EEE4, 0xFF101014, 0xFFE02030, 0xFF80101C, 0xFFFF9020, 0xFF2860FF, 0xFF3A8A3A};
    private static final String[][] ART = {
        {"....wwwwwwww....", "...wwwwwwwwww...", "..wwwwwwwwwwww..", "..wkkwwwwwwkkw..", "..wkkkwwwwkkkw..",
         "..wkbkwwwwkkkw..", "..wwkkwkkwkkww..", "..wwwwwkkwwwww..", "..wkwwwwwwwwkw..", "...wkkkkkkkkw...",
         "...wwkwkwkwww...", "....wwwwwwww....", "......bbbb......", ".....bbbbbb.....", "......bbbb......", ".......bb......."},
        {".r............r.", ".rr..........rr.", ".rRr........rRr.", "..rRrrrrrrrrRr..", "...rrrrrrrrrr...",
         "..rrwwrrrrwwrr..", "..rrrwwrrwwrrr..", "..rrrrrrrrrrrr..", "...rrkwkwkwrr...", "....rrrrrrrr....",
         "..RR..rrrr..RR..", ".RRRRRrrrrRRRRR.", "R..R.RrrrrR.R..R", ".....RR..RR.....", ".....R....R.....", "....RR....RR...."},
        {".....rrrrrr.....", "...rrRRRRRRrr...", "..rRRkkkkkkRRr..", ".rRkkkkkkkkkkRr.", ".rRkkkkkkkkkkRr.",
         "rRkkkkkkkkkkkkRr", "rRkkkkkkkkkkkkRr", "rRkkkkkkkkkkkkRr", ".rRkkkkkkkkkkRr.", ".rRkkkkkkkkkkRr.",
         "..rRRkkkkkkRRr..", "...rrRRRRRRrr...", ".....rrrrrr.....", ".......rr.......", ".......r........", ".......r........"},
        {".......oo.......", "......oooo......", ".....ookkoo.....", ".....okkkko.....", "....ookkkkoo....",
         "....oookkooo....", "..ooooooooooooo.", ".ookkoooooookko.", "ookkkkoookookkkk", "okkkkkooookkkkko",
         "okk..kkoookk..ko", "ok....koooko...o", ".......oo.......", "......oooo......", "................", "................"},
        {".......gg.......", "......gggg......", ".....gggggg.....", "....gggggggg....", ".....gwggwg.....",
         "....gggggggg....", "...gggggggggg...", "....gggggggg....", "...gggggggggg...", "..gggggggggggg..",
         "...gggggggggg...", "..gggggggggggg..", ".gggggggggggggg.", ".......RR.......", ".......RR.......", "......RRRR......"}};

    private TotemSkins() {
    }

    public static int[] pixels(int skin) {
        if (skin <= 0 || skin > ART.length) return Totem.defaults();
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int k = COLORS.indexOf(ART[skin - 1][y].charAt(x));
                if (k >= 0) p[y * 16 + x] = RGB[k];
            }
        }
        return p;
    }
}
