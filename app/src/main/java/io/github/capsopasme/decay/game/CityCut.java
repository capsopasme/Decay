package io.github.capsopasme.decay.game;

/** 灯城图集里每个零件的位置，由 tools/art/make_city.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、落脚点 x、y */
final class CityCut {
    static final int PAGODA = Cut.AT.length + 0;
    static final int PAIFANG = Cut.AT.length + 1;
    static final int BRIDGE = Cut.AT.length + 2;
    static final int POLE = Cut.AT.length + 3;
    static final int PLUM = Cut.AT.length + 4;
    static final int STONE = Cut.AT.length + 5;
    static final int HANG = Cut.AT.length + 6;
    static final int ISLE0 = Cut.AT.length + 7;
    static final int ISLE1 = Cut.AT.length + 8;
    static final int ISLE2 = Cut.AT.length + 9;
    static final int DROP = Cut.AT.length + 10;
    static final String[] SHEETS = {"s_city"};
    static final float[][] AT = {
            {0, 4.0f, 4.0f, 196.0f, 458.0f, 98.0f, 456.0f},
            {0, 208.0f, 4.0f, 454.0f, 331.0f, 227.0f, 327.0f},
            {0, 1368.0f, 4.0f, 608.0f, 210.0f, 304.0f, 204.0f},
            {0, 670.0f, 4.0f, 148.0f, 285.0f, 74.0f, 281.0f},
            {0, 826.0f, 4.0f, 286.0f, 265.0f, 142.0f, 259.0f},
            {0, 1848.0f, 470.0f, 96.0f, 171.0f, 48.0f, 167.0f},
            {0, 1120.0f, 4.0f, 240.0f, 230.0f, 120.0f, -2.0f},
            {0, 4.0f, 470.0f, 340.0f, 204.0f, 170.0f, 0.0f},
            {0, 352.0f, 470.0f, 580.0f, 204.0f, 290.0f, 0.0f},
            {0, 940.0f, 470.0f, 900.0f, 204.0f, 450.0f, 0.0f},
            {0, 1952.0f, 470.0f, 26.0f, 67.0f, 13.0f, 1.0f}};
}
