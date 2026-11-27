package com.inf.earth.math;

import java.util.SplittableRandom;

public class SimplexNoise {

    private final double kernelRadius;

    private final SplittableRandom rng;
    private final int[] perm = new int[512];
    private final int[] permMod12 = new int[512];

    public SimplexNoise(long seed, double kernelRadius) {
        this.kernelRadius = kernelRadius;

        // --------------------

        this.rng = new SplittableRandom(seed);

        for (int i = 0; i < 256; i++) {
            this.perm[i] = i;
        }

        // Fisher-Yates
        for (int i = 255; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int temp = this.perm[i];
            this.perm[i] = this.perm[j];
            this.perm[j] = temp;
        }

        System.arraycopy(this.perm, 0, this.perm, 256, 256);

        // 预计算 permMod12
        for (int i = 0; i < 512; i++) {
            this.permMod12[i] = this.perm[i] % 12;
        }
        // --------------------
    }

    // --------------------------------------------------------------------------------

    private static final DVector3[] grad3 = {
            new DVector3(1.0, 1.0, 0.0),
            new DVector3(-1.0, 1.0, 0.0),
            new DVector3(1.0, -1.0, 0.0),
            new DVector3(-1.0, -1.0, 0.0),
            new DVector3(1.0, 0.0, 1.0),
            new DVector3(-1.0, 0.0, 1.0),
            new DVector3(1.0, 0.0, -1.0),
            new DVector3(-1.0, 0.0, -1.0),
            new DVector3(0.0, 1.0, 1.0),
            new DVector3(0.0, -1.0, 1.0),
            new DVector3(0.0, 1.0, -1.0),
            new DVector3(0.0, -1.0, -1.0)
    };

    private static final double F3 = 1.0D / 3.0D;
    private static final double G3 = 1.0D / 6.0D;

    public double simplex3d(
            double x,
            double y,
            double z) {
        double s = (x + y + z) * F3;
        double i = Math.floor(x + s);
        double j = Math.floor(y + s);
        double k = Math.floor(z + s);

        double t = (i + j + k) * G3;
        double X0 = i - t;
        double Y0 = j - t;
        double Z0 = k - t;
        double x0 = x - X0;
        double y0 = y - Y0;
        double z0 = z - Z0;

        int i1;
        int j1;
        int k1;
        int i2;
        int j2;
        int k2;

        if (x0 >= y0) {
            if (y0 >= z0) {
                i1 = 1;
                j1 = 0;
                k1 = 0;
                i2 = 1;
                j2 = 1;
                k2 = 0;
            } else if (x0 >= z0) {
                i1 = 1;
                j1 = 0;
                k1 = 0;
                i2 = 1;
                j2 = 0;
                k2 = 1;
            } else {
                i1 = 0;
                j1 = 0;
                k1 = 1;
                i2 = 1;
                j2 = 0;
                k2 = 1;
            }
        } else {
            if (x0 >= z0) {
                i1 = 0;
                j1 = 1;
                k1 = 0;
                i2 = 1;
                j2 = 1;
                k2 = 0;
            } else if (y0 >= z0) {
                i1 = 0;
                j1 = 1;
                k1 = 0;
                i2 = 0;
                j2 = 1;
                k2 = 1;
            } else {
                i1 = 0;
                j1 = 0;
                k1 = 1;
                i2 = 0;
                j2 = 1;
                k2 = 1;
            }
        }

        int ii = (int) i & 255;
        int jj = (int) j & 255;
        int kk = (int) k & 255;

        double n = 0.0;

        double r2 = x0 * x0 + y0 * y0 + z0 * z0;
        if (r2 < kernelRadius) {
            int index = permMod12[ii + perm[jj + perm[kk]]];
            DVector3 g = grad3[index];
            double r = kernelRadius - r2;
            n += (r * r) * (r * r) * (g.x() * x0 + g.y() * y0 + g.z() * z0);
        }

        double x1 = x0 - i1 + G3;
        double y1 = y0 - j1 + G3;
        double z1 = z0 - k1 + G3;
        r2 = x1 * x1 + y1 * y1 + z1 * z1;
        if (r2 < kernelRadius) {
            int index = permMod12[ii + i1 + perm[jj + j1 + perm[kk + k1]]];
            DVector3 g = grad3[index];
            double r = kernelRadius - r2;
            n += (r * r) * (r * r) * (g.x() * x1 + g.y() * y1 + g.z() * z1);
        }

        double x2 = x0 - i2 + 2.0 * G3;
        double y2 = y0 - j2 + 2.0 * G3;
        double z2 = z0 - k2 + 2.0 * G3;
        r2 = x2 * x2 + y2 * y2 + z2 * z2;
        if (r2 < kernelRadius) {
            int index = permMod12[ii + i2 + perm[jj + j2 + perm[kk + k2]]];
            DVector3 g = grad3[index];
            double r = kernelRadius - r2;
            n += (r * r) * (r * r) * (g.x() * x2 + g.y() * y2 + g.z() * z2);
        }

        double x3 = x0 - 1.0 + 3.0 * G3;
        double y3 = y0 - 1.0 + 3.0 * G3;
        double z3 = z0 - 1.0 + 3.0 * G3;
        r2 = x3 * x3 + y3 * y3 + z3 * z3;
        if (r2 < kernelRadius) {
            int index = permMod12[ii + 1 + perm[jj + 1 + perm[kk + 1]]];
            DVector3 g = grad3[index];
            double r = kernelRadius - r2;
            n += (r * r) * (r * r) * (g.x() * x3 + g.y() * y3 + g.z() * z3);
        }

        return 32.0 * n;
    }

    // --------------------------------------------------------------------------------
}
